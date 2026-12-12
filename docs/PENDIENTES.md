# Pendientes

Resumen de lo que falta, al **12 de diciembre de 2026**. El detalle de cada punto (cómo resolverlo y cómo probarlo) está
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
- Reglas e índices de Firestore **al día en prod** (última publicación: 12 dic, NAV-5-b; antes INV-1 el 11 dic). Se
  publica el archivo completo, así que lo de EM-4 y LOC-1 ya está en prod.
- Emuladores más rápidos (EMU-1: GPU de la Mac, 4 núcleos, arranque rápido).
- CI: tests unitarios, ktlint, reglas de Firestore (311), tests instrumentados (10) y 12 flujos de Maestro
  (`e2e/flows`, `scripts/e2e.sh`).

## 1. Lo que te toca a ti (Carlos)

Nadie más puede hacerlo: piden tu cuenta de Google, tus contraseñas o tus datos.

| ID | Prioridad | Qué hacer | Dónde están los pasos |
|---|---|---|---|
| PLAY-1 | **P0** | En Play Console poner `https://carlospliskin.github.io/medikapp-descargas/legal/privacidad.html` y `https://carlospliskin.github.io/medikapp-descargas/legal/eliminar-cuenta.html` y llenar «Seguridad de los datos». | [RELEASE.md](RELEASE.md) |
| AN-2 · NS-4-b · LOC-2 | **P0** | En esa misma sección de «Seguridad de los datos» declarar: Analytics, Diagnóstico de fallos, **ubicación aproximada** (opcional, «Voy en camino») y **ubicación precisa** (opcional, la de la barbería que da el dueño). | [RELEASE.md](RELEASE.md) |
| L1-h · L1-e | **P0** | Al subir el primer bundle: copiar la SHA-1 y SHA-256 de la **llave de firma de la app** (Play Console → Integridad de la app) a Firebase → app Android. Sin eso, «Entrar con Google» falla en lo instalado desde Play. | [RELEASE.md](RELEASE.md) |
| V3 · V3-c | **P0** | App Check está en modo monitor desde el 7 dic. Antes de exigirlo, agregar en App Check la SHA-256 de la llave de firma de Play. Exigirlo (Enforce) en Firestore y luego en Authentication solo cuando la app ya se instale desde Play y casi todas las peticiones salgan verificadas. | [RELEASE.md](RELEASE.md) |
| DEP-2 | **P0** | Capturar tu nombre y tu WhatsApp en el panel del proveedor (banco y CLABE ya no van en la app). | [FIREBASE.md](FIREBASE.md) |
| EDAD-1 | P1 | Play → Público objetivo: marcar solo 13-15, 16-17 y 18+ (edad mínima 13). Que el abogado revise la sección 11 del aviso de Ordo. | [RELEASE.md](RELEASE.md) |
| BR-5 | P2 | Subir a Play el ícono 512 y el gráfico destacado en negro y oro (los de `TheRoom-PlayStore` siguen en crema). | [RELEASE.md](RELEASE.md) |
| X3 | — | El ícono de marca sigue abierto en ESTRATEGIA («tijeras provisionales»), pero BR-4 ya puso el poste negro y oro. **Confirmar si se da por cerrado.** | [ESTRATEGIA.md](ESTRATEGIA.md) |

## 2. Antes de publicar (los hago yo)

| ID | Prioridad | Esfuerzo | Qué falta | Qué necesito de ti |
|---|---|---|---|---|
| MODE-2 | P1 | S | El dueño que se une como cliente a su propia barbería ve «Sin conexión» en el teléfono real. En el emulador funciona, así que la causa está en prod (red o App Check). | El Samsung conectado para sacar `adb logcat` con un QA contra prod. |
| REF-1-b | P1 | S | `unirse.html` (sitio de Ordo) pasa solo el código `c`, no quién invitó `r`: la invitación se pierde si el amigo entra por la web (`barberia://unirse?c=…&r=…` y `referrer=c%3D…%26r%3D…`). | Nada (es el repo del sitio de Ordo). |
| Q-R-a | P1 | S | Probar el escáner del QR en un teléfono real (`unirse.html` ya está publicado). | El teléfono. |
| E2E-1 (OWN-3, DS-3-c, NAV-5) | P1 | S | Correr los 12 flujos de Maestro: 01, 02, 04, 05, 06, 07 y 08 cambiaron y no se han corrido. | Permiso para **resembrar**: `e2e/seed.mjs` borra los datos de los emuladores. |
| PLN-5 | P2 | S | Publicar `web/planes.html` junto con las páginas de Play. Si cambian los precios, cambiar también `PlanPrices.kt`. | Que la barbería tenga su página en el sitio de Ordo. |

## 3. Por decidir (tú)

| ID | Qué hay que decidir |
|---|---|
| REF-1-c | El premio por invitar a un amigo. Hoy: un sello extra para cada uno cuando el amigo va a su primera cita. |
| SRV-2 | Reservar dos servicios en una cita (corte + barba como servicios, no como extra). Cambia la cita, el cálculo de horarios y las reglas. |
| ESC-0 | Pasar a Blaze con alerta de presupuesto (el código no cambia). Desbloquea lo de «Fuera del plan Spark». |
| BIO-2 | Entrar con huella después de cerrar sesión (credencial cifrada). Solo si se pide; no aplica a cuentas de Google. |
| PROX-2 | De noche, que el inicio del personal muestre las citas de mañana. Necesita otra escucha (lecturas). Solo si se pide. |

## 4. Primeras semanas después de publicar (P2)

| ID | Esfuerzo | Qué falta |
|---|---|---|
| R2 | S | El precio de la cita lo escribe la app del cliente (se valida entero ≥ 0); solo importa si algún día se cobra en la app. |
| VT-3 | M | Las reglas no pueden comprobar que lo sumado a Ventas sea exactamente el precio de la cita: un empleado podría inflar sus números. Aceptado por ahora. |

## 5. Cuando haya tiempo (P3)

| ID | Esfuerzo | Qué falta |
|---|---|---|
| R-2 | L | Tableta: dos paneles con `WindowSizeClass`. |
| PL-2 | — | El dueño no puede subir el comprobante de pago desde la app (sin Storage en Spark); va por WhatsApp. |

## 6. Parciales o sin verificar

| ID | Qué falta |
|---|---|
| A7-d | Al llegar al límite diario de Spark ya se avisa; falta contar lo borrado. Probado solo con tests (el emulador no tiene cuotas). |
| A16-f | Borrar la caché al cerrar sesión: verificado solo de forma indirecta; falta comprobarlo en un teléfono. |
| N1-b | El botón de WhatsApp abre el enlace correcto; falta probarlo en un teléfono con WhatsApp instalado. |
| NAV-5-b | «Tus sellos» se probó en el emulador; el índice nuevo se publicó en prod el 12 dic y falta verlo en un teléfono contra prod. |
| Q3 | ktlint ya corre; detekt espera una versión estable compatible con Kotlin 2.4. |
| C17 | Editar el catálogo sin red falla con aviso. Aceptado para el lanzamiento. |

## Fuera del plan Spark
Necesitan Cloud Functions o Storage (plan Blaze, ver ESC-0). Se retoman solo si se cambia de plan:
- **NT-2:** avisos inmediatos al teléfono (push con FCM) cuando entra una cita.
- **PLN-3:** cobro con tarjeta (Mercado Pago) y activación automática de la licencia.
- **CUT-2:** foto de referencia del corte (hoy solo podría guardarse en el teléfono).
