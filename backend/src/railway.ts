import "dotenv/config";
import { Pool } from "pg";
import { readFile } from "node:fs/promises";

// Railway entrypoint: bind publicly and apply idempotent SQL before serving traffic.
process.env.BIND_HOST = "0.0.0.0";
const connectionString = process.env.DATABASE_URL;
if (!connectionString) {
  throw new Error("DATABASE_URL is required for the AETHER production backend.");
}
const pool = new Pool({ connectionString, max: 5 });
try {
  const schema = await readFile(new URL("../sql/schema.sql", import.meta.url), "utf8");
  await pool.query(schema);
  const businessMigration = await readFile(
    new URL("../sql/migrations/001_business_operations.sql", import.meta.url),
    "utf8"
  );
  await pool.query(businessMigration);
  const researchMigration = await readFile(
    new URL("../sql/migrations/002_research_crm_pipeline.sql", import.meta.url),
    "utf8"
  );
  await pool.query(researchMigration);
  console.log("AETHER PostgreSQL schema and additive business migration are ready.");
} finally {
  await pool.end();
}
await import("./server.js");
