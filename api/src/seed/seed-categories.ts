import { prisma } from "../lib/prisma";

const DEFAULT_CATEGORIES = ["pratos", "bebidas", "sobremesas"];

async function main() {
  for (const rawName of DEFAULT_CATEGORIES) {
    const name = rawName.trim().toLocaleLowerCase("pt-BR");
    const category = await prisma.category.upsert({
      where: { name },
      update: { active: true },
      create: { name, active: true },
    });
    console.log(`Categoria garantida: ${category.name} (${category.id})`);
  }
}

main()
  .catch((err) => {
    console.error("Erro ao executar seed de categorias:", err);
    process.exit(1);
  })
  .finally(async () => {
    await prisma.$disconnect();
  });
