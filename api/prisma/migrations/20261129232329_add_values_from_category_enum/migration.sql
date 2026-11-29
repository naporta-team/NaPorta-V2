/*
  Warnings:

  - The values [breakfast,lunch,dinner,drinks,snacks] on the enum `MenuItemCategory` will be removed. If these variants are still used in the database, this will fail.

*/
-- AlterEnum
BEGIN;
CREATE TYPE "MenuItemCategory_new" AS ENUM ('pratos', 'bebidas', 'sobremesas');
ALTER TABLE "menu_items" ALTER COLUMN "category" TYPE "MenuItemCategory_new" USING ("category"::text::"MenuItemCategory_new");
ALTER TYPE "MenuItemCategory" RENAME TO "MenuItemCategory_old";
ALTER TYPE "MenuItemCategory_new" RENAME TO "MenuItemCategory";
DROP TYPE "public"."MenuItemCategory_old";
COMMIT;
