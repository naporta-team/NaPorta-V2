import fastify, { type FastifyReply, type FastifyRequest } from "fastify";
import z, { ZodError } from "zod";
import { prisma } from "./lib/prisma";
import { compare, hash } from "bcryptjs";
import cors from "@fastify/cors";
import jwt from "@fastify/jwt";
import rateLimit from "@fastify/rate-limit";
import swagger from "@fastify/swagger";
import swaggerUi from "@fastify/swagger-ui";
import { env } from "./env";

type Role = "member" | "employee" | "admin";

declare module "@fastify/jwt" {
  interface FastifyJWT {
    payload: { name: string; role: Role };
    user: { sub: string; name: string; role: Role };
  }
}

export const app = fastify();

const PAGE_SIZE = 15;

class AppError extends Error {
  statusCode: number;

  constructor(statusCode: number, message: string) {
    super(message);
    this.statusCode = statusCode;
  }
}

function normalizeCategoryName(name: string) {
  return name.trim().toLocaleLowerCase("pt-BR");
}

function serializeMenuItem(item: {
  id: string;
  name: string;
  description: string | null;
  price: unknown;
  image_url: string | null;
  category_id: string;
  available: boolean;
  category: { name: string };
}) {
  return {
    id: item.id,
    name: item.name,
    description: item.description,
    price: item.price,
    image_url: item.image_url,
    category: item.category.name,
    category_id: item.category_id,
    available: item.available,
  };
}

async function resolveActiveCategory(input: {
  category_id?: string;
  category?: string;
}) {
  const cat = input.category_id
    ? await prisma.category.findUnique({ where: { id: input.category_id } })
    : input.category
      ? await prisma.category.findUnique({
          where: { name: normalizeCategoryName(input.category) },
        })
      : null;

  if (!cat || !cat.active) {
    throw new AppError(400, "Categoria inválida ou inativa.");
  }
  return cat;
}

const categoryNameSchema = z.string().trim().min(1);
const roleSchema = z.enum(["member", "employee", "admin"]);
const emailSchema = z.string().trim().toLowerCase().pipe(z.email());
const paginationSchema = z.object({
  page: z.coerce.number().int().min(1).default(1),
});

function paginate(page: number) {
  return { skip: (page - 1) * PAGE_SIZE, take: PAGE_SIZE };
}

function paginated<T>(data: T[], total: number, page: number) {
  return {
    data,
    page,
    perPage: PAGE_SIZE,
    total,
    totalPages: Math.max(1, Math.ceil(total / PAGE_SIZE)),
  };
}

// Uso: { preHandler: requireRole("employee", "admin") }
function requireRole(...roles: Role[]) {
  return async (req: FastifyRequest) => {
    await req.jwtVerify();
    if (!roles.includes(req.user.role)) {
      throw new AppError(403, "Acesso negado.");
    }
  };
}

// Hóspede se identifica pelo header X-Guest-Token (o token do QR code)
async function assertGuestAccess(guestToken: unknown, guestId: string) {
  if (typeof guestToken !== "string") {
    throw new AppError(401, "Token do hóspede ausente.");
  }
  const guest = await prisma.guest.findUnique({ where: { token: guestToken } });
  if (!guest || !guest.active || guest.id !== guestId) {
    throw new AppError(403, "Acesso negado.");
  }
  return guest;
}

// ---------- Plugins ----------

app.register(cors, {
  origin: "*",
  methods: ["GET", "POST", "PATCH", "DELETE", "PUT", "OPTIONS"],
  allowedHeaders: ["Content-Type", "Authorization", "X-Guest-Token"],
});

app.register(jwt, { secret: env.JWT_SECRET });

app.register(rateLimit, { global: false });

app.register(swagger, {
  openapi: {
    info: { title: "NaPorta API", version: "1.0.0" },
    components: {
      securitySchemes: {
        bearerAuth: { type: "http", scheme: "bearer" },
      },
    },
  },
});
app.register(swaggerUi, { routePrefix: "/docs" });

// ---------- Sessões (login da equipe) ----------

const sessionSchema = z.object({
  email: emailSchema,
  password: z.string().min(4),
});

app.post(
  "/sessions",
  { config: { rateLimit: { max: 200, timeWindow: "1 minute" } } },
  async (req: FastifyRequest, reply: FastifyReply) => {
    const { email, password } = sessionSchema.parse(req.body);

    const user = await prisma.user.findUnique({ where: { email } });
    const passwordMatches = user
      ? await compare(password, user.password_hash)
      : false;

    if (!user || !passwordMatches) {
      throw new AppError(401, "Credenciais inválidas.");
    }

    if (!user.active) {
      throw new AppError(403, "Usuário desativado.");
    }

    const token = await reply.jwtSign(
      { name: user.name, role: user.role },
      { sign: { sub: user.id, expiresIn: "1d" } },
    );

    return reply.status(200).send({
      token,
      user: { id: user.id, name: user.name, email: user.email, role: user.role },
    });
  },
);

// ---------- Usuários (equipe) ----------

const usersQuerySchema = paginationSchema.extend({
  query: z.string().optional(),
  active: z.enum(["true", "false", "all"]).default("all"),
});

app.get(
  "/users",
  { preHandler: requireRole("employee", "admin") },
  async (req: FastifyRequest, reply: FastifyReply) => {
    const { page, query, active } = usersQuerySchema.parse(req.query);

    const where = {
      name: { contains: query ?? "", mode: "insensitive" as const },
      ...(active === "all" ? {} : { active: active === "true" }),
    };

    const [data, total] = await prisma.$transaction([
      prisma.user.findMany({
        where,
        omit: { password_hash: true },
        orderBy: { name: "asc" },
        ...paginate(page),
      }),
      prisma.user.count({ where }),
    ]);

    return reply.status(200).send(paginated(data, total, page));
  },
);

const createUserSchema = z.object({
  name: z.string().trim().min(1),
  email: emailSchema,
  password: z.string().min(6),
  role: roleSchema.default("member"),
});

app.post(
  "/users",
  { preHandler: requireRole("employee", "admin") },
  async (req: FastifyRequest, reply: FastifyReply) => {
    const { name, email, password, role } = createUserSchema.parse(req.body);

    // Funcionário só cria membros; admin pode criar qualquer cargo
    if (role !== "member" && req.user.role !== "admin") {
      throw new AppError(403, "Somente administradores criam funcionários.");
    }

    const exists = await prisma.user.findUnique({ where: { email } });
    if (exists) throw new AppError(409, "E-mail já cadastrado.");

    const user = await prisma.user.create({
      data: { name, email, role, password_hash: await hash(password, 10) },
      omit: { password_hash: true },
    });

    return reply.status(201).send(user);
  },
);

app.patch<{ Params: { id: string } }>(
  "/users/:id/role",
  { preHandler: requireRole("admin") },
  async (req: FastifyRequest<{ Params: { id: string } }>, reply: FastifyReply) => {
    const { role } = z.object({ role: roleSchema }).parse(req.body);

    // Evita que o admin se remova do cargo e fique sem acesso
    if (req.params.id === req.user.sub) {
      throw new AppError(400, "Você não pode alterar o próprio cargo.");
    }

    const user = await prisma.user.update({
      where: { id: req.params.id },
      data: { role },
      omit: { password_hash: true },
    });

    return reply.status(200).send(user);
  },
);

app.patch<{ Params: { id: string } }>(
  "/users/:id/active",
  { preHandler: requireRole("employee", "admin") },
  async (req: FastifyRequest<{ Params: { id: string } }>, reply: FastifyReply) => {
    const { active } = z.object({ active: z.boolean() }).parse(req.body);

    if (req.params.id === req.user.sub) {
      throw new AppError(400, "Você não pode desativar a própria conta.");
    }

    const target = await prisma.user.findUnique({ where: { id: req.params.id } });
    if (!target) {
      throw new AppError(404, "Usuário não encontrado.");
    }

    if (req.user.role === "employee" && target.role === "admin") {
      throw new AppError(403, "Somente administradores alteram administradores.");
    }

    const user = await prisma.user.update({
      where: { id: req.params.id },
      data: { active },
      omit: { password_hash: true },
    });

    return reply.status(200).send(user);
  },
);

app.patch<{ Params: { id: string } }>(
  "/users/:id/password",
  { preHandler: requireRole("admin") },
  async (req: FastifyRequest<{ Params: { id: string } }>, reply: FastifyReply) => {
    const { password } = z.object({ password: z.string().min(6) }).parse(req.body);

    const exists = await prisma.user.findUnique({ where: { id: req.params.id } });
    if (!exists) {
      throw new AppError(404, "Usuário não encontrado.");
    }

    const user = await prisma.user.update({
      where: { id: req.params.id },
      data: { password_hash: await hash(password, 10) },
      omit: { password_hash: true },
    });

    return reply.status(200).send(user);
  },
);

// ---------- Quartos ----------

app.get(
  "/rooms",
  { preHandler: requireRole("employee", "admin") },
  async (req: FastifyRequest, reply: FastifyReply) => {
    const { page } = paginationSchema.parse(req.query);

    const [data, total] = await prisma.$transaction([
      prisma.room.findMany({ orderBy: { number: "asc" }, ...paginate(page) }),
      prisma.room.count(),
    ]);

    return reply.status(200).send(paginated(data, total, page));
  },
);

const createRoomSchema = z.object({
  number: z.string().trim().min(1),
});

app.post(
  "/rooms",
  { preHandler: requireRole("employee", "admin") },
  async (req: FastifyRequest, reply: FastifyReply) => {
    const { number } = createRoomSchema.parse(req.body);

    const exists = await prisma.room.findUnique({ where: { number } });
    if (exists) throw new AppError(409, "Quarto já cadastrado.");

    const room = await prisma.room.create({ data: { number } });
    return reply.status(201).send(room);
  },
);

// ---------- Hóspedes ----------

// Público: é o que o app chama ao ler o QR code
app.get<{ Params: { token: string } }>(
  "/guests/:token",
  async (req, reply) => {
    const guest = await prisma.guest.findUnique({
      where: { token: req.params.token },
      include: { room: true },
    });

    if (!guest || !guest.active) {
      throw new AppError(404, "Hóspede não encontrado.");
    }

    return reply.status(200).send(guest);
  },
);

const guestsQuerySchema = paginationSchema.extend({
  status: z.enum(["active", "inactive", "all"]).default("active"),
});

app.get(
  "/guests",
  { preHandler: requireRole("employee", "admin") },
  async (req: FastifyRequest, reply: FastifyReply) => {
    const { page, status } = guestsQuerySchema.parse(req.query);
    const where = status === "all" ? {} : { active: status === "active" };

    const [data, total] = await prisma.$transaction([
      prisma.guest.findMany({
        where,
        include: { room: true },
        orderBy: { name: "asc" },
        ...paginate(page),
      }),
      prisma.guest.count({ where }),
    ]);

    return reply.status(200).send(paginated(data, total, page));
  },
);

const createGuestSchema = z.object({
  name: z.string().trim().min(1),
  room_id: z.uuid(),
});

app.post(
  "/guests",
  { preHandler: requireRole("employee", "admin") },
  async (req: FastifyRequest, reply: FastifyReply) => {
    const { name, room_id } = createGuestSchema.parse(req.body);

    const room = await prisma.room.findUnique({ where: { id: room_id } });
    if (!room) throw new AppError(404, "Quarto não encontrado.");

    const activeGuest = await prisma.guest.findFirst({ where: { room_id, active: true } });
    if (activeGuest) throw new AppError(409, "Este quarto já possui um hóspede ativo.");

    const guest = await prisma.guest.create({
      data: { name, room_id },
      include: { room: true },
    });

    return reply.status(201).send(guest);
  },
);

app.patch<{ Params: { id: string } }>(
  "/guests/:id/checkout",
  { preHandler: requireRole("employee", "admin") },
  async (req, reply) => {
    const guest = await prisma.guest.update({
      where: { id: req.params.id },
      data: { active: false, checked_out: new Date() },
    });

    return reply.status(200).send(guest);
  },
);

app.patch<{ Params: { id: string } }>(
  "/guests/:id/self-checkout",
  async (req, reply) => {
    await assertGuestAccess(req.headers["x-guest-token"], req.params.id);

    const guest = await prisma.guest.update({
      where: { id: req.params.id },
      data: { active: false, checked_out: new Date() },
    });

    return reply.status(200).send(guest);
  },
);

// ---------- Categorias ----------

app.get(
  "/categories",
  { preHandler: requireRole("employee", "admin") },
  async (req: FastifyRequest, reply: FastifyReply) => {
    const { page } = paginationSchema.parse(req.query);

    const [categories, total] = await prisma.$transaction([
      prisma.category.findMany({
        orderBy: { name: "asc" },
        include: { _count: { select: { menu_items: true } } },
        ...paginate(page),
      }),
      prisma.category.count(),
    ]);

    const data = categories.map((c) => ({
      id: c.id,
      name: c.name,
      active: c.active,
      created_at: c.created_at,
      item_count: c._count.menu_items,
    }));

    return reply.status(200).send(paginated(data, total, page));
  },
);

const createCategorySchema = z.object({
  name: categoryNameSchema,
});

app.post(
  "/categories",
  { preHandler: requireRole("employee", "admin") },
  async (req: FastifyRequest, reply: FastifyReply) => {
    const { name: rawName } = createCategorySchema.parse(req.body);
    const name = normalizeCategoryName(rawName);

    const existing = await prisma.category.findUnique({ where: { name } });
    if (existing) {
      throw new AppError(409, "Categoria já cadastrada.");
    }

    const category = await prisma.category.create({
      data: { name },
    });

    return reply.status(201).send(category);
  },
);

const updateCategorySchema = z.object({
  name: categoryNameSchema.optional(),
  active: z.boolean().optional(),
});

app.patch<{ Params: { id: string } }>(
  "/categories/:id",
  { preHandler: requireRole("employee", "admin") },
  async (req, reply) => {
    const { name: rawName, active } = updateCategorySchema.parse(req.body);

    let normalizedName: string | undefined;
    if (rawName !== undefined) {
      normalizedName = normalizeCategoryName(rawName);
      const conflict = await prisma.category.findFirst({
        where: { name: normalizedName, id: { not: req.params.id } },
      });
      if (conflict) {
        throw new AppError(409, "Categoria já cadastrada.");
      }
    }

    const category = await prisma.category.update({
      where: { id: req.params.id },
      data: {
        ...(normalizedName !== undefined ? { name: normalizedName } : {}),
        ...(active !== undefined ? { active } : {}),
      },
    });

    return reply.status(200).send(category);
  },
);

app.delete<{ Params: { id: string } }>(
  "/categories/:id",
  { preHandler: requireRole("admin") },
  async (req, reply) => {
    const itemCount = await prisma.menuItem.count({
      where: { category_id: req.params.id },
    });
    if (itemCount > 0) {
      throw new AppError(
        409,
        "Categoria possui itens vinculados. Desative-a em vez de excluir.",
      );
    }

    await prisma.category.delete({ where: { id: req.params.id } });
    return reply.status(204).send();
  },
);

// ---------- Cardápio ----------

const menuQuerySchema = paginationSchema.extend({
  category: categoryNameSchema.optional(),
});

// Público: só itens disponíveis com categoria ativa
app.get("/menu", async (req: FastifyRequest, reply: FastifyReply) => {
  const { page, category } = menuQuerySchema.parse(req.query);
  const where = {
    available: true,
    category: {
      active: true,
      ...(category ? { name: normalizeCategoryName(category) } : {}),
    },
  };

  const [items, total] = await prisma.$transaction([
    prisma.menuItem.findMany({
      where,
      include: { category: true },
      orderBy: { name: "asc" },
      ...paginate(page),
    }),
    prisma.menuItem.count({ where }),
  ]);

  return reply
    .status(200)
    .send(paginated(items.map(serializeMenuItem), total, page));
});

const topMenuQuerySchema = z.object({
  limit: z.coerce.number().int().min(1).max(10).default(2),
});

// Público: itens disponíveis mais pedidos nos últimos 30 dias (categoria ativa)
app.get("/menu/top", async (req: FastifyRequest, reply: FastifyReply) => {
  const { limit } = topMenuQuerySchema.parse(req.query);
  const since = new Date(Date.now() - 30 * 24 * 60 * 60 * 1000);

  const grouped = await prisma.orderItem.groupBy({
    by: ["menu_item_id"],
    _sum: { quantity: true },
    where: {
      order: {
        created_at: { gte: since },
        status: { not: "cancelled" },
      },
    },
    orderBy: { _sum: { quantity: "desc" } },
    take: limit * 5,
  });

  if (grouped.length === 0) {
    return reply.status(200).send([]);
  }

  const totalSoldById = new Map(
    grouped.map((g) => [g.menu_item_id, g._sum.quantity ?? 0]),
  );

  const menuItems = await prisma.menuItem.findMany({
    where: {
      id: { in: grouped.map((g) => g.menu_item_id) },
      available: true,
      category: { active: true },
    },
    include: { category: true },
  });

  const topItems = menuItems
    .map((item) => ({
      ...serializeMenuItem(item),
      total_sold: totalSoldById.get(item.id) ?? 0,
    }))
    .sort((a, b) => b.total_sold - a.total_sold || a.name.localeCompare(b.name, "pt-BR"))
    .slice(0, limit);

  return reply.status(200).send(topItems);
});

// Equipe: todos os itens, inclusive indisponíveis
app.get(
  "/menu/all",
  { preHandler: requireRole("employee", "admin") },
  async (req: FastifyRequest, reply: FastifyReply) => {
    const { page } = paginationSchema.parse(req.query);

    const [items, total] = await prisma.$transaction([
      prisma.menuItem.findMany({
        include: { category: true },
        orderBy: { name: "asc" },
        ...paginate(page),
      }),
      prisma.menuItem.count(),
    ]);

    return reply
      .status(200)
      .send(paginated(items.map(serializeMenuItem), total, page));
  },
);

const createMenuItemSchema = z
  .object({
    name: z.string().trim().min(1),
    description: z.string().nullish(),
    price: z.number().positive(),
    image_url: z.union([z.url(), z.literal("")]).nullish(),
    category_id: z.uuid().optional(),
    category: categoryNameSchema.optional(),
  })
  .refine((d) => Boolean(d.category_id || d.category), {
    message: "Informe category_id ou category.",
  });

app.post(
  "/menu",
  { preHandler: requireRole("employee", "admin") },
  async (req: FastifyRequest, reply: FastifyReply) => {
    const { name, description, price, image_url, category_id, category } =
      createMenuItemSchema.parse(req.body);

    const cat = await resolveActiveCategory({ category_id, category });

    const item = await prisma.menuItem.create({
      data: {
        name,
        description: description ?? "",
        price,
        image_url: image_url ?? "",
        category_id: cat.id,
        available: true,
      },
      include: { category: true },
    });

    return reply.status(201).send(serializeMenuItem(item));
  },
);

const updateMenuItemSchema = z.object({
  name: z.string().trim().min(1).optional(),
  description: z.string().nullish(),
  price: z.number().positive().optional(),
  image_url: z.union([z.url(), z.literal("")]).nullish(),
  category_id: z.uuid().optional(),
  category: categoryNameSchema.optional(),
  available: z.boolean().optional(),
});

app.patch<{ Params: { id: string } }>(
  "/menu/:id",
  { preHandler: requireRole("employee", "admin") },
  async (req, reply) => {
    const { description, image_url, category_id, category, ...rest } =
      updateMenuItemSchema.parse(req.body);

    const resolvedCategory =
      category_id !== undefined || category !== undefined
        ? await resolveActiveCategory({ category_id, category })
        : null;

    // Só altera o que foi enviado; null vira string vazia
    const data = {
      ...rest,
      ...(resolvedCategory ? { category_id: resolvedCategory.id } : {}),
      ...(description !== undefined ? { description: description ?? "" } : {}),
      ...(image_url !== undefined ? { image_url: image_url ?? "" } : {}),
    };

    const item = await prisma.menuItem.update({
      where: { id: req.params.id },
      data,
      include: { category: true },
    });

    return reply.status(200).send(serializeMenuItem(item));
  },
);

// Admin: verificação explícita de pedidos vinculados antes de excluir (409)
app.delete<{ Params: { id: string } }>(
  "/menu/:id",
  { preHandler: requireRole("admin") },
  async (req, reply) => {
    const item = await prisma.menuItem.findUnique({
      where: { id: req.params.id },
    });
    if (!item) {
      throw new AppError(404, "Item não encontrado.");
    }

    const orderItemsCount = await prisma.orderItem.count({
      where: { menu_item_id: req.params.id },
    });
    if (orderItemsCount > 0) {
      throw new AppError(
        409,
        "Este item já foi pedido e não pode ser excluído. Desative-o em vez de excluir.",
      );
    }

    await prisma.menuItem.delete({ where: { id: req.params.id } });
    return reply.status(204).send();
  },
);

// ---------- Pedidos ----------

const createOrderSchema = z.object({
  guest_id: z.uuid(),
  items: z
    .array(
      z.object({
        menu_item_id: z.uuid(),
        quantity: z.number().int().positive().max(50),
      }),
    )
    .min(1),
});

// Hóspede (com X-Guest-Token): lista os próprios pedidos
// Equipe (com Authorization Bearer): detalhe de um pedido por id
app.get<{ Params: { guest_id: string } }>(
  "/orders/:guest_id",
  async (req, reply) => {
    const paramId = req.params.guest_id;

    if (req.headers["x-guest-token"] !== undefined) {
      await assertGuestAccess(req.headers["x-guest-token"], paramId);

      const { page } = paginationSchema.parse(req.query);
      const where = { guest_id: paramId };

      const [orders, total] = await prisma.$transaction([
        prisma.order.findMany({
          where,
          include: {
            items: { include: { menu_item: { include: { category: true } } } },
          },
          orderBy: { created_at: "desc" },
          ...paginate(page),
        }),
        prisma.order.count({ where }),
      ]);

      const data = orders.map((o) => ({
        ...o,
        items: o.items.map((i) => ({
          ...i,
          menu_item: serializeMenuItem(i.menu_item),
        })),
      }));

      return reply.status(200).send(paginated(data, total, page));
    }

    await req.jwtVerify();
    if (req.user.role !== "employee" && req.user.role !== "admin") {
      throw new AppError(403, "Acesso negado.");
    }

    const order = await prisma.order.findUnique({
      where: { id: paramId },
      include: {
        guest: { include: { room: true } },
        items: { include: { menu_item: { include: { category: true } } } },
      },
    });
    if (!order) {
      throw new AppError(404, "Pedido não encontrado.");
    }

    return reply.status(200).send({
      ...order,
      items: order.items.map((i) => ({
        ...i,
        menu_item: serializeMenuItem(i.menu_item),
      })),
    });
  },
);

app.post("/orders", async (req: FastifyRequest, reply: FastifyReply) => {
  const { guest_id, items } = createOrderSchema.parse(req.body);
  await assertGuestAccess(req.headers["x-guest-token"], guest_id);

  const activeOrder = await prisma.order.findFirst({
    where: { guest_id, status: { in: ["pending", "preparing"] } },
  });
  if (activeOrder) {
    throw new AppError(409, "Você já tem um pedido em andamento.");
  }

  const uniqueIds = [...new Set(items.map((i) => i.menu_item_id))];
  const menuItems = await prisma.menuItem.findMany({
    where: { id: { in: uniqueIds }, available: true },
  });

  if (menuItems.length !== uniqueIds.length) {
    throw new AppError(400, "Item inválido ou indisponível.");
  }

  // Preço vem sempre do banco, nunca do cliente
  const priceById = new Map(menuItems.map((m) => [m.id, m.price]));

  const order = await prisma.order.create({
    data: {
      guest_id,
      items: {
        create: items.map((i) => ({
          menu_item_id: i.menu_item_id,
          quantity: i.quantity,
          price: priceById.get(i.menu_item_id)!,
        })),
      },
    },
    include: {
      items: { include: { menu_item: { include: { category: true } } } },
    },
  });

  return reply.status(201).send({
    ...order,
    items: order.items.map((i) => ({
      ...i,
      menu_item: serializeMenuItem(i.menu_item),
    })),
  });
});

const adminOrdersQuerySchema = paginationSchema.extend({
  status: z.enum(["pending", "preparing", "delivered", "cancelled"]).optional(),
});

// Equipe: todos os pedidos (com filtro opcional por status)
app.get(
  "/orders",
  { preHandler: requireRole("employee", "admin") },
  async (req: FastifyRequest, reply: FastifyReply) => {
    const { page, status } = adminOrdersQuerySchema.parse(req.query);
    const where = status ? { status } : {};

    const [orders, total] = await prisma.$transaction([
      prisma.order.findMany({
        where,
        include: {
          guest: { include: { room: true } },
          items: { include: { menu_item: { include: { category: true } } } },
        },
        orderBy: { created_at: "desc" },
        ...paginate(page),
      }),
      prisma.order.count({ where }),
    ]);

    const data = orders.map((o) => ({
      ...o,
      items: o.items.map((i) => ({
        ...i,
        menu_item: serializeMenuItem(i.menu_item),
      })),
    }));

    return reply.status(200).send(paginated(data, total, page));
  },
);

const updateOrderStatusSchema = z.object({
  status: z.enum(["pending", "preparing", "delivered", "cancelled"]),
});

app.patch<{ Params: { id: string } }>(
  "/orders/:id/status",
  { preHandler: requireRole("employee", "admin") },
  async (req, reply) => {
    const { status } = updateOrderStatusSchema.parse(req.body);

    const order = await prisma.order.update({
      where: { id: req.params.id },
      data: { status },
    });

    return reply.status(200).send(order);
  },
);

// Hóspede: cancela o próprio pedido somente se ainda estiver pending
app.patch<{ Params: { id: string } }>(
  "/orders/:id/cancel",
  async (req, reply) => {
    const order = await prisma.order.findUnique({
      where: { id: req.params.id },
    });
    if (!order) {
      throw new AppError(404, "Pedido não encontrado.");
    }

    await assertGuestAccess(req.headers["x-guest-token"], order.guest_id);

    const result = await prisma.order.updateMany({
      where: { id: order.id, status: "pending" },
      data: { status: "cancelled" },
    });
    if (result.count === 0) {
      throw new AppError(409, "Só é possível cancelar pedidos pendentes.");
    }

    const updated = await prisma.order.findUnique({
      where: { id: order.id },
      select: { id: true, status: true, created_at: true, guest_id: true },
    });

    return reply.status(200).send(updated);
  },
);

// ---------- Dashboard ----------

app.get(
  "/dashboard",
  { preHandler: requireRole("employee", "admin") },
  async (_req: FastifyRequest, reply: FastifyReply) => {
    const now = new Date();
    const startOfDay = new Date(now.getFullYear(), now.getMonth(), now.getDate());
    const startOfMonth = new Date(now.getFullYear(), now.getMonth(), 1);

    const orders = await prisma.order.findMany({
      where: {
        created_at: { gte: startOfMonth },
        status: { not: "cancelled" },
      },
      include: {
        items: { include: { menu_item: { include: { category: true } } } },
      },
    });

    const summary = {
      today: { orders: 0, meals: 0, revenue: 0 },
      month: { orders: 0, meals: 0, revenue: 0 },
      monthMealsByCategory: {} as Record<string, number>,
    };

    for (const order of orders) {
      const orderMeals = order.items.reduce((sum, i) => sum + i.quantity, 0);
      const orderRevenue = order.items.reduce(
        (sum, i) => sum + Number(i.price) * i.quantity,
        0,
      );

      summary.month.orders += 1;
      summary.month.meals += orderMeals;
      summary.month.revenue += orderRevenue;

      if (order.created_at >= startOfDay) {
        summary.today.orders += 1;
        summary.today.meals += orderMeals;
        summary.today.revenue += orderRevenue;
      }

      for (const item of order.items) {
        const category = item.menu_item.category.name;
        summary.monthMealsByCategory[category] =
          (summary.monthMealsByCategory[category] ?? 0) + item.quantity;
      }
    }

    const [pendingOrders, preparingOrders, deliveredToday, availableMenuItems] =
      await prisma.$transaction([
        prisma.order.count({ where: { status: "pending" } }),
        prisma.order.count({ where: { status: "preparing" } }),
        prisma.order.count({
          where: { status: "delivered", created_at: { gte: startOfDay } },
        }),
        prisma.menuItem.count({ where: { available: true } }),
      ]);

    // Weekly volume: Mon-Sun of the current week
    const dow = now.getDay(); // 0 = Sun
    const mondayOffset = dow === 0 ? -6 : 1 - dow;
    const weekStart = new Date(
      now.getFullYear(),
      now.getMonth(),
      now.getDate() + mondayOffset,
    );
    const dayLabels = ["Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom"];
    const weeklyVolume = await Promise.all(
      dayLabels.map(async (label, i) => {
        const dayStart = new Date(
          weekStart.getFullYear(),
          weekStart.getMonth(),
          weekStart.getDate() + i,
        );
        const dayEnd = new Date(
          dayStart.getFullYear(),
          dayStart.getMonth(),
          dayStart.getDate() + 1,
        );
        const dateStr = `${dayStart.getFullYear()}-${String(dayStart.getMonth() + 1).padStart(2, "0")}-${String(dayStart.getDate()).padStart(2, "0")}`;
        const orders = await prisma.order.count({
          where: {
            status: { not: "cancelled" },
            created_at: { gte: dayStart, lt: dayEnd },
          },
        });
        return { label, date: dateStr, orders };
      }),
    );

    return reply.status(200).send({
      ...summary,
      pendingOrders,
      preparingOrders,
      deliveredToday,
      availableMenuItems,
      weeklyVolume,
    });
  },
);

// ---------- Tratamento centralizado de erros ----------

app.setErrorHandler(
  (error: unknown, req: FastifyRequest, reply: FastifyReply) => {
    if (error instanceof AppError) {
      return reply.status(error.statusCode).send({ error: error.message });
    }

    if (error instanceof ZodError) {
      return reply
        .status(400)
        .send({ error: "Dados inválidos.", details: error.issues });
    }

    const err = error as {
      code?: string;
      statusCode?: number;
      message?: string;
    };

    // Erros do Prisma
    if (err.code === "P2025") {
      return reply.status(404).send({ error: "Registro não encontrado." });
    }
    if (err.code === "P2002") {
      return reply.status(409).send({ error: "Registro duplicado." });
    }
    if (err.code === "P2003") {
      return reply
        .status(409)
        .send({ error: "Registro vinculado a outros dados." });
    }
    if (err.code === "P2023") {
      return reply.status(400).send({ error: "Identificador inválido." });
    }

    // Erros do Fastify e do JWT (ex.: token ausente ou expirado)
    if (err.statusCode === 401) {
      return reply
        .status(401)
        .send({ error: "Sessão inválida ou expirada." });
    }
    if (err.statusCode && err.statusCode < 500) {
      return reply
        .status(err.statusCode)
        .send({ error: err.message ?? "Requisição inválida." });
    }

    req.log.error(error);
    return reply.status(500).send({ error: "Erro interno do servidor." });
  },
);