# Pendientes

Resumen de lo que falta, al **15 de diciembre de 2026**. El detalle de cada punto (cómo resolverlo y cómo probarlo) está
en [DEUDA_TECNICA.md](DEUDA_TECNICA.md) y en [PLAN.md](PLAN.md) (busca el ID); el orden por olas, en
[ESTRATEGIA.md](ESTRATEGIA.md); los bloques grandes, en [HOJA_DE_RUTA.md](HOJA_DE_RUTA.md).

**Prioridad:** P0 bloquea la publicación · P1 antes de publicar · P2 primeras semanas · P3 cuando haya tiempo.
**Esfuerzo:** S ≤ 2 h · M medio día a 1 día · L varios días.

## Estado general
- Fases 0 a 8.5 terminadas. Fase 9: eliminar cuenta ✅; **la publicación espera lo de la sección 1** (casi todo es de
  Play Console).
- Licencias (bloque 10), panel del CEO (bloque 11) e inicios nuevos (bloque 12) ✅.
- Sistema de diseño del lienzo (DS-1…DS-3-b) y barras de abajo como en el lienzo ✅ (12 dic):
  - Dueño: Hoy · Agenda · Catálogo · Clientes · Más (NAV-3).
  - Barbero: Hoy · Mi agenda · Perfil (NAV-4).
  - Cliente: Inicio · Reservar · Mis citas · Premios · Perfil (NAV-5), con «Tus sellos» y amigos que ya vinieron en
    Premios (NAV-5-b). Sin premios, no hay pestaña Premios.
- 14–15 dic: el cliente con ficha ya cancela (CANCEL-1, **P0**, publicado en prod); el dueño acepta términos y aviso
  de privacidad al crear su barbería (TERMS-1); una cuenta borrada no se recrea con el mismo uid (DEL-1).
- Reglas de Firestore en prod: última publicación el **14 dic** (CANCEL-1). **TERMS-1 y DEL-1 aún no están en prod**:
  se publican junto con la primera versión en Play (TERMS-1-b), porque las reglas de hoy y las nuevas no aceptan la
  misma app.
- Todo lo de la barbería está en `CarlosProjects/Barberia/` (app, backends de prueba, diseño y respaldos; ver su LEEME).
- Emuladores más rápidos (EMU-1: GPU de la Mac, 4 núcleos, arranque rápido).
- CI: tests unitarios, ktlint, reglas de Firestore (338), tests instrumentados (11) y 15 flujos de Maestro
  (`e2e/flows`, `scripts/e2e.sh`; también pasan en teléfono chico con `CHICO=1`).

## 1. Lo que te toca a ti (Carlos)

Nadie más puede hacerlo: piden tu cuenta de Google, tus contraseñas o tus datos.

| ID | Prioridad | Qué hacer | Dónde están los pasos |
|---|---|---|---|
| PLAY-0 | **P0** | Crear la cuenta de Play Console: personal, 25 USD, correo y sitio de tu dominio. Después, juntar **12 personas** para la prueba cerrada de **14 días** que Play exige a las cuentas personales nuevas. | [RELEASE.md](RELEASE.md) |
| PLAY-1 | **P0** | En Play Console poner `https://carlospliskin.github.io/medikapp-descargas/legal/privacidad.html` y `https://carlospliskin.github.io/medikapp-descargas/legal/eliminar-cuenta.html` y llenar «Seguridad de los datos». | [RELEASE.md](RELEASE.md) |
| AN-2 · NS-4-b · LOC-2 | **P0** | En esa misma sección de «Seguridad de los datos» declarar: Analytics, Diagnóstico de fallos, **ubicación aproximada** (opcional, «Voy en camino») y **ubicación precisa** (opcional, la de la barbería que da el dueño). | [RELEASE.md](RELEASE.md) |
| L1-h · L1-e | **P0** | Al subir el primer bundle: copiar la SHA-1 y SHA-256 de la **llave de firma de la app** (Play Console → Integridad de la app) a Firebase → app Android. Sin eso, «Entrar con Google» falla en lo instalado desde Play. | [RELEASE.md](RELEASE.md) |
| V3 · V3-c | **P0** | App Check está en modo monitor desde el 7 dic. Antes de exigirlo, agregar en App Check la SHA-256 de la llave de firma de Play. Exigirlo (Enforce) en Firestore y luego en Authentication solo cuando la app ya se instale desde Play y casi todas las peticiones salgan verificadas. | [RELEASE.md](RELEASE.md) |
| DEP-2 | **P0** | Capturar tu nombre y tu WhatsApp en el panel del proveedor (banco y CLABE ya no van en la app). | [FIREBASE.md](FIREBASE.md) |
| TERMS-1-d | P1 | `legal/terminos.html` no menciona Ordo Barbería ni The Room (habla de la farmacia). Agregar una sección de la barbería, como la 13 del aviso de privacidad. Al cambiar el texto, avísame para subir `LegalTerms.VERSION`. | [PLAN.md](PLAN.md) |
| DEL-1-b | P1 | En `legal/eliminar-cuenta.html` (apartado de la barbería) decir que se guarda una marca con el identificador interno y la fecha del borrado, sin nombre ni correo. | [PLAN.md](PLAN.md) |
| TERMS-1-b | P0 | Darme el sí para publicar las reglas en prod **justo antes** de subir la primera versión a Play (cuenta de Ordo). | [PLAN.md](PLAN.md) |
| EDAD-1 | P1 | Play → Público objetivo: marcar solo 13-15, 16-17 y 18+ (edad mínima 13). Que el abogado revise la sección 11 del aviso de Ordo. | [RELEASE.md](RELEASE.md) |
| BR-5 | P2 | Subir a Play el ícono 512 y el gráfico destacado en negro y oro (los de `../diseno/play/TheRoom-PlayStore` siguen en crema). | [RELEASE.md](RELEASE.md) |
| X3 | — | El ícono de marca sigue abierto en ESTRATEGIA («tijeras provisionales»), pero BR-4 ya puso el poste negro y oro. **Confirmar si se da por cerrado.** | [ESTRATEGIA.md](ESTRATEGIA.md) |

## 2. Antes de publicar (los hago yo)

| ID | Prioridad | Esfuerzo | Qué falta | Qué necesito de ti |
|---|---|---|---|---|
| SMALL-1-b | P3 | S | El botón «+ Agendar cliente» se encoge al bajar la lista (no tapa renglones en pantalla chica). | Nada. |
| A7-d-b | P3 | S | Al llegar al límite diario de borrados, decir cuánto se borró. | Nada. |
| CUT-2 | P3 | M | Foto de referencia del corte con la cámara, guardada solo en el teléfono. | Tu sí: es función nueva. |
| NEWS-2 | P2 | S | Ver llegar un aviso de noticias por FCM: en la consola de Firebase → Messaging, mandar uno al tema `news_clients` o `news_owners` y revisar que suene con la app cerrada y abierta. | El A33 con release ya tiene permiso de avisos y la revisión de NEWS-3 programada (13 dic). Falta que Carlos mande el aviso de prueba (llega a todos los del tema). |
| PLN-5 | P2 | S | Publicar `web/planes.html` junto con las páginas de Play. Si cambian los precios, cambiar también `PlanPrices.kt`. | Que la barbería tenga su página en el sitio de Ordo. |

## 3. Por decidir (tú)

| ID | Qué hay que decidir |
|---|---|
| ESC-0 | ⏸ Decidido (13 dic): **después** de publicar y ver la app en público. Hasta entonces, Spark. |

## 4. Primeras semanas después de publicar (P2)

| ID | Esfuerzo | Qué falta |
|---|---|---|
| R2 | S | El precio de la cita lo escribe la app del cliente (se valida entero ≥ 0); solo importa si algún día se cobra en la app. |
| VT-3 | M | Las reglas no pueden comprobar que lo sumado a Ventas sea exactamente el precio de la cita: un empleado podría inflar sus números. Aceptado por ahora. |

## 5. Cuando haya tiempo (P3)

| ID | Esfuerzo | Qué falta |
|---|---|---|
| R-2 | L | Tableta: dos paneles con `WindowSizeClass`. ⏸ Pospuesto (13 dic): el foco es el teléfono. |
| PL-2 | — | El dueño no puede subir el comprobante de pago desde la app (sin Storage en Spark); va por WhatsApp. |

## 6. Parciales o sin verificar

| ID | Qué falta |
|---|---|
| A7-d | Al llegar al límite diario de Spark ya se avisa; falta contar lo borrado. Probado solo con tests (el emulador no tiene cuotas). |
| CANCEL-1 | Publicado en prod el 14 dic; falta cancelar una cita desde un teléfono contra prod. |
| TERMS-1 | La casilla se vio en el emulador (15 dic); falta verla en un teléfono con la versión de Play. |
| A16-f | Borrar la caché al cerrar sesión: verificado solo de forma indirecta; falta comprobarlo en un teléfono. |
| N1-b | 13 dic, A33 con prod: «Avisar por WhatsApp» sale solo en la cita del cliente sin app y abre WhatsApp. Ese WhatsApp no tiene cuenta, así que falta ver el mensaje armado en un teléfono con WhatsApp en uso. |
| NAV-5-b | «Tus sellos» se probó en el emulador; el índice nuevo se publicó en prod el 12 dic y falta verlo en un teléfono contra prod. |
| Q3 | ktlint ya corre; detekt espera una versión estable compatible con Kotlin 2.4. |
| C17 | Editar el catálogo sin red falla con aviso. Aceptado para el lanzamiento. |
| OEM-1-b | Probar en un Xiaomi u Honor real (con algún tester de la prueba cerrada) que el aviso de noticias llega después de tocar «¿No te llegan los avisos?» → Sin restricciones. |

## Fuera del plan Spark
Necesitan Cloud Functions o Storage (plan Blaze, ver ESC-0). Se retoman solo si se cambia de plan:
- **NT-2:** avisos inmediatos al teléfono (push con FCM) cuando entra una cita.
- **PLN-3:** cobro con tarjeta (Mercado Pago) y activación automática de la licencia.
- **CUT-2 con nube:** subir la foto del corte (hoy, si se aprueba CUT-2, solo se guarda en el teléfono).
