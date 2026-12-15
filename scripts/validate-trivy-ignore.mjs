#!/usr/bin/env node

import { readFile } from "node:fs/promises";

const file = process.argv[2] ?? ".trivyignore.yaml";
const today = process.env.TRIVY_IGNORE_TODAY ?? new Date().toISOString().slice(0, 10);
const content = await readFile(file, "utf8");

if (/^vulnerabilities:\s*\[\]\s*$/m.test(content)) {
  console.log("OK: .trivyignore.yaml não possui exceções ativas");
  process.exit(0);
}

const entries = content
  .split(/^\s{2}-\s+id:\s*/m)
  .slice(1)
  .map((block) => {
    const [idLine, ...rest] = block.split(/\r?\n/);
    const body = rest.join("\n");
    return {
      id: idLine.trim(),
      statement: /^\s{4}statement:\s*(?:>|>-|\S)/m.test(body),
      responsible: body.match(/^\s{4}responsible:\s*(\S.*)$/m)?.[1]?.trim(),
      expiredAt: body.match(/^\s{4}expired_at:\s*(\d{4}-\d{2}-\d{2})\s*$/m)?.[1],
    };
  });

const errors = [];
if (entries.length === 0) errors.push("use 'vulnerabilities: []' quando não houver exceções");

for (const entry of entries) {
  const label = entry.id || "entrada sem id";
  if (!/^CVE-\d{4}-\d{4,}$/.test(entry.id)) errors.push(`${label}: id CVE inválido`);
  if (!entry.statement) errors.push(`${label}: statement obrigatório`);
  if (!entry.responsible) errors.push(`${label}: responsible obrigatório`);
  if (!entry.expiredAt) {
    errors.push(`${label}: expired_at obrigatório no formato YYYY-MM-DD`);
  } else if (entry.expiredAt < today) {
    errors.push(`${label}: exceção expirada em ${entry.expiredAt} (hoje: ${today})`);
  }
}

if (errors.length > 0) {
  for (const error of errors) console.error(`ERRO: ${error}`);
  process.exit(1);
}

console.log(`OK: ${entries.length} exceção(ões) ativa(s), justificadas e dentro da validade`);
