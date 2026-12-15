#!/usr/bin/env node

import { readFile } from "node:fs/promises";

const args = process.argv.slice(2);
const option = (name) => {
  const index = args.indexOf(name);
  return index === -1 ? undefined : args[index + 1];
};

const repository = option("--repository") ?? process.env.GITHUB_REPOSITORY;
const input = option("--input");
const commit = option("--commit") ?? process.env.GITHUB_SHA ?? "não informado";
const generatedAt = option("--generated-at") ?? new Date().toISOString();
const apiVersion = "2026-03-10";

if (!repository) {
  throw new Error("informe --repository OWNER/REPO ou GITHUB_REPOSITORY");
}

async function fetchAllFindings() {
  const token = process.env.GH_TOKEN;
  if (!token) throw new Error("GH_TOKEN é obrigatório para consultar o GitHub Code Quality");

  let url = `https://api.github.com/repos/${repository}/code-quality/findings?per_page=100&state=open`;
  const findings = [];
  while (url) {
    const response = await fetch(url, {
      headers: {
        Accept: "application/vnd.github+json",
        Authorization: `Bearer ${token}`,
        "X-GitHub-Api-Version": apiVersion,
      },
    });
    if (!response.ok) {
      throw new Error(`GitHub Code Quality respondeu HTTP ${response.status}`);
    }
    findings.push(...(await response.json()));
    const next = response.headers.get("link")?.match(/<([^>]+)>; rel="next"/);
    url = next?.[1];
  }
  return findings;
}

const findings = input
  ? JSON.parse(await readFile(input, "utf8"))
  : await fetchAllFindings();

if (!Array.isArray(findings)) throw new Error("a resposta de achados deve ser uma lista");

const categories = ["maintainability", "reliability"];
const severities = ["error", "warning", "note"];
const ratings = { error: "Poor", warning: "Fair", note: "Good", none: "Excellent" };

const rows = categories.map((category) => {
  const counts = Object.fromEntries(severities.map((severity) => [severity, 0]));
  for (const finding of findings) {
    if (finding?.state !== "open" || finding?.rule?.category !== category) continue;
    const severity = finding.rule.severity;
    if (!(severity in counts)) throw new Error(`severidade desconhecida: ${severity}`);
    counts[severity] += 1;
  }
  const highest = severities.find((severity) => counts[severity] > 0) ?? "none";
  return { category, rating: ratings[highest], counts };
});

console.log("# Evidência do GitHub Code Quality\n");
console.log(`- Repositório: \`${repository}\``);
console.log(`- Commit: \`${commit}\``);
console.log(`- Gerado em UTC: \`${generatedAt}\``);
console.log(`- Achados abertos retornados: \`${findings.filter((item) => item?.state === "open").length}\`\n`);
console.log("| Métrica | Nota | Error | Warning | Note |");
console.log("| --- | --- | ---: | ---: | ---: |");
for (const row of rows) {
  const label = row.category[0].toUpperCase() + row.category.slice(1);
  console.log(`| ${label} | **${row.rating}** | ${row.counts.error} | ${row.counts.warning} | ${row.counts.note} |`);
}
