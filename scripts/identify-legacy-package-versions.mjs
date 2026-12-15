import { readFileSync } from "node:fs";

const [packageName, pagesFile] = process.argv.slice(2);
if (!packageName || !pagesFile) {
  throw new Error("uso: node identify-legacy-package-versions.mjs <pacote> <json>");
}

const parsed = JSON.parse(readFileSync(pagesFile, "utf8"));
const versions = Array.isArray(parsed[0]) ? parsed.flat() : parsed;
const isLegacy = (tag) => tag === "0.0.1" || tag === "dev" || tag.startsWith("dev-");
const isProtected = (tag) =>
  tag === "latest" ||
  (tag !== "0.0.1" && /^v?\d+\.\d+\.\d+$/.test(tag)) ||
  /^gestao-refeitorio-v\d+\.\d+\.\d+$/.test(tag);

for (const version of versions) {
  const tags = version?.metadata?.container?.tags ?? [];
  if (!tags.some(isLegacy)) continue;

  const protectedTags = tags.filter(isProtected);
  const fields = [
    packageName,
    String(version.id),
    version.created_at ?? "desconhecida",
    tags.join(", "),
    protectedTags.join(", "),
  ];
  if (fields.some((field) => /[\t\r\n]/.test(field))) {
    throw new Error(`campo inválido retornado para ${packageName}/${version.id}`);
  }
  process.stdout.write(`${fields.join("\t")}\n`);
}
