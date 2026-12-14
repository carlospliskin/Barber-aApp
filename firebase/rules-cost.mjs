#!/usr/bin/env node
// MOV-1-c: cuánto "cuesta" evaluar las reglas en las escrituras más pesadas (citas, ventas, propinas).
//
// Corre cada test elegido solo, en un proyecto propio del emulador, y suma las expresiones evaluadas del reporte de
// cobertura (`:ruleCoverage`). El emulador cuenta cada subexpresión, así que el número NO es el de Google (límite de
// 1000 por petición): sirve para comparar. Falla si alguna crece más de MARGEN sobre la base de rules-cost.json.
//
// Uso (con el emulador de Firestore en 8085): node rules-cost.mjs          → compara
//                                             node rules-cost.mjs --base   → guarda la base nueva
import { execFileSync } from "node:child_process";
import { readFileSync, rmSync, writeFileSync } from "node:fs";
import { fileURLToPath } from "node:url";

const MARGEN = 0.15;
const CASOS = {
  mover: ["move", "el dueño la corre 15 min"],
  atender_con_venta: ["sales", "el dueño o el barbero de la cita suman la venta al atender"],
  propina: ["tips", "su barbero o el dueño ponen la propina"],
  deshacer: ["undo", "el dueño la deshace dentro de 15 min"],
  reservar: ["booking", "un cliente reserva: cita + bloques en el mismo batch"],
  cancelar_cliente: ["booking", "CANCEL-1 el cliente con ficha cancela con tiempo"],
};

function total(node) {
  return (node.values ?? []).reduce((s, v) => s + v.count, 0) + (node.children ?? []).reduce((s, c) => s + total(c), 0);
}

const medido = {};
for (const [nombre, [archivo, prueba]] of Object.entries(CASOS)) {
  const proyecto = `demo-cost-${nombre.replaceAll("_", "-")}-${Date.now()}`;
  const tmp = new URL(`./test/_cost_${nombre}.test.js`, import.meta.url);
  writeFileSync(tmp, readFileSync(new URL(`./test/${archivo}.rules.test.js`, import.meta.url), "utf8").replaceAll('"demo-rules"', `"${proyecto}"`));
  try {
    execFileSync("node", ["--test", `--test-name-pattern=${prueba.replace(/[.*+?^${}()|[\]\\]/g, "\\$&")}`, fileURLToPath(tmp)], { stdio: "pipe" });
  } finally {
    rmSync(tmp);
  }
  const res = await fetch(`http://127.0.0.1:8085/emulator/v1/projects/${proyecto}:ruleCoverage`);
  medido[nombre] = (await res.json()).report.reduce((s, n) => s + total(n), 0);
}

const baseUrl = new URL("./rules-cost.json", import.meta.url);
if (process.argv.includes("--base")) {
  writeFileSync(baseUrl, JSON.stringify(medido, null, 2) + "\n");
  console.log("Base guardada:", medido);
} else {
  const base = JSON.parse(readFileSync(baseUrl, "utf8"));
  let mal = false;
  for (const [k, v] of Object.entries(medido)) {
    const b = base[k];
    const pct = b ? Math.round((v / b - 1) * 100) : 0;
    const pasa = !b || v <= b * (1 + MARGEN);
    mal ||= !pasa;
    console.log(`${pasa ? "✔" : "✖"} ${k}: ${v} (base ${b ?? "—"}, ${pct >= 0 ? "+" : ""}${pct}%)`);
  }
  if (mal) {
    console.error(`Alguna escritura creció más de ${MARGEN * 100}%: revisa que no te acerques al límite de Google antes de subir la base.`);
    process.exit(1);
  }
}
