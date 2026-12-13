// NEWS-1: noticias del CEO. news/clients y news/owners: las lee cualquiera con sesión; solo el CEO (vendors/{uid}) escribe.
import { readFileSync } from "node:fs";
import { after, before, beforeEach, describe, test } from "node:test";
import { assertFails, assertSucceeds, initializeTestEnvironment } from "@firebase/rules-unit-testing";
import { collection, deleteDoc, doc, getDoc, getDocs, serverTimestamp, setDoc, Timestamp } from "firebase/firestore";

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
  await env.withSecurityRulesDisabled((ctx) => setDoc(doc(ctx.firestore(), "vendors/ceo"), { name: "Carlos" }));
});

const db = (uid) => env.authenticatedContext(uid).firestore();
const item = (extra = {}) => ({ id: "n1", title: "Próximamente", body: "Una red de barberías", at: Timestamp.now(), ...extra });
const news = (items, extra = {}) => ({ items, updatedAt: serverTimestamp(), ...extra });

describe("NEWS-1 noticias del CEO", () => {
  test("el CEO publica a clientes y a dueños", async () => {
    await assertSucceeds(setDoc(doc(db("ceo"), "news/clients"), news([item()])));
    await assertSucceeds(setDoc(doc(db("ceo"), "news/owners"), news([item({ title: "Promo" })])));
  });

  test("nadie más escribe, y no hay otros documentos", async () => {
    await assertFails(setDoc(doc(db("ana"), "news/clients"), news([item()])));
    await assertFails(setDoc(doc(db("ceo"), "news/todos"), news([item()])));
    await assertFails(deleteDoc(doc(db("ceo"), "news/clients")));
  });

  test("forma: máximo 20, título 1-60, texto 1-300, sin campos de más", async () => {
    const d = doc(db("ceo"), "news/clients");
    await assertFails(setDoc(d, news(Array.from({ length: 21 }, (_, i) => item({ id: `n${i}` })))));
    await assertFails(setDoc(d, news([item({ title: "" })])));
    await assertFails(setDoc(d, news([item({ title: "x".repeat(61) })])));
    await assertFails(setDoc(d, news([item({ body: "x".repeat(301) })])));
    await assertFails(setDoc(d, news([item()], { extra: 1 })));
    await assertFails(setDoc(d, { items: [item()], updatedAt: Timestamp.fromMillis(0) }));
    await assertSucceeds(setDoc(d, news([]))); // borrar la última deja la lista vacía
  });

  test("cualquiera con sesión lee su documento; sin sesión no y no se listan", async () => {
    await env.withSecurityRulesDisabled((ctx) => setDoc(doc(ctx.firestore(), "news/clients"), { items: [item()], updatedAt: new Date() }));
    await assertSucceeds(getDoc(doc(db("ana"), "news/clients")));
    await assertSucceeds(getDoc(doc(db("ana"), "news/owners")));
    await assertFails(getDoc(doc(env.unauthenticatedContext().firestore(), "news/clients")));
    await assertFails(getDocs(collection(db("ana"), "news")));
  });
});
