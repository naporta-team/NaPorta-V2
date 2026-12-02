-- AlterTable
ALTER TABLE "guests" ADD COLUMN     "checked_out" TIMESTAMP(3);

-- AlterTable
ALTER TABLE "users" ADD COLUMN     "active" BOOLEAN NOT NULL DEFAULT true;
