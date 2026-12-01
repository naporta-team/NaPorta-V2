import { hash } from "bcryptjs";
import { prisma } from "../lib/prisma";
import { env } from "../env";

async function main() {
  const email = env.ADMIN_EMAIL?.trim().toLowerCase();
  const password = env.ADMIN_PASSWORD;

  if (!email || !password || password.length < 6) {
    throw new Error(
      "Defina ADMIN_EMAIL e ADMIN_PASSWORD (mínimo 6 caracteres) no .env.",
    );
  }

  const existing = await prisma.user.findUnique({ where: { email } });

  if (existing) {
    // Só garante o cargo; não troca a senha que já existe
    await prisma.user.update({
      where: { email },
      data: { role: "admin" },
    });
    console.log(`Usuário ${email} agora é admin (senha mantida).`);
    return;
  }

  await prisma.user.create({
    data: {
      name: "Administrador",
      email,
      role: "admin",
      password_hash: await hash(password, 10),
    },
  });

  console.log(`Admin criado: ${email}`);
}

main()
  .catch((err) => {
    console.error(err instanceof Error ? err.message : err);
    process.exitCode = 1;
  })
  .finally(() => prisma.$disconnect());