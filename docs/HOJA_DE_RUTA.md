# Hoja de ruta: del MVP a vender (diciembre 2026)

Orden de trabajo acordado después de N6. Cada bloque sigue las reglas de siempre: TDD, huecos en `PLAN.md`,
prueba de punta a punta en el emulador, mapa al día, commit y CI en verde.

| # | Bloque | Por qué va en este orden | Tamaño |
|---|---|---|---|
| 10 | **Licencias y 15 días gratis** (LIC) | Sin esto no se puede cobrar. Toca reglas y datos: mejor antes de rediseñar | M |
| 11 ✅ | **Panel del CEO** (CEO) | Activar, suspender y ver barberías desde el teléfono, sin la consola | M |
| 12 | **Módulo de componentes + rediseño del inicio, pensado para tableta** (UI) | El inicio nuevo se arma con componentes ya listos; tableta Android desde el diseño | L |
| 13 | **Catálogo de cortes con imágenes y la cámara** (CUT) | Gusta en la venta; no bloquea nada | M |
| 14 | **Preparar el crecimiento: Spark → Blaze** (ESC) | Se activa cuando haya clientes que pagan | S |
| 15 | **KMP e iOS** (KMP) | Al último, como se decidió. Primero se termina Android (teléfono y tableta) | L |

Lo tuyo sigue en paralelo: L1 (proyecto real), L2 (llave), PLAY-1 (páginas y formulario) y N6-a (Google real).

---

## 10 · Licencias y 15 días gratis (copiado del modelo de la farmacia) ✅

**Hecho (6 dic 2026).** Módulo `:feature:license:domain` (`LicensePolicy`), reglas `vigente`/`licenciaValida`/`nuevaPrueba`/`licensed`,
`vendors/{uid}` y `licenseHistory`. Al vencer, el cliente no puede reservar y el personal no puede agendar sin app; nada se borra.
El dueño ve una tarjeta roja en el inicio cuando quedan ≤5 días de prueba o ≤15 de plan pagado, y el plan en Ajustes.
El límite de barberos (Básico 3, Pro 5, prueba 5) se revisa al agregar o reactivar un barbero. Lo que quedó abierto está en
PLAN.md (huecos LIC-*). Lo de abajo es el diseño original.

La farmacia (MedikApp) ya lo resolvió en Spark, sin Cloud Functions ni custom claims. Se trae igual:

- `tenants/{id}.license = { status: TRIAL | ACTIVE | REVOKED, plan, expiresAt }`.
  - Al registrarse el dueño, la regla **obliga** a `TRIAL` con `expiresAt <= ahora + 15 días + 1 h` (hora del servidor).
    Nadie puede darse más días desde la app.
  - «Permanente» = `ACTIVE` sin fecha. Una prueba siempre vence.
  - Solo el proveedor (CEO) cambia `license`. El dueño no puede tocarla.
- Función `licensed(t)` en las reglas: `vigente(license)`. Cuesta **1 lectura extra** por escritura protegida (aceptable).
- Qué pasa al vencer (propuesta, a decidir contigo):
  - Los clientes **no pueden reservar** citas nuevas. Ven "Esta barbería no está recibiendo reservas en línea".
  - El dueño y los barberos **ven todo** y pueden completar o cancelar lo que ya estaba. No pueden crear citas nuevas.
  - Nada se borra. Al renovar, todo sigue igual.
- Aviso al dueño: banner "Te quedan N días de prueba" desde el día 10, y "Tu prueba terminó" con el contacto para pagar.
- `tenants/{id}/licenseHistory/{id}`: quién activó, plan, vigencia, nota y monto cobrado. Solo se crea; no se edita ni se borra.
- Las barberías ya creadas (solo de prueba) reciben la licencia con un script del emulador. En producción aún no hay ninguna.

## 11 · Panel del CEO

> ✅ Hecho en teléfono (módulos `feature/vendor/*`). Pendientes: VEN-1..3 en PLAN.md.

También como la farmacia: `vendors/{uid}` se crea **solo desde la consola de Firebase** (la app no puede). Si tu cuenta
tiene ese documento, la app te muestra la sección **Barberías**:

- Lista en grupos: en prueba, por vencer, vencidas (por cobrar), activas y suspendidas.
  Las reglas permiten `list` de `tenants` **solo al proveedor**. Hoy nadie puede listar (H5); eso se conserva para los demás.
- Acciones:
  - **Activar**: plan y vigencia (1 mes, 6 meses, 1 año o permanente). Si renuevas antes de que venza, se suma desde el vencimiento.
  - **Suspender** y **reanudar**.
  - Anotar el **pago** (monto y nota), que va a `licenseHistory`.
- Números rápidos: barberías totales, en prueba, de pago, ingresos del mes (sumando `licenseHistory`).
- Costo: una lectura por barbería al abrir el panel. Con 100 barberías son 100 lecturas, nada.

Otras cosas de la farmacia que conviene traer:

| De la farmacia | Para la barbería | Cuándo |
|---|---|---|
| `acceptedTerms` (versión + hora del servidor al aceptar términos y privacidad) | Prueba legal de que el dueño aceptó; va con PLAY-1 | ✅ 14 dic (TERMS-1) |
| `deletedAccounts/` (que una cuenta borrada no se vuelva a crear con datos viejos) | Revisar contra A7 | ✅ 14 dic (DEL-1) |
| Sistema de diseño en `commonMain` (`nucleo/design`: tema, textos, componentes, estados de lista) | Modelo para el módulo de componentes listo para KMP | Bloque 12 |
| `BRIEF_REDISENO_TABLETA.md` (cómo pensaron la tableta) | Base para el brief del inicio nuevo | Bloque 12 |
| Estructura KMP (`shared` + `caja-ui` común a tableta y PC) | Cómo partir los módulos cuando llegue iOS | Bloque 15 |
| Sitio y páginas legales publicadas en GitHub Pages | Ya hay `web/`; copiar el estilo y los textos legales adaptados | PLAY-1 |

No se trae: sucursales, emparejar tabletas con código de 10 minutos, existencias ni ventas. Son de la farmacia.

## Plan de venta para los dueños (propuesta para que decidas)

Precios en pesos mexicanos. Se ajustan después de hablar con las primeras 5–10 barberías.

Decidido (7-dic): Básico 3 y Pro 5, anual o de por vida. **Actualizado (9-dic, PLN-1):** se agregan **Equipo (10)** y el **mensual**.
La lista vive en `PlanPrices.kt` (solo la ve el CEO) y en `web/planes.html` (pública). Precios con IVA incluido.

| Plan | Barberos activos | Mensual | Anual | De por vida |
|---|---|---|---|---|
| **Prueba** | 5 (todo incluido) | — | 15 días gratis, sin tarjeta | — |
| **Básico** | 3 | $249 | **$1,990** | **$4,990** |
| **Pro** | 5 | $429 | **$3,490** | **$8,490** |
| **Equipo** | 10 | $599 | **$4,990** | **$11,990** |
| **Fundador** (primeras 20) | igual que su plan | — | 50 % el primer año ($995 / $1,745 / $2,495) | — |

El mensual cuesta más que el anual entre 12 (el anual ahorra unos 4 meses) para empujar al anual.

Por qué esos números:
- **Anual** ≈ 10 meses de un mensual de $199 / $349: el dueño siente que se lleva 2 meses gratis.
- **De por vida ≈ 2.5 años de anual.** Se paga solo en 2.5 años para el dueño, y para ti es dinero por adelantado.
  Más barato (2×) canibaliza el anual; más caro (4×) casi nadie lo compra.
- A ti cada barbería te cuesta casi nada en Firebase (centavos de dólar al mes en Blaze), así que «de por vida» es
  sostenible mientras la app exista. Conviene decir en los términos que es **de por vida del producto**, no para siempre pase lo que pase.
- Renovar antes de que venza suma el año desde el vencimiento (no se pierden días). Cambiar de Básico a Pro: se cobra la
  diferencia proporcional y se activa Pro (lo haces desde el panel, bloque 11).

Cómo cobrar al principio, sin pasarela:
- Transferencia, OXXO o un link de pago. Tú activas en el panel y anotas el pago.
- Siguiente fase (PLN-3): Mercado Pago (link y suscripción mensual con tarjeta) y activación automática; necesita Blaze.
- **Importante con Google Play (PLN-2, ya aplicado):** la app **no** debe tener botón ni link para pagar, ni precios ni CLABE. Eso obligaría a usar la facturación de
  Play, que cobra comisión. Se vende por fuera (WhatsApp, sitio, visita) y la app solo muestra el estado y "contacta a tu proveedor".
- Los planes se guardan en `license.plan`. El límite de barberos se revisa en la app (dominio); también en las reglas (LIC-1, `activeCount`).

## ¿La capa gratuita alcanza para 100 barberías?

**No.** Medido otra vez el 12 dic (con FOL-1, AG-6/7, RATE-1 y ESC-3): Spark alcanza para unas **31 barberías activas**
(~25 dejando 20 % de margen). El 9 dic eran ~36. Para 100 hay que pasar a Blaze.

**Medición del 12 dic** (`build/lecturas.md`): los mismos 11 recorridos pasaron de **147 a 178 lecturas (+21 %)**, más
13 del recorrido nuevo 12 (premio). Casi todo es el **inventario** (`inventory/stock`, 1 documento): AG-7 lo escucha
en la agenda y cada pantalla abría su propio listener (8 lecturas en el mostrador, 1–2 en los demás). **ESC-3** lo
comparte como el catálogo (sigue en tiempo real): 178 → **170** (−4.5 %), el inventario quedó en 1 lectura por recorrido.

**Por persona y por día** (barbería de 20 citas al día, 1 dueño, 2 barberos, ~30 clientes que abren la app):

| Quién | Qué hace en un día | Lecturas al día |
|---|---|---|
| Dueño | Abre la app ~10 veces (8 al entrar + 1 por cada una de las 20 citas del día), cobra, vende, mira clientes | ~340 |
| Barbero | Abre ~10 veces y solo ve sus ~10 citas, cobra las suyas | ~200 cada uno |
| Cliente | Ese día: entra y reserva (~17), confirma o avisa «voy en camino» (~12), califica (+1) | ~15–30 (solo los días que la abre) |
| Listeners abiertos | Cada cambio de una cita (reservar, confirmar, cobrar) le cuesta 1 lectura a cada teléfono del equipo que la tiene abierta | ~150 |

Total: 340 + 2 × 200 + ~800 (clientes) + ~150 ≈ **1 700 por barbería al día** → 50 000 ÷ 1 700 ≈ **29 barberías**;
con ESC-3 (−4.5 %) ≈ 1 620 → **~31 barberías**.

**Otras cuotas de Spark** (estimadas leyendo el código, no medidas):

| Cuota | Gratis | Una barbería al día | Alcanza para |
|---|---|---|---|
| Lecturas | 50 000 al día | ~1 620 | **~31 barberías (el límite que manda)** |
| Escrituras | 20 000 al día | ~200 (≈9 por cita + mostrador) | ~95 barberías |
| Borrados | 20 000 al día | casi 0 | — |
| Almacenamiento | 1 GiB | ~20 MB al año (citas con sus índices) | ~1.5–2 años con 29 barberías; luego archivar citas viejas o Blaze |
| Salida de red | 10 GiB al mes | — | ~3 GiB al mes con la cuota de lecturas llena |
| Auth (correo y Google) | sin límite práctico | — | — |
El límite que manda son las **50 000 lecturas al día**, y son de todo el proyecto, no de cada barbería.

**Medición** (`scripts/lecturas.sh`: corre cada recorrido de Maestro con el medidor `core/firebase/ReadMeter.kt` y cuenta
lo que cobra Firestore; detalle por colección en `build/lecturas.md`). Cada recorrido incluye entrar a la app:

| Recorrido | Antes (ESC-1) | Tras ESC-2 |
|---|---|---|
| Entrar y una pantalla del dueño (estilos, plan) | 13–14 | 6–7 |
| Agenda de mañana (2–3 citas en la semilla) | 28 | 15 |
| Cobrar una cita | 24 | 17 |
| Cliente: ver horarios y reservar | 22 | 16 |
| Cliente: cancelar | 12 | 10 |
| Mostrador (vender y deshacer) | 21 | 15 |
| Agendar en un hueco / mover una cita | 25–28 | 15–18 |
| **Los 11 recorridos** | **224** | **147 (−34 %)** |

**Hallazgo de ESC-1, ya resuelto (ESC-2):** el catálogo (1 documento) y la barbería se releían en **cada pantalla**
(cada una abría su propio listener). Ahora hay un listener compartido y la barbería se guarda 2 min en memoria: el
catálogo bajó de 7–9 lecturas por recorrido a 1 y la barbería de 5–8 a 2–3.

**Un día de una barbería** (20 citas, 3 personas, 30 clientes que abren la app), con lo medido:

| Qué | Antes (ESC-1) | Tras ESC-2 |
|---|---|---|
| Equipo abriendo la agenda (3 × 10 veces: entrar + 20 citas del día) | ~1 050 | ~810 |
| Clientes viendo horarios y reservando (30 × lo medido) | ~660 | ~480 |
| Cobrar, cancelar, no-show, mover | ~100 | ~80 |
| **Total por barbería** | **~1 800** | **~1 370** |

Con eso: 50 000 ÷ 1 370 = **~36 barberías** (eran ~28). Lo que más pesa ahora son las citas del día en la agenda, que
crecen con cada cita (1 lectura por cita cada vez que se abre en frío). Las escrituras (20 000 al día)
no son el límite. Auth con correo y Google no tiene límite práctico en Spark.
Volver a medir con `scripts/lecturas.sh` después de cada bloque grande.

**El riesgo:** si se acaba la cuota, la app falla para **todas** las barberías hasta la medianoche del Pacífico
(2 de la mañana en México). Por eso:

1. Mientras no haya clientes de pago, Spark está bien.
2. Con el primer cliente que paga, conviene pasar a **Blaze** (pago por uso) con una **alerta de presupuesto**.
   - Con 100 barberías serían unas 130 000–180 000 lecturas al día. Pagando solo lo que pasa de lo gratis, son centavos de dólar al día.
   - El código no cambia. Las reglas "solo Spark" del proyecto (sin Functions, Storage ni SMS) se pueden mantener, y se relajan
     solo si hace falta (por ejemplo, fotos de cortes en Storage).
3. Mantenerlo "preparado para crecer":
   - Un solo proyecto para todas las barberías (ya es así).
   - Nada de `list` abiertos (ya es así).
   - Caché local y el tema en memoria (ya es así).
   - Medir lecturas por pantalla con `scripts/lecturas.sh` después de cada bloque grande (ESC-1, hecho).

## 12 · Módulo de componentes y rediseño del inicio (teléfono y tableta) ⏳

**Avance (6 dic 2026):** `core:designsystem` ya tiene `Tone` (info / aviso ámbar / peligro rojo), `BarberNotice`,
`BarberNoticeCard`, `BarberFormDialog` (no queda bajo el teclado) y `BarberTimeField` / `BarberDateField` (sin teclado).
**Inicio nuevo del personal (hecho, teléfono):** tarjetas sin íconos; la navegación sí los lleva (6 dic: la flecha de volver y la barra inferior con ícono + texto se ven mejor): "Hoy" con la siguiente cita, citas
y dinero esperado del día en números grandes (`BarberTile`), "+ Agendar cliente", "Catálogo", primeros pasos y el
código en una línea que abre el QR. Abajo, barra con íconos: **Hoy · Clientes · Ajustes** (`BarberNavBar`).
Ajustes junta plan, zona, colores y la cuenta.
**Inicio nuevo del cliente (hecho, teléfono):** pestañas **Inicio · Mis citas · Ajustes**; en Inicio, "Tu próxima cita"
en grande con la cuenta regresiva, reservar y los puntos. Falta: tableta (dos paneles) y la pantalla de catálogo de
componentes (huecos R-2 y R-3 en PLAN.md).


- Hoy `core:designsystem` tiene el tema (6 paletas, Syne + Manrope) y solo 3 componentes: botón, chip y campo de texto.
  Las tarjetas, los encabezados, las listas y los estados vacíos están repetidos en cada pantalla.
- Nuevo `core:designsystem` completo (o `core:ui`), con:
  - **Bloques:** tarjeta, encabezado de sección, fila de lista, estados vacío/cargando/error, avatar, píldora de estado
    de cita, barra superior y navegación inferior o lateral.
  - **Adaptable:** `WindowSizeClass`. En el teléfono, navegación inferior. En la tableta, barra lateral y dos paneles
    (agenda a la izquierda, detalle a la derecha).
  - **Catálogo visible:** una pantalla escondida en debug con todos los componentes en los 6 temas, y previews.
  - **Listo para KMP:** los componentes no dependen de Android, salvo lo inevitable, aislado. Así se pasan a `commonMain` sin reescribir.
- El inicio nuevo **primero en maqueta** para que lo apruebes (teléfono y tableta). Después el código.
- La tableta Android: se prueba con un emulador de tableta propio, también oculto y con `scripts/test-emulator.sh`.

## 13 · Cortes con imágenes y la cámara

Sin Storage (Spark), las fotos no pueden subirse a la nube. Por partes:

1. **Catálogo de cortes** (fade, taper, buzz, pompadour, crop, etc.):
   - Imágenes **dentro de la app**: ilustraciones propias o con licencia que permita uso comercial, nunca bajadas de internet sin permiso.
   - El dueño marca cuáles hace. El cliente elige "quiero este" al reservar, y la cita guarda solo el id del corte (texto, cero costo).
2. **Foto de referencia con la cámara**:
   - El cliente toma o elige una foto del corte que quiere. Se guarda **en su teléfono** y la enseña en la cita.
   - Subirla para que el barbero la vea antes necesita Storage (Blaze). Queda para después de ESC.
3. **Portafolio de la barbería** (fotos de sus trabajos): también necesita Storage. Después de pasar a Blaze.

## 15 · KMP (iOS y tableta), al último

- Lo que ya ayuda: `domain` es Kotlin puro (JVM). Pasarlo a `commonMain` es casi mover carpetas.
- Lo que cuesta:
  - `data` usa el SDK de Firebase para Android. En iOS hará falta `firebase-kotlin-sdk` (GitLive) o `expect/actual`.
  - Las pantallas pasarían a Compose Multiplatform.
- Orden: domain → mvi → designsystem → presentation → data → app iOS. La farmacia ya tiene esa forma (`shared` + `caja-ui`).

## REF-1 · Recomendaciones (segunda versión, decidido el 9 dic) ✅
Hecho el 9 dic (ver PLAN). Pendiente: REF-1-b (`unirse.html` debe pasar `r`) y REF-1-c (confirmar el sello extra). Todo en Spark (sin Cloud Functions).

**Dueño recomienda a otro dueño**
- Cada dueño tiene un código de recomendación en Ajustes y lo comparte por WhatsApp.
- El dueño nuevo lo escribe al registrar su barbería; queda guardado en su licencia («recomendado por»).
- Premio (REF-1-c, 13 dic): el recomendado gana **un mes gratis** al **pagar su primer plan** (registrarse no cuenta); quien recomienda gana **un mes gratis por cada 3** recomendados que pagan.
- Tope: **4 meses gratis al año** por dueño (antes 6).
- Lo aplica el CEO en su panel al activar la licencia pagada: ve «Recomendado por: Barbería X» y un botón «Dar mes gratis» (respeta el tope); debajo de quien recomienda, «Recomendó N de 3».

**Cliente recomienda a otro cliente**
- Cada cliente tiene un enlace o código para invitar a un amigo a **su misma barbería**.
- Premio (REF-1-c, hecho 13 dic): el amigo gana **un sello** y quien invitó suma un amigo; **cada 3 amigos, un corte gratis** (se canjea como cualquier premio). Solo cuando el amigo **va a su primera cita** y el dueño lo confirma en Clientes («Ya vino: dar premio»).
- **Cada dueño lo puede apagar** en Ajustes → Premios; apagado, no se ve el botón de invitar en su barbería.

**Reglas contra trampas**
- Una sola recomendación por persona nueva; nadie se recomienda a sí mismo.
- Sin rifas ni juegos de azar.
- Reglas de Firestore y tests (TDD) para el campo «recomendado por» y el tope.

## Respuestas rápidas

- **¿MVI, Clean y SOLID?** Sí, y lo revisan los tests:
  - MVI: `core:mvi` con estado, intents y efectos. Cada ViewModel tiene un solo `handleIntent`.
  - Clean: `domain` es Kotlin puro, `presentation` no conoce `data`, y `app` conecta todo con Koin (`KoinGraphTest`).
  - SOLID: un caso de uso por acción, y los repositorios y fuentes son interfaces (el token de Google es `GoogleTokenSource`).
  - Lo mejorable, que no rompe las reglas: varias pantallas nuevas tienen estado, ViewModel y UI en un solo archivo
    (`CompleteProfile.kt`, `ShopThemePicker.kt`). Se separan cuando se haga el módulo de componentes.
- **¿El QR cambia?** No. Cada barbería tiene **un código fijo** (`tenants/{id}.shareCode`) y el QR es un link con ese código.
  El QR impreso en el local sirve para siempre. Hoy no hay botón para cambiarlo. Si algún día hace falta (por abuso),
  sería un botón "generar código nuevo", y el QR viejo dejaría de servir.
