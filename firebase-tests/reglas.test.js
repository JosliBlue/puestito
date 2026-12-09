// Pruebas de firestore.rules contra el emulador.
// Correr desde esta carpeta:  npm install  y luego  npm test
import { readFileSync } from "node:fs";
import { after, before, beforeEach, test } from "node:test";
import {
  assertFails,
  assertSucceeds,
  initializeTestEnvironment,
} from "@firebase/rules-unit-testing";
import { doc, getDoc, setDoc, collection, getDocs } from "firebase/firestore";

let env;

before(async () => {
  env = await initializeTestEnvironment({
    projectId: "demo-puestito",
    firestore: { rules: readFileSync("../firestore.rules", "utf8") },
  });
});

beforeEach(async () => {
  await env.clearFirestore();
});

after(async () => {
  await env.cleanup();
});

const ana = () => env.authenticatedContext("ana").firestore();
const beto = () => env.authenticatedContext("beto").firestore();
const anonimo = () => env.unauthenticatedContext().firestore();

test("un usuario crea y lee su propio documento", async () => {
  await assertSucceeds(setDoc(doc(ana(), "usuarios/ana"), { correo: "ana@x.com" }));
  await assertSucceeds(getDoc(doc(ana(), "usuarios/ana")));
});

test("un usuario escribe y lee en sus subcolecciones (también anidadas)", async () => {
  await assertSucceeds(setDoc(doc(ana(), "usuarios/ana/productos/p1"), { nombre: "Gaseosa" }));
  await assertSucceeds(setDoc(doc(ana(), "usuarios/ana/productos/p1/precios/x"), { valorCompra: 10 }));
  await assertSucceeds(setDoc(doc(ana(), "usuarios/ana/fiados/f1/abonos/a1"), { valor: 5 }));
  await assertSucceeds(getDocs(collection(ana(), "usuarios/ana/productos")));
});

test("un usuario NO puede leer ni escribir datos de otro", async () => {
  await env.withSecurityRulesDisabled(async (ctx) => {
    await setDoc(doc(ctx.firestore(), "usuarios/ana/productos/p1"), { nombre: "Gaseosa" });
  });
  await assertFails(getDoc(doc(beto(), "usuarios/ana")));
  await assertFails(getDoc(doc(beto(), "usuarios/ana/productos/p1")));
  await assertFails(getDocs(collection(beto(), "usuarios/ana/productos")));
  await assertFails(setDoc(doc(beto(), "usuarios/ana/productos/p2"), { nombre: "Hack" }));
});

test("sin sesión no se puede leer ni escribir nada", async () => {
  await assertFails(getDoc(doc(anonimo(), "usuarios/ana")));
  await assertFails(setDoc(doc(anonimo(), "usuarios/ana"), { correo: "x" }));
});

test("no se puede escribir fuera de usuarios/{uid}", async () => {
  await assertFails(setDoc(doc(ana(), "productos/p1"), { nombre: "suelto" }));
  await assertFails(getDocs(collection(ana(), "usuarios")));
});
