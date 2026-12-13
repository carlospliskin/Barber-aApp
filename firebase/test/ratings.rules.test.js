// RATE-2: el dueño ve el promedio de estrellas por barbero con una consulta de agregación
// (1 lectura por cada 1000 citas calificadas), sin leer las citas una por una.
import { readFileSync } from "node:fs";
import { after, before, beforeEach, describe, test } from "node:test";
import { assertFails, assertSucceeds, initializeTestEnvironment } from "@firebase/rules-unit-testing";
import { average, collection, count, doc, getAggregateFromServer, query, setDoc, where } from "firebase/firestore";
import { TRIAL } from "./licenses.js";

let env;
before(async () => {
  env = await initializeTestEnvironment({
    projectId: "demo-rules",
    firestore: { rules: readFileSync(new URL("../firestore.rules", import.meta.url), "utf8"), host: "127.0.0.1", port: 8085 },
  });
});
after(() => env.cleanup());
beforeEach(async () => {
  await env.clearFirestore();
  await env.withSecurityRulesDisabled(async (ctx) => {
    const f = ctx.firestore();
    await setDoc(doc(f, "tenants/ana"), { name: "Gold", ownerUid: "ana", timezone: "America/Mexico_City", createdAt: new Date(), license: TRIAL() });
    const appt = (id, stars) => setDoc(doc(f, `tenants/ana/appointments/${id}`), {
      clientUid: "cli", barberId: "b1", status: "COMPLETED", date: "2026-12-01", ...(stars ? { rating: { stars, at: new Date() } } : {}),
    });
    await appt("a1", 5);
    await appt("a2", 4);
    await appt("a3", null); // sin calificar: no cuenta
  });
});

const ratings = (d) => getAggregateFromServer(
  query(collection(d, "tenants/ana/appointments"), where("barberId", "==", "b1"), where("rating.stars", ">", 0)),
  { avg: average("rating.stars"), n: count() },
);

describe("RATE-2 promedio de estrellas por barbero", () => {
  test("el dueño lo consulta: promedio y cuántas", async () => {
    const r = await assertSucceeds(ratings(env.authenticatedContext("ana").firestore()));
    if (r.data().avg !== 4.5 || r.data().n !== 2) throw new Error(JSON.stringify(r.data()));
  });

  test("un cliente o un extraño no", async () => {
    await assertFails(ratings(env.authenticatedContext("cli").firestore()));
    await assertFails(ratings(env.authenticatedContext("otro").firestore()));
  });
});
