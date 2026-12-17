# Estrategia: de aquí a publicar y crecer

Fecha: 7 de diciembre de 2026. Este documento sirve para **retomar el trabajo en cualquier momento**, aunque se haya
cortado la sesión a la mitad. Junta lo que falta de [PENDIENTES.md](PENDIENTES.md), [PLAN.md](PLAN.md),
[DEUDA_TECNICA.md](DEUDA_TECNICA.md) y [HOJA_DE_RUTA.md](HOJA_DE_RUTA.md) y lo ordena en **olas**.

## Cómo retomar (léelo primero)

1. `git log --oneline -5` y `gh run list --limit 3`: ver el último commit y si el CI quedó en verde.
2. `git status --short`: si hay cambios sin commit, son de un punto a medias. Revisa la **Bitácora** (abajo) para saber cuál.
3. Busca en este archivo el primer `[ ]` de la ola en curso. Ese es el siguiente punto.
4. Para cada punto, lo de siempre (CLAUDE.md):
   - test que falla → código → `./gradlew test lintKotlin`
   - reglas: `(cd firebase && npm test)`
   - probarlo en los emuladores (`scripts/test-emulator.sh ver todos`; app QA `com.barberiashop.app.qa`)
   - `python3 scripts/app_map.py`
   - marcar `[x]` aquí y en PLAN.md
   - un commit por punto, push y CI en verde
5. Al terminar o al cortar: escribe una línea en la **Bitácora** con la fecha, el punto y el commit.

**Ola en curso: 8** (14 dic).

Frase para retomar con la IA:
> "Lee docs/ESTRATEGIA.md, revisa la bitácora y el CI, y sigue con el siguiente punto pendiente de la ola en curso."

**Reglas para que nada se pierda:**
- Un punto = un commit. Nunca dejar dos puntos mezclados sin commit.
- Si un punto es grande (L), partirlo en pasos con commit cada uno (por ejemplo, dominio, luego datos, luego UI).
- Lo que se descubra en el camino va a PLAN.md como hueco `[ ]` con prioridad, no se arregla "de pasada".

## Dónde estamos

- **Hecho:** MVP completo; licencias y prueba de 15 días; panel del CEO; inicio nuevo del personal y del cliente; rediseño de reservar; Ajustes en lista; barra flotante; estilos con dibujo (161 cortes, hasta 60 por servicio); versión en el login.
- **CI:** tests JVM, ktlint, reglas de Firestore e instrumentados, todo en verde.
- **Último avance (7 dic):** aviso de "no recibe reservas" antes de elegir horario (LIC-2), dibujo del corte en la próxima cita y la agenda (R-17-c), mensaje correcto al cancelar del personal (U14) y nombre de la barbería en el WhatsApp (N1-d).
- **Lo que frena publicar:** el proyecto real de Firebase y la llave de firma. Los dos te tocan a ti.

### Orden acordado (7 dic, con Carlos)
1. ~~**VER-1**~~ ✅ · En el emulador: aviso LIC-2 con la barbería suspendida (y se va al reanudarla), dibujo del corte en "Tu próxima cita" y en la agenda, y "Avisar por WhatsApp" abre `wa.me`. El texto del mensaje (con el nombre) solo con tests: el emulador no tiene WhatsApp y Chrome pide aceptar sus términos (queda en N1-b, teléfono real).
2. ~~**PROD-1 · PROD-1-b · PROD-2**~~ ✅ · Extras personalizados, visibles en la cita y "+ Producto" al cobrar.
3. ~~**REM-1 + SUG-1**~~ ✅ · "¿Ya te toca?" + "Reservar lo mismo" y aviso a los 21 días. 21 días confirmado por Carlos; REM-1-b (que lo elija el dueño) baja a P3.
3b. ~~**AG-1**~~ ✅ · Agenda del dueño con el diseño A. Queda **AG-2** (huecos libres, P3).
3c. ~~**PROD-1-b**~~ ✅ · Extras visibles en la agenda y la próxima cita.
4. **L1 · L2** (Carlos) → luego **VEN-2 · N6-a**.
5. ~~**R-12** · **Q2**~~ ✅ · Código desde Play y pruebas de punta a punta con Maestro en el CI.
6. **REF-1** (aprobado el 9 dic; segunda versión, después de publicar).

---

## Ola 1 · Publicar en Google Play (P0/P1)

Meta: un AAB firmado en la **pista de prueba interna** de Play, contra el Firebase real.

| ✓ | ID | Quién | Qué | Depende de |
|---|---|---|---|---|
| [x] | L1 | Carlos | Crear el proyecto real (Spark), `firebase.properties`; luego `firebase deploy --only firestore --project <id>` | — |
| [x] | VEN-2 | Claude | (Índices desplegados el 7 dic; falta probar el panel contra prod.) Con L1: desplegar índices y comprobar que el panel del CEO suma ingresos | L1 |
| [x] | N6-a | Carlos | ~~`webClientId` y huellas SHA-1 (debug y subida) en Firebase~~ ✅; Google real probado en el teléfono ✅ | L1, L2 |
| [x] | L2 | Carlos | Llave de subida (`keytool`) y `keystore.properties` | — |
| [ ] | PLAY-1 | Carlos + Claude | ~~Responsable y correo; Claude ajusta las páginas~~ ✅ 9 dic (páginas del sitio de Ordo con apartado de la barbería); Carlos pone los enlaces y llena «Seguridad de los datos» en Play | — |
| [ ] | Q-R-a | Claude | ~~Publicar `unirse.html`~~ (sitio de Ordo, 9 dic); probar el QR con un teléfono real | PLAY-1 |
| [x] | R-12 | Claude | Install Referrer: el cliente que instala desde el QR entra ya unido a la barbería | — |
| [x] | Q2 | Claude | Pruebas de punta a punta guardadas (Maestro) para reservar, agendar y estilos; corren en CI | — |
| [ ] | V3 | Carlos | App Check (Play Integrity) en modo monitor una semana, luego exigirlo | L1 |
| [ ] | X3 | Carlos | Ícono de marca (hoy son tijeras provisionales) | — |

Orden sugerido: L1 y L2 primero, porque desbloquean casi todo. Mientras tanto, Claude avanza R-12 y Q2, que no dependen de nada.

## Ola 2 · Que los clientes vuelvan (lo que vende) (P2)

Meta: que el dueño vea más citas y menos huecos. Es lo que más ayuda a vender la app.

| ✓ | ID | Qué | Decisión pendiente tuya |
|---|---|---|---|
| [x] | PROD-1 | **Extras personalizados** (cera, gel, masaje…): pestaña "Extras" en el catálogo con nombre, precio, **minutos (0 = no ocupa tiempo)** y **"ocupa al barbero"** (si no, el barbero puede atender a otro mientras). El cliente los agrega al reservar y el total se actualiza. Los que ocupan al barbero alargan la cita; la cita guarda nombre y precio de cada extra | Hecho el diseño con Carlos (7 dic) |
| [x] | REM-1 | Recordatorio sin cita: aviso local N días después de la última visita; se cancela si reserva | ¿N por defecto? (propuesta: 21 días, el dueño lo cambia) |
| [x] | LIC-2 | Avisar al cliente **antes** de elegir horario si la barbería no recibe reservas | — |
| [x] | N4 | Reagendar en un paso (hoy es cancelar y volver a reservar) | — |
| [x] | R-17-c | Dibujo del estilo en "Tu próxima cita" y en la agenda del barbero | — |
| [x] | F7-9 | Reintentar claro al marcar atendida/no-show sin red | — |
| [x] | REF-1 | Recomendaciones (segunda versión, solo escrito): dueño→dueño un mes gratis al primer pago, tope 6 al año; cliente→cliente, apagable por el dueño. Detalle en HOJA_DE_RUTA | Aprobado 9 dic |
| [x] | RW-2 | Premios recalculados al cambiar la meta, con aviso | — |

## Ola 3 · Calidad y mantenimiento (P2)

| ✓ | ID | Qué |
|---|---|---|
| [x] | BOM-1 | Compose BOM 2026.12.00: descargar la plataforma 37.1 (pide tu permiso) y subir compileSdk |
| [x] | Q4 | Tests de pantallas con Compose (login, reserva, galería de estilos) |
| [x] | Q5 | Accesibilidad: contraste, tamaños táctiles y TalkBack (los íconos de cortes ya llevan nombre) |
| [x] | Q6 | Revisión automática de versiones n/n-1 (Renovate o script) |
| [x] | ~~AR2~~ · ~~AR3~~ · ~~AR4~~ | Sacar el inicio de `:app`; dividir `feature:booking`; ~~`core:session`~~ (hecho) |

## Ola 4 · Crecer sin sustos (cuando haya clientes que pagan)

| ✓ | ID | Qué |
|---|---|---|
| [ ] | ESC-0 | Pasar a Blaze con alerta de presupuesto (el código no cambia) |
| [x] | ESC-1 | Medir lecturas por pantalla: `scripts/lecturas.sh` (9 dic) |
| [x] | LIC-1 | Límite de barberos también en las reglas (`activeBarbers` en el catálogo) |
| [x] | VEN-3 | Panel del CEO sin releer todas las barberías |
| [x] | F7-5 | Lista de clientes con búsqueda y paginación (y «Buscar en todos», F7-5-b) |
| [x] | CUT-2 | Foto de referencia con la cámara, guardada solo en el teléfono (subirla pide Storage, que necesita Blaze) |

## Ola 5 · Tableta (R-2, R-3)

Dos paneles con `WindowSizeClass` (agenda a la izquierda, detalle a la derecha) y pantalla de componentes en debug.
Primero una maqueta para que la apruebes y después el código.

## Ola 6 · KMP e iOS (al último)

Orden: domain → mvi → designsystem → presentation → data → app iOS.
- El catálogo de cortes ya está listo para eso: `design/haircuts/haircut_catalog.json` es la fuente, y el paquete trae los assets de iOS.
- Firebase en iOS: `firebase-kotlin-sdk` (GitLive) o `expect/actual`.

## Ola 7 · Día a día y deuda técnica (acordada el 9 dic, ✅ terminada)

Todo lo técnico que Claude puede hacer sin esperar a Carlos ni a Blaze. Un punto = un commit, en este orden:

| # | Punto | Qué resuelve | Tamaño | Por qué en este lugar |
|---|---|---|---|---|
| [x] 1 | **ESC-1** | Medir lecturas y escrituras reales por pantalla y por acción (emulador) y rehacer la tabla de cupo de HOJA_DE_RUTA | M | Dice cuántas barberías caben en Spark antes de vender, y mide cada punto que sigue |
| [x] 1b | **ESC-2** | Compartir el listener del catálogo y de la barbería entre pantallas (hoy cada pantalla lo vuelve a leer: 10–15 de cada 25 lecturas) | S | Lo encontró ESC-1: sube de ~28 a ~38 barberías en Spark |
| [x] 2 | **MOV-1-b** | El cliente con app ve «La barbería movió tu cita» (antes → después) al abrir la app | S | Cierra MOV-1 mientras está fresco |
| [x] 3 | **MOV-2** | Barbero enfermo: pasar todas sus citas de un día a otro barbero en un paso; las que no caben se avisan por WhatsApp o se cancelan | M | Reusa el «mover» de MOV-1 |
| [x] 4 | **TARDE-1** | Cita que se atrasa o cliente que llega tarde: «Recorrer X min» corre esta cita y las siguientes del barbero que se encimen | M | También reusa MOV-1 |
| [x] 5 | **PROP-1** | Propina al cobrar; sale por barbero en Ventas y en el cierre | M | Toca reglas de citas: medir antes el límite de 1000 expresiones (MOV-1-c) |
| [x] 6 | **SUG-1-b** | Sugerir el estilo más pedido de la barbería a quien nunca ha ido (contador en un documento, sin leer citas) | S | — |
| [x] 7 | **R-17-b** | El estilo se guarda por id además del nombre: si el paquete renombra un corte, no pierde su ícono | S | — |
| [x] 8 | **BR-2-b** | El barbero que acepta su invitación no ve la pregunta Barbero / Cliente | S | — |
| [x] 9 | **VEN-3** | Panel del CEO paginado (no leer todas las barberías en cada «Actualizar») | S | Solo importa con cientos de barberías: al final |

Fuera de esta ola: lo que espera a Carlos (PLAY-1, PLN-5, Q-R-a, L1-e, LOC-2, BR-5, REF-1, R2, REM-1-b) y lo que
necesita Blaze (NT-2 push, PLN-3 Mercado Pago, PL-2 comprobantes, V3 App Check).

## Ola 8 · Cerrar lo que queda antes de publicar (acordada el 14 dic, en curso)

La ola 7 y el backlog técnico del PLAN están cerrados. Esta ola junta **todo** lo que falta, en dos carriles que avanzan
a la vez: lo que hace Claude (8-A) y lo que solo puede hacer Carlos (8-B). Al terminar los dos se publica (8-C).

### 8-A · Claude (un punto = un commit, en este orden)

| # | Punto | Qué resuelve | Tamaño | Por qué en este lugar |
|---|---|---|---|---|
| [x] 1 | **TERMS-1** | Prueba legal de que el dueño aceptó términos y aviso de privacidad | M | Va con PLAY-1 |
| [x] 2 | **DEL-1** | `deletedAccounts/{uid}`: si se borró el perfil pero falló borrar la cuenta de Auth, hoy la app pide «Completar perfil» y deja rehacer perfil y barbería con el mismo uid. Con la marca, las reglas no dejan recrearlos y la app termina el borrado al volver a entrar | M | De la farmacia (HOJA_DE_RUTA); cierra el último hueco de A7, que exige Play |
| [x] 3 | **DOC-1** | Poner al día PENDIENTES.md (dice 12 dic, 311 reglas, 10 instrumentados) | S | Para que Carlos vea el estado real |
| [x] 4 | **SMALL-1-b** | El botón «+ Agendar cliente» se encoge al bajar la lista (ya no tapa renglones en pantalla chica) | S | Hoy «aceptado»; es barato y lo ven los dueños con teléfono chico |
| [x] 5 | **A7-d-b** | Al llegar al límite diario de borrados, decir cuánto falta (contar lo borrado) | S | Solo barberías muy grandes; al final |
| [x] 6 | **CUT-2** | Foto de referencia del corte con la cámara o la galería, guardada solo en el teléfono (sin Storage) | M | 17 dic ✅ |

### 8-B · Carlos (en este orden; los pasos están en PENDIENTES §1 y RELEASE.md)

1. **PLAY-0**: cuenta de Play Console y 12 personas para la prueba cerrada (14 días: empezarla cuanto antes, es lo más lento).
2. **DEP-2**: nombre y WhatsApp en el panel del proveedor.
3. **PLAY-1 · PLN-5 · AN-2 · NS-4-b · LOC-2 · EDAD-1**: fichas y formularios de Play (privacidad, borrado, seguridad de datos, edades).
   Antes, en las páginas legales: **TERMS-1-d** (los términos no mencionan la barbería) y **DEL-1-b** (decir que queda la marca de cuenta borrada).
4. **BR-5 · X3**: ícono 512 y gráfico en negro y oro; confirmar si el ícono de marca se da por cerrado.
5. Al subir el primer bundle: **L1-e / L1-h** (SHA de la llave de Play en Firebase) y **V3** (App Check).
6. Pruebas en teléfono real: cancelar contra prod, N1-b, NAV-5-b, A16-f, OEM-1-b (Xiaomi u Honor de un tester), NEWS-2, casilla de TERMS-1.

### 8-C · Publicar (juntos)

1. **TERMS-1-b**: publicar las reglas en prod justo antes de subir la versión (con el sí de Carlos; cuenta de Ordo).
2. Subir el bundle a la prueba cerrada → 14 días → producción.

### Después de publicar

- **Ola 4** cuando haya clientes que pagan: ESC-0 (Blaze), R2, VT-3; con Blaze: NT-2 (push), PLN-3 (cobro con tarjeta), PL-2 (comprobantes).
- **Pospuestos:** R-2 tableta (ola 5), KMP e iOS (ola 6), Q3 detekt (espera versión estable para Kotlin 2.4).
- **Por decidir (Carlos):** CITA-1-c (pantalla propia «Cambiar tu cita»), GAME-1-b (por defecto no), REM-1-b.

## Cuando haya tiempo (P3)

Los P3 de [PENDIENTES.md](PENDIENTES.md) §4 se hacen como "relleno" entre olas, uno por commit:
F7-4, F7-7, UX-5, UX-6, T1-b, N6-b, W3, VEN-1, R-17-b. (Hechos: N1-d, U14.)

## Decisiones que esperan tu respuesta

| Tema | Propuesta | Estado |
|---|---|---|
| REM-1 | 21 días por defecto, configurable por el dueño | Por decidir |
| REF-1 | Mes gratis dueño↔dueño (tope 6/año, solo con pago real); cliente↔cliente apagable por el dueño; sin juegos de azar | ✅ 9 dic, segunda versión |
| BOM-1 | Descargar la plataforma Android 37.1 | "Ahora no" (7 dic) |
| Blaze | Al primer cliente que paga, con alerta de presupuesto | Por decidir |
| Precios | Básico $1,990/año o $4,990 de por vida; Pro $3,490 o $8,490; Fundador 50 % | Propuesta en HOJA_DE_RUTA |

## Bitácora

| Fecha | Punto | Commit | Nota |
|---|---|---|---|
| 17 dic | CUT-2 | — | Foto del corte en la tarjeta de la cita (cámara o galería, solo en el teléfono, se borra sola al terminar la cita). Ola 8-A completa. |
| 17 dic | MON-1 | — | Coma de miles en todos los montos de la app. |
| 16 dic | BR-5 · BR-5-b · TERMS-1-d · DEL-1-b · PLN-5 · PLAY-2 | d02cc9a… | Ícono, gráfico y 8 capturas de Play en negro y oro; sección 16 de los términos y marca de cuenta eliminada en el sitio de Ordo (sin publicar); página de planes; guía PUBLICAR_PASO_A_PASO. |
| 16 dic | — | — | Ola 8-A terminada salvo CUT-2 (pospuesto por Carlos). Sigue el carril de Carlos (8-B) y publicar (8-C). |
| 16 dic | E2E-1 | (ver git) | Los fallos sueltos de Maestro (02 y 03) eran la medianoche de CDMX a media corrida; e2e.sh espera a que cambie el día antes de sembrar. |
| 15 dic | A7-d-b | (ver git) | Al llegar al límite diario de borrados se dice cuántos registros se borraron en ese intento. |
| 15 dic | SMALL-1-b | (ver git) | «+ Agendar cliente» se encoge al bajar la agenda y vuelve con texto al subir; nombre en el botón (Q5 lo exigió). |
| 15 dic | DOC-1 | (ver git) | PENDIENTES.md al día: TERMS-1, DEL-1 y CANCEL-1; huecos legales de Carlos (TERMS-1-d, DEL-1-b, TERMS-1-b); CI con 338 reglas, 11 instrumentados y 15 flujos. |
| 15 dic | TERMS-1-c | (ver git) | Revisión de TERMS-1 y DEL-1: la casilla vista en el emulador; su error pasa a ámbar y se trae a la vista. Huecos para Carlos en las páginas legales: TERMS-1-d y DEL-1-b. |
| 14 dic | DEL-1 | (ver git) | Marca `deletedAccounts/{uid}` al borrar el perfil: no se recrean perfil ni barbería y la app termina el borrado al volver a entrar. 338 reglas, JVM y 11 instrumentados en verde. Reglas de prod sin publicar (van con TERMS-1-b). |
| 14 dic | TERMS-1 | (ver git) | El dueño marca «Acepto los Términos y el Aviso de privacidad» (con enlaces) al registrarse con correo o con Google; `tenants/{uid}.acceptedTerms = {version, at}` con la hora del servidor, exigido por las reglas al crear y sin cambio después. 333 reglas, tests JVM y 11 instrumentados en verde. **Reglas de prod sin publicar** (TERMS-1-b: van junto con la primera versión en Play). |
| 14 dic | SMALL-1-c | (ver git) | Los 15 flujos de Maestro pasan en 360 × 640 dp con letra al 130 % (`CHICO=1 scripts/e2e.sh`), en 1080 × 2150 (como el CI) y en tamaño normal. |
| 14 dic | CANCEL-1 | (ver git) | El cliente con ficha no podía cancelar (regla de citas pasaba del tope de 1000 expresiones): el cambio de estado va primero. CI en rojo por esto; 330 reglas, 11 instrumentados y 15 flujos de Maestro en verde en local. Reglas publicadas en prod el 14 dic. |
| 12 dic | NAV-5-b | f6ab00c | «Tus sellos» y amigos en Premios (consultas acotadas, una vez); Premios oculta sin premios; barra de sellos visible. Reglas e índice publicados en prod el 12 dic. |
| 12 dic | CITA-1 | 4ba458d | Contador exacto, ícono del corte, confirmar 3 h antes, sin «Cambiar» ya confirmada, aviso de sin confirmar, «+10/+20 min tarde», nota al barbero y límite de citas del dueño. Reglas publicadas en prod el 12 dic. |
| 12 dic | MOD-1 | 1a2a257 | Modales del canvas revisados: casi todos ya existían. Nuevos: «¿En cuánto llegas? 5–20 min» sin GPS y «Agregar a mi calendario». Regla de ETA-1 publicada en prod el 12 dic. |
| 12 dic | CITA-1-b · E2E-1 | aa7affe | Sugerir «+10/+20» según «Voy en camino», nota en la barra de abajo, atajos de hora; 12 flujos de Maestro en verde. |
| 12 dic | REF-1-b | 0c1347e | `unirse.html` pasa quién invitó; publicado en Pages y comprobado en vivo. |
| 12 dic | FOL-1 · AG-6 · AG-7 | 46775b6 | Aviso «¿Ya llegó? / ¿Lo atendiste?» al abrir; agenda con lo libre arriba y cuántos cortes caben, verde/rojo suave, propina discreta; piezas al agregar producto. |
| 12 dic | FOL-2 · RATE-1 | b873012 | WhatsApp de gracias / reagendar al cliente sin app, cierre del día en Hoy y estrellas del cliente (★ en la agenda). Regla de RATE-1 publicada en prod. |
| 12 dic | NAV-5 | 8da6214 | Barra del cliente Inicio · Reservar · Mis citas · Premios · Perfil; pantalla de Premios sin lecturas nuevas. |
| 12 dic | EMU-1 | 36b46cb | Emuladores con la GPU de la Mac, 4 núcleos y arranque rápido. |
| 12 dic | NAV-3-b, NAV-4 | 52d5fca | Agenda siempre en hoy salvo «Revisar»; barra del barbero Hoy · Mi agenda · Perfil. |
| 12 dic | NAV-3 | a5f08f7 | Barra del dueño con 5 pestañas del lienzo; Agenda y Clientes como pestañas; «Más» con Ventas e Inventario. |
| 12 dic | DS-3-b | 3ce3601 | BarraTurno: 24:00, sin horas repetidas, no pierde el dedo, comida y modo por día; historial de Hoy con FilaCita; hojas con BarberSheet. |
| 12 dic | DS-2-b, DS-3 | b32ee81 | Huecos de DS-2 (segmento, comida rayada, 24:30) y piezas en Agenda, barberos y clientes. |
| 12 dic | DS-2 | 6691cd1 | Segmento, Aviso y BarraTurno en Compose y en Registro, «Hoy» y el horario. MODE-2 no se reproduce en el emulador (anotado). |
| 12 dic | R3-TZ | aa2ce00 | Test de reglas con fecha fija que coincidía con la cita de prueba; ahora relativa. |
| 12 dic | DS-1-b | 304fdd4 | Huecos de DS-1: contraste del rojo de Rojo navaja en tarjetas, pastillas con transparencia → acento suave, colores viejos borrados. |
| 12 dic | DS-1 | a6c88a1 | Sistema de diseño del lienzo en 3 módulos (theme, components, icons); 6 temas nuevos con las claves de siempre; piezas Estado, Avatar, FilaCita, Métrica y Progreso. |
| 2026-12-12 | CLI-1 | (ver git) | «Por atender hoy» en Clientes (lo que cuenta el badge) |
| 2026-12-12 | HOY-1-b · SWP-2 · PROX-1 | (ver git) | Horario en hoja sobre «Hoy»; sin rojo detrás de filas; próximas citas y cambio de día |
| 2026-12-12 | HORA-2 · HOY-1 | (ver git) | Ruedas de hora en la misma hoja; desde «Hoy» directo al horario del barbero |
| 2026-12-12 | SWP-1 · HORA-1 | (ver git) | Deslizar para apagar en el catálogo con deshacer; hora en dos toques |
| 2026-12-11 | INV-1 | (ver git) | Inventario: piezas por producto, se descuentan al vender o atender, aviso de pocas piezas; reglas nuevas por publicar |
| 2026-12-11 | PEND-1 · STY-1 · MARK-1 · LOC-3 | (ver git) | Citas pasadas sin marcar en Hoy; sin cortes en mascarilla/tinte; marcar todos; la dirección escrita gana al punto |
| 2026-12-11 | MODE-1 | (ver git) | Cambiar de modo (dueño / cliente) sin cerrar sesión; flecha en «Encuentra tu barbería» |
| 2026-12-11 | REM-2 | (ver git) | Correo recordado y contraseña guardada en Google (entra con huella) al volver a iniciar sesión |
| 2026-12-11 | LOC-2, SVC-2, CB-2, BACK-1, DEL-1, SOP-2, RW-3 | (ver git) | Ubicación rápida y en «Hoy», servicios uno por uno con precio sugerido, combo con cortes ya elegidos, gesto de regresar, eliminar cuenta aparte, soporte por WhatsApp, premios rediseñados |
| 2026-12-11 | SES-1 | (ver git) | Sesión muerta → a iniciar sesión con «Tu sesión expiró» en vez de «sin permisos» |
| 2026-12-11 | NAV-2 | (ver git) | Mis servicios como pestaña: la barra de abajo se queda |
| 2026-12-11 | NET-2 | (ver git) | Error en modal en todas las pantallas y loader del poste en el resto de los guardados |
| 2026-12-11 | LOAD-1, KB-1 | (ver git) | Loader del poste al guardar, error en modal en el catálogo y teclado que se oculta al tocar fuera |
| 2026-12-11 | NET-1 | (ver git) | Sin red el error sale al instante y en modal; loader en «Olvidé mi contraseña» |
| 2026-12-10 | BIO-1b | (ver git) | La app ofrece activar la huella al entrar, una vez por perfil |
| 2026-12-10 | TAP-1 | (ver git) | Un toque = una acción: MVI ignora intents repetidos en curso y los botones el doble toque |
| 2026-12-10 | BIO-1 | (ver git) | Bloquear la app con huella, cara o PIN; interruptor en Ajustes de cada perfil |
| 2026-12-10 | PROX-1, NOC-1, SOP-1 | (ver git) | Citas por atender en el inicio, día siguiente de noche y aviso claro de soporte |
| 2026-12-09 | HC-1 | (ver git) | Inicio del cliente compacto: la cita primero, confirmar como acción principal |
| 2026-12-09 | MC-1 | (ver git) | «Mis citas» del cliente con tarjetas, estado y cuándo confirmar |
| 2026-12-09 | COM-1 | (ver git) | Hora de comida por barbero (turno partido) |
| 2026-12-09 | OWN-1, CB-1 (prod) | — | Reglas de Firestore publicadas en barberiashop-5c9da |
| 2026-12-09 | SVC-1, CB-1, SWP-1 | (ver git) | Un solo «Corte» en sugerencias, corte y luego barba al reservar, diálogos que se bajan con el dedo |
| 2026-12-09 | NAV-1, DUR-1, ST-2 | (ver git) | Mis servicios en la barra, Mis clientes con badge, duración en horas y cortes por categoría en el formulario |
| 2026-12-09 | CONF-3 | (ver git) | Diálogo de cita y confeti al mismo tiempo |
| 2026-12-09 | SRV-1, AV-1 | (ver git) | Servicio elegido oculta los demás; los avisos se traen a la vista solos en todas las pantallas |
| 2026-12-09 | MAP-1, CFG-1 | (ver git) | «Ver en el mapa» en el inicio del dueño; barbero nuevo con horario y chips de duración en servicios |
| 2026-12-09 | B5-b | (ver git) | La cita de hoy que ya terminó no cuenta para el máximo de 2; el aviso va junto al botón y no borra la hora |
| 2026-12-09 | OWN-1 · OWN-2 | (ver git) | El dueño también atiende (no cuenta en el plan; reglas `counted()`); rol arriba a la derecha, dirección en el inicio, «Mis servicios» y «Mis barberos» con conteos. Reglas 305/305; falta Maestro (OWN-3) y publicar reglas |
| 2026-12-09 | MOV-1-c · LIC-4 | (ver git) | `npm run cost`: base de costo de reglas de las 5 escrituras más pesadas (falla si crecen >15%); barbería sin licencia se activa desde el panel (probado) |
| 2026-12-09 | REF-1 | (ver git) | Recomendaciones: dueño→dueño (código al registrarse, mes gratis lo da el CEO, tope 6/año) y cliente→cliente (enlace de invitación, sello extra a los dos). Reglas 302/302; falta publicarlas y que `unirse.html` pase `r` (REF-1-b) |
| 2026-12-09 | REM-1-b · PROP-1-b | (ver git) | El dueño elige a las cuántas semanas llega «¿Ya te toca?»; «Cierre de hoy» en Ventas con propinas por barbero |
| 2026-12-09 | F7-10 · Q2-d | (ver git) | Maestro 12/12: canjear premio (`12_dueno_premio`); la semilla de 00:00 a 00:15 ya no falla. Tabla de tareas al día (8 que ya estaban hechas) |
| 2026-12-07 | R-13..R-16 | 6f4fc9a | Versión en el login, barra flotante, Ajustes en lista, estilos por servicio |
| 2026-12-07 | R-17 | 733429a | Estilos con dibujo: 161 cortes, galería por categoría |
| 2026-12-07 | R-17 (60) + estrategia | a0edb28 | Hasta 60 estilos; el cliente ve 2 filas y "Ver los N estilos" por categoría |
| 2026-12-07 | LIC-2 · R-17-c · U14 · N1-d | 30ac189 · e16cf4e · 107eb4f · ae02056 | Probados con tests y build; falta verlos en el emulador (estaban apagados) |
| 2026-12-07 | PROD-1 | fa04e1d | Extras del dueño probados en el emulador (Corte + Cera + Masaje = 45 min, $410). Los datos del emulador se habían perdido: se rehicieron (Gina Studio, código AAMZ4Q) y se exportaron a `.firebase/datos-prueba`. VER-1 sigue a medias |
| 2026-12-07 | AG-1 · PROD-1-b | 8163ffa | Agenda del dueño diseño A (Carlos eligió entre 3); probado en el emulador: Ahora → Atendida → Hecho, cobrado y por cobrar al día |
| 2026-12-07 | SUG-1 · REM-1 | e700338 | Corte sugerido y recordatorio a 21 días, sin lecturas extra; probado en el emulador adelantando el reloj al 9 dic |
| 2026-12-07 | VER-1 | (docs) | Verificado en el emulador: LIC-2, dibujo en próxima cita y agenda, botón de WhatsApp. Datos de prueba exportados |
| 2026-12-07 | PROD-2 · SUG-1-d | e27c083 | "+ Producto" en la agenda probado en el emulador con las reglas reales ($150 → $330 con Cera; el cliente lo ve). Último corte cancelado ya no se sugiere |
| 2026-12-07 | R-18 | bb9571c | 32 íconos de barba en el catálogo de estilos (193 en 16 categorías); un servicio "Barba" abre la galería en las barbas. Probado en el emulador del dueño |
| 2026-12-07 | LIC-1 | 155882b | Las reglas cuentan los barberos activos y respetan `maxBarbers` del plan (199 tests de reglas); guardar el catálogo sigue funcionando en el emulador |
| 2026-12-07 | L1 · VEN-2 | (ver git) | Proyecto real barberiashop-5c9da: Google y correo activados, Firestore en México, reglas (con LIC-1) e índices desplegados; applicationId com.barberiashop.app |
| 2026-12-07 | L2 · L1-d | (ver git) | Llave de subida real (`scripts/crear-llave.sh`, contraseña en ventana de la Mac); release y bundle firmados; huellas SHA-1/SHA-256 en Firebase |
| 2026-12-07 | BR-1 · L1-f | (ver git) | Marca The Room: nombre e ícono adaptativo en vector; release firmado abre contra el proyecto real |
| 2026-12-07 | L1-g | (ver git) | Correos de Auth en español, nombre público The Room, release en el teléfono físico, mapa de R8 en Crashlytics; App Check espera aceptar condiciones |
| 2026-12-07 | V3-a | (ver git) | App Check con Play Integrity registrado, en modo monitor |
| 2026-12-07 | BR-2 | (ver git) | El dueño recién registrado entra directo a su barbería (sin elegir modo otra vez); probado en el emulador |
| 2026-12-07 | BR-3 | (ver git) | Pantalla de eliminar cuenta rediseñada (tarjetas, aviso del dueño, casilla en caja, botón rojo) |
| 2026-12-07 | WI-1…6 · OB-1 · QR-1 · AG-2 | (ver git) | «Agendar cliente» arreglado (autoselección, qué falta, catálogo vacío, tel. 10 dígitos), dueño guiado a armar su catálogo, QR arriba a la derecha y agenda con semana tocable |
| 2026-12-07 | AG-3 | (ver git) | Tarjeta de cita de la agenda compacta (hora, quién, precio y estado de un vistazo) |
| 2026-12-07 | VT-1 | (ver git) | Ventas y horas pico del dueño: un doc por mes sumado en la misma transacción de Atendida; KPIs, barras por día, mapa de calor y top; reglas + 7 tests |
| 2026-12-08 | AG-4 · HOME-1…3 | (ver git) | Agenda con lo hecho en lista compacta; inicio con tarjetas parejas 2 × 2, siguiente cita en franja e historial de cortes de hoy |
| 2026-12-08 | UI-2 · PRD-1 · BR-4 · ST-1 | (ver git) | Diálogos de la marca, productos separados de extras, logo y splash negro y oro, cortes más pedidos a un toque |
| 2026-12-08 | AN-1 · CR-1 | (ver git) | Analytics (pantallas y 4 eventos, sin datos personales ni ID de publicidad) y Crashlytics con uid y rol |
| 2026-12-08 | UI-3 · AN-3 | (ver git) | Diálogos con ícono, contexto y desglose de cobro; arreglo del arranque con Firebase desde recursos (release y QA) |
| 2026-12-08 | ST-2 · HR-1 · HOME-4 · PL-1 · NT-1 | (ver git) | Cortes sin barbas, horario de atención visible (abierto/cerrado), encabezado nuevo, planes y pago por transferencia, avisos de citas nuevas al personal |
| 2026-12-08 | EM-1..4 · LOC-1 · PL-1b | (ver git) | Correo: regex, sin temporales, sugerencia y reservar solo verificado (cuentas falsas); ubicación y «Cómo llegar»; hoja de planes sin temblar |
| 2026-12-08 | R-12 · F7-5 · N4 · F7-9 · F7-4 · PROD-1-c | (ver git) | Código desde Play, buscar clientes, cambiar hora, reintentar sin red, hora viva, tope de espera; reglas EM-4/LOC-1 en prod |
| 2026-12-08 | RW-2 · N6-b · W3 · UX-5 · VT-4 | (ver git) | Aviso al cambiar la meta de premios, nota de Google al verificar, confirmar segunda invitación, reloj/calendario en español, extras aparte en Ventas |
| 2026-12-08 | CON-1 | (ver git) | Consola: proyecto como Producción y remitente «The Room» en los correos de Auth |
| 2026-12-08 | T1-b · UX-6 · VT-2 · F7-11 · Q6 | (ver git) | Colores según el modo, cierre de UX-6/VT-2, costo de marcar documentado, script de versiones y parches AGP/lifecycle/kotlinter |
| 2026-12-08 | Q4 | (ver git) | Pruebas de pantallas con Robolectric: login y reserva |
| 2026-12-08 | Q5 | (ver git) | Contraste de las 6 paletas corregido y chequeo de accesibilidad (TalkBack, 48 dp) en login, reserva y agenda |
| 2026-12-08 | AR2 | (ver git) | El home en su propio módulo `feature:home:presentation` |
| 2026-12-08 | AR3 | (ver git) | Presentación de reservas dividida en booking (cliente), agenda (personal) y shop (dueño) |
| 2026-12-08 | HOME-5, NAV-1 | (ver git) | Nombre largo de la barbería sin «…»; nombres siempre visibles en la barra inferior |
| 2026-12-08 | NS-1 | (ver git) | Nivel de confianza del cliente en agenda y Clientes |
| 2026-12-08 | NS-2 | (ver git) | El cliente confirma su asistencia; la agenda dice quién confirmó (reglas en prod) |
| 2026-12-08 | NS-3 | (ver git) | Clientes con faltas piden la cita y el personal la aprueba o rechaza (reglas en prod) |
| 2026-12-08 | NS-4 | (ver git) | «Voy en camino» con minutos y distancia, sin coordenadas (reglas en prod) |
| 2026-12-08 | F7-2-b, N1-c | (ver git) | Deshacer el no-show devuelve las citas canceladas; unir visitas sin app por teléfono (reglas en prod) |
| 2026-12-08 | N2-d | (ver git) | Avisar por WhatsApp a los clientes sin app de las citas canceladas por un día libre |
| 2026-12-08 | CAT-1 | (ver git) | Rediseño de las tarjetas de barberos en el catálogo (texto aplastado en teléfonos) |
| 2026-12-08 | AR4 | (ver git) | `core:session`: cinco features de presentación dejan de depender de `auth:domain` |
| 2026-12-08 | HOR-1, HOME-1, NAV-1 | (ver git) | Horario sin scroll infinito, tarjetas del inicio que se ven tocables y transición al volver |
| 2026-12-08 | PRD-2 | (ver git) | Venta de mostrador en Ventas; arreglo: borrar la cuenta con ventas (reglas en prod) |
| 2026-12-08 | F7-5-b | (ver git) | Buscar un cliente entre todos (no solo los cargados) con `nameKey` (reglas en prod) |
| 2026-12-08 | TXT-1 | (ver git) | Textos de la tarjeta del barbero que se explican solos |
| 2026-12-09 | PLN-1 · PLN-2 | (ver git) | Plan Equipo (10) y mensual, precios propuestos en el panel del CEO con Fundador; sin precios ni CLABE en la app (Google Play), «Hablar con soporte»; `web/planes.html` |
| 2026-12-09 | Q2 | (ver git) | Pruebas de punta a punta con Maestro (estilos, reservar, agendar) con semilla propia; job `e2e` en el CI |
| 2026-12-09 | CONF-2 | (ver git) | Confirmación de la cita después del confeti (lo pidió Carlos) |
| 2026-12-09 | VEN-3 | (ver git) | Panel del CEO: «Actualizar» solo trae las barberías nuevas. **Ola 7 completa** |
| 2026-12-09 | BR-2-b | (ver git) | El barbero que acepta su invitación entra directo; Maestro 11/11 |
| 2026-12-09 | R-17-b | (ver git) | Nombres anteriores de un corte (`aliases`); el generador frena un renombre sin alias |
| 2026-12-09 | SUG-1-b | (ver git) | «Lo más pedido aquí» para el cliente nuevo; reglas nuevas, publicadas en prod el 9 dic |
| 2026-12-09 | PROP-1 | (ver git) | Propina en citas atendidas, por barbero en Ventas; reglas nuevas, publicadas en prod el 9 dic |
| 2026-12-09 | TARDE-1 | (ver git) | «Se atrasa»: recorrer la cita y las siguientes que se enciman |
| 2026-12-09 | MOV-2 | (ver git) | Barbero enfermo: pasar sus citas del día a otro; «Movida» en lugar de «Cancelada» |
| 2026-12-09 | MOV-1-b | (ver git) | El cliente ve que la barbería cambió su cita |
| 2026-12-09 | ESC-2 | (ver git) | Catálogo y barbería compartidos entre pantallas: −34 % lecturas, ~36 barberías en Spark |
| 2026-12-09 | ESC-1 | (ver git) | Lecturas medidas por recorrido (`scripts/lecturas.sh`): ~28 barberías en Spark; hallazgo ESC-2 |
| 2026-12-09 | MOV-1 | (ver git) | Mover una cita desde la agenda (hora, barbero, día o servicio) (reglas en prod) |
| 2026-12-09 | R-2 | (ver git) | Agenda en dos paneles en tableta |
| 2026-12-09 | R-3 | (ver git) | Pantalla de componentes en debug; arregla BarberButton cargando |
| 2026-12-09 | SUG-1-c | (ver git) | «¿Ya te toca?» también en un teléfono nuevo |
| 2026-12-09 | F7-5-c | (ver git) | «Buscar en todos» también encuentra las fichas viejas |
| 2026-12-09 | AG-5 | (ver git) | Huecos libres en la agenda con «+ Agendar» a esa hora |
| 2026-12-09 | PRD-2-d | (ver git) | «Mostrador hoy»: el dueño deshace cualquier venta de mostrador del día |
| 2026-12-09 | JOIN-1 | (ver git) | «Encuentra tu barbería» más simple: QR principal, invitación en una hoja |
| 2026-12-09 | PASS-1 | (ver git) | Ojito para ver la contraseña |
| 2026-12-09 | Q2-f | (ver git) | e2e: reintentar el arranque cuando Android mata la app recién abierta en el CI |
| 2026-12-09 | VEN-1 | (ver git) | Panel del proveedor también desde Ajustes del cliente; flujo 08 de Maestro |
| 2026-12-09 | Q2-b | (ver git) | «Abierto todo el día» / «cierra a medianoche» en vez de «cierra 24:00» |
| 2026-12-09 | BOM-1 | (ver git) | Compose BOM 2026.12.00 (Material3 1.5) con compileSdk 37.1 |
| 2026-12-09 | CR-1 | (ver git) | Mapa de R8 a Crashlytics automático con google-services solo en release (id único por build) |
| 2026-12-09 | PLN-4 | (ver git) | 3 días de gracia para planes pagados vencidos (dominio, reglas, panel del CEO y aviso del dueño); reglas en prod |
| 2026-12-09 | Q1-c | (ver git) | Instrumentados en verde: `emulatorTest` con tiempo real y correo verificado en los tests de reservas; PLAN.md recuperado (697a0fa borró 164 líneas) |
| 2026-12-09 | Q2-c | (ver git) | Maestro: cobrar y deshacer, cancelar y la invitación del barbero (6 flujos); emulador `pixel_6` en el CI |
| 2026-12-08 | PROD-2-b | (ver git) | Quitar un producto agregado por error a una cita (reglas en prod) |
| 2026-12-08 | PRD-2-c | (ver git) | Deshacer una venta de mostrador hecha por error (reglas en prod) |
| 2026-12-08 | PRD-2-b | (ver git) | El barbero vende en mostrador desde su inicio (sin ver el resumen del mes) |
| 2026-12-12 | PLAY-0 | (ver git) | Cuenta de Play (personal, regla de 12 personas × 14 días) y ficha al día con lo nuevo |
| 2026-12-12 | MC-2 · ETA-2 | (ver git) | El cliente ve todas sus citas en el inicio; en cuánto llega y llego tarde, hasta que confirma |
| 2026-12-12 | HORA-12 | (ver git) | Las horas se muestran a 12 h con a.m./p.m.; se guardan igual en 24 h |
| 2026-12-12 | ZONA-1 | (ver git) | Sin opción de zona horaria: todas en hora del centro; reglas desplegadas |
| 2026-12-13 | REF-1-c (dueño) · PROX-2 | (ver git) | Mes gratis por cada 3 recomendados que pagan (tope 4/año); resumen de mañana a las 10 p.m. para cliente y dueño |
| 2026-12-13 | BIO-2 · SRV-2 | (ver git) | Entrar con huella tras cerrar sesión (opcional, con BIO-1); hasta 2 servicios por cita con tiempo y precio sumados; reglas desplegadas |
| 2026-12-13 | Pruebas en emulador | (ver git) | 13/13 flujos de Maestro (nuevo: dos servicios); la hora grande del inicio ya no se parte en dos; huella probada en emulador y aviso si cambian las huellas |
| 2026-12-13 | RATE-2 · BIO-2 | (ver git) | Estrellas por barbero en Ventas (índice en prod); login con huella muestra solo «Entrar con huella» y «Entrar con otra cuenta» |
| 2026-12-13 | NEWS-1 | (ver git) | Campanita de noticias del CEO para clientes y dueños (módulo `feature:news`); reglas en prod; probada en emulador |
| 2026-12-13 | NEWS-2 | (ver git) | Avisos de noticias por temas de FCM (`news_clients` / `news_owners`) mandados desde la consola de Firebase; falta verlo en teléfono con release |
| 2026-12-13 | NEWS-3 | (ver git) | Las noticias del panel también llegan como aviso: revisión cada 4 h en el teléfono; probado en emulador |
| 2026-12-13 | GAME-1 | (ver git) | Memorama de cortes para el cliente (3 niveles, récord en el teléfono, 0 lecturas); flujo de Maestro 14 |
| 2026-12-13 | REF-1-c (cliente) | (ver git) | Cada 3 amigos que vienen, un corte gratis para quien invitó; el amigo gana un sello. Reglas en prod; flujo de Maestro 15 |
| 2026-12-13 | Teléfono (A33, prod) | (ver git) | Versión de producción instalada en el Galaxy A33 y el S21+. Probado en el A33: escáner del QR (Q-R-a, por Carlos), Premios con «Te faltan 3 amigos» (REF-1-c) y memorama con dibujos. MODE-2 sigue sin probar: la cuenta del A33 es solo de cliente |
| 2026-12-13 | SMALL-1 | (ver git) | Pantallas chicas y letra grande (360 × 640 dp, 130 %): barra de abajo, hora de la cita, tarjetas de números, memorama, cabecera del dueño, burbuja y pestañas. Abierto OEM-1 (Xiaomi/Honor cierran apps en segundo plano) |
| 2026-12-13 | OEM-1 | (ver git) | «¿No te llegan los avisos?» en Ajustes/Perfil solo en Xiaomi, Honor y parecidas con la app restringida; lleva a «Sin restricciones» |
| 2026-12-13 | SMALL-2 + MODE-2 | (ver git) | Botones de alto fijo ya no cortan el texto con letra grande (visto en el A33). MODE-2 probado en el A33 de ida y vuelta |
| 2026-12-13 | Teléfono (A33, dueño) | (ver git) | N1-b: el botón abre WhatsApp (sin cuenta en ese teléfono). NEWS-2: permiso de avisos y revisión cada 4 h listos; falta mandar el aviso de prueba |
