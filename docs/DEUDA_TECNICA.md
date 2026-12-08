# Deuda técnica y pendientes

Backlog único de todo lo que falta, ordenado por prioridad. Cada punto se resuelve con TDD:
primero el test que demuestra el hueco, luego el arreglo. Al cerrarlo, se marca aquí y en [PLAN.md](PLAN.md).

**Prioridad**
- **P0** bloquea el lanzamiento en Google Play.
- **P1** antes del lanzamiento: riesgo real para el negocio o los datos.
- **P2** primeras semanas después del lanzamiento.
- **P3** cuando haya tiempo.

**Esfuerzo:** S (≤ 2 h) · M (medio día a 1 día) · L (varios días).
**Decisión:** el punto necesita que el dueño del producto elija una opción antes de programarlo.

Estado a la fecha: fase 9 en curso (A7 listo; PLAY-1 y L2 listos en el repo; faltan tu llave, tu correo de contacto y L1, el proyecto real) · CI en verde. ✅ = resuelto (ver «Resueltos» al final).

---

## 1. Huecos de la fase 7 (clientes, lealtad y penalizaciones)

Encontrados revisando el código ya implementado.

| ID | Prioridad | Esfuerzo | Hueco | Cómo resolverlo | Cómo probarlo |
|---|---|---|---|---|---|
| F7-1 | ✅ | S | **Re-penalización inmediata.** Al terminar la penalización, `noShows` sigue en 3; el 4.º no-show vuelve a penalizar 14 días (`total >= 3` en `Loyalty.kt`). **Decisión:** ¿se cuenta desde cero después de cada penalización? | Opción A: penalizar cuando `noShows % 3 == 0`. Opción B: contar solo no-shows de los últimos 90 días. | Test de dominio: 3 no-shows → penaliza; 4.º → no penaliza (opción A). |
| F7-2 | ✅ | M | **No había "deshacer"** de atendida/no-show. | Ver «Resueltos». |
| F7-2-b | P3 | S | Deshacer el no-show que penalizó **no restaura las citas futuras** que la penalización canceló (F7-3). | La agenda ya dice cuántas se cancelaron; ofrecer volver a agendarlas (el horario puede estar tomado). |
| F7-2-c | ✅ | S | "Deshacer" seguía visible pasados los 15 min (y "Atendida" no aparecía al llegar la hora). | Ver «Resueltos». |
| F7-3 | ✅ | S | **Penalizado con citas futuras.** La penalización no toca las citas ya reservadas. **Decisión:** ¿se cancelan o se respetan? | Si se cancelan: en el mismo flujo del 3.er no-show, cancelar sus citas BOOKED futuras y liberar bloques. | Dominio + reglas del batch. |
| F7-4 | P3 · parcial | S | **Pantallas desactualizadas.** La agenda y el inicio del cliente ("Mis citas", R-1) ya refrescan la hora cada minuto; faltan clientes y lealtad. "Penalizado hasta", y los botones atendida, no-show y cancelar, se calculan al llegar datos. Con la pantalla abierta no se actualizan al pasar la hora. | Un "reloj" en el ViewModel que actualice `now` cada minuto. | ViewModel con reloj de prueba: avanzar el tiempo cambia `canComplete` y `penalizedUntil`. |
| F7-5 | P2 | M | **Lista de clientes limitada.** Solo los 50 actualizados más recientemente, sin búsqueda ni paginación. Un penalizado antiguo puede no aparecer. | Paginación (`startAfter`) y búsqueda por nombre (prefijo en un campo `nameLower`). | Gateway contra emulador; ViewModel con fake. |
| F7-6 | ✅ | S | **Clientes sin ficha.** Quien solo ha reservado (sin visita marcada) no aparece en la lista. **Decisión:** ¿deben aparecer? | Crear la ficha al reservar: 1 escritura más por reserva y su regla. | Reglas + dominio. |
| F7-7 | P3 | S | El nombre de la ficha se copia una vez; si el cliente lo cambia, no se actualiza. | Actualizar `name` en cada atendida o no-show (la regla ya permite el campo). | Dominio. |
| F7-8 | ✅ | S | **Barberos canjean premios.** La regla usa `isTenantStaff()`. **Decisión:** ¿solo el dueño? | Cambiar a `isSelf(tenantId)` si se decide. | Reglas. |
| F7-9 | P2 | M | **Marcar estado requiere internet.** Es una transacción, y sin red falla. Hay barberías con conexión mala. | Mostrar claramente "sin conexión, reintenta" con un botón de reintentar. Cola offline más adelante. | ViewModel con repo que falla por red. |
| F7-10 | P2 | S | **Canje de premio sin probar en dispositivo.** Necesita 10 visitas. | Sembrar 10 visitas en el emulador y canjear desde la pantalla de clientes. | Prueba de punta a punta (ver sección 4). |
| F7-11 | P3 | S | **Costo de marcar estado sin medir.** Unas 4 lecturas de reglas + 1 de la transacción por cita. | Documentarlo en FIREBASE.md y vigilar el uso en la consola. | — |

## 2. Seguridad y abuso

| ID | Prioridad | Esfuerzo | Hueco | Cómo resolverlo |
|---|---|---|---|---|
| V3 | **P0 · parcial** | M | **Abusos saltándose la app.** Las reglas no pueden recorrer listas: alguien con un script puede reservar fuera del horario del barbero o en un día libre (N2), saltarse el límite de 2 citas (B5) o crear muchas citas. | **App Check con Play Integrity** (gratis en Spark) y exigirlo en Firestore. Probar primero en modo "monitor". |
| A14 | ✅ | S | **Verificación de email.** Se envía el correo pero no se exige. **Decisión:** ¿el dueño debe verificar antes de operar? | Si sí: bloquear catálogo y código hasta `emailVerified`, con botón "ya verifiqué" que recargue el usuario. |
| R2 | P2 | S | **Precio escrito por el cliente.** La regla solo pide entero ≥ 0; podría guardar $0. Hoy se cobra en el local con el precio real. | Si algún día se cobra en la app: guardar los servicios como mapa por id en el catálogo para que la regla compare el precio. |
| W3 | P3 | S | **Dos invitaciones para el mismo barbero** ligan dos cuentas a él. | Al crear una invitación, avisar si ya hay una cuenta ligada a ese barbero. |

## 3. Funcionalidad que falta (negocio)

| ID | Prioridad | Esfuerzo | Falta | Notas |
|---|---|---|---|---|
| ~~LIC-1~~ ✅ | P2 | M | **Límite de barberos solo en la app.** Cerrado: las reglas cuentan los activos (`activeCount`). Básico 3, Pro 5, prueba 5; `AddBarberUseCase` y `SetBarberActiveUseCase` lo revisan. | Las reglas no cuentan elementos de una lista con `active == true`. Opción: guardar `activeBarbers` en el catálogo, validarlo contra `license.plan` y probarlo en `license.rules.test.js`. |
| R-12 | P1 | M | El código de la barbería se pierde si el cliente instala la app desde el enlace. | Install Referrer API: leer `c=` del referrer en el primer arranque y guardarlo como código pendiente. |
| REM-1 | ✅ | M | El cliente que no tiene cita no recibía ningún recordatorio para volver. | Aviso local a los 21 días de su última visita (SUG-1 guarda la visita en el teléfono). Falta REM-1-b: que el dueño elija los días. |
| REM-1-b | P3 | S | Los días del recordatorio son fijos (21; Carlos lo confirmó el 7 dic). | Campo en el documento de la barbería + regla + ajuste en "Premios"; el texto del aviso debe decir los días. |
| BOM-1 | P2 | S | Compose BOM en 2026.09.00 (n-1): 2026.11.01+ pide compileSdk 37.1. | Descargar la plataforma 37.1, subir compileSdk y el BOM; probar `assembleQa`. |
| AG-1 | ✅ | M | La agenda del dueño se podía ver mejor. | Diseño A: resumen en tres números y bloques Ahora / Después / Hecho. Pendiente AG-2 (huecos libres, P3). |
| SUG-1 | ✅ | S | Al cliente sin cita no se le sugería nada. | "¿Ya te toca?" con su último corte y "Reservar lo mismo". Pendientes P3: SUG-1-b (el más pedido para quien nunca fue) y SUG-1-c (teléfono nuevo). |
| PROD-1-b | ✅ | S | La agenda y "Tu próxima cita" no decían qué extras lleva la cita. | Etiquetas en la agenda y "Con …" en la próxima cita. |
| PROD-2 | ✅ | M | El barbero no podía agregar productos al cobrar. | "+ Producto" en la agenda; regla `addsExtras` (solo agregar, hasta 10, su barbero o el dueño). Queda PROD-2-b (quitar por error, P3). |
| PROD-1-c | P3 | S | Con la sesión vencida, guardar en el catálogo espera sin aviso. | Tiempo límite o escuchar `INVALID_REFRESH_TOKEN` y mandar al login. |
| ~~VEN-2~~ ✅ | P1 | S | Desplegado el 7 dic. El panel del CEO consulta `licenseHistory` como grupo; en producción hay que desplegar `firestore.indexes.json`. | `firebase deploy --only firestore:indexes` antes de publicar. |
| VEN-1 | P3 | S | La entrada al panel solo está en Ajustes del personal. | Agregarla también en Ajustes del cliente si el proveedor no es dueño. |
| A7 | ✅ | M | **Eliminar cuenta y datos** (obligatorio en Google Play). | Ver «Resueltos». |
| A7-b | ✅ | S | **Barberos de una barbería borrada** seguían con un rol que apuntaba a nada. | Ver «Resueltos» (junto con A16). |
| A16 | ✅ | M | **El dueño no podía quitarle el acceso a un barbero.** Desactivarlo en el catálogo no tocaba su perfil: seguía viendo su agenda (nombres y teléfonos) y podía cancelar o marcar citas. | Ver «Resueltos». |
| A16-d | ✅ | S | Un barbero sin acceso veía "+ Agendar cliente". | Ver «Resueltos». |
| A16-e | ✅ | S | Pantallas que decían "Sin conexión" ante cualquier error. | Ver «Resueltos». |
| A16-f | ✅ | S | Caché de Firestore de la cuenta anterior en el teléfono. | Ver «Resueltos». Verificado solo indirectamente en el emulador (QA no es depurable): falta comprobarlo en un teléfono. |
| A7-c | ✅ | S | Clientes de una barbería borrada la seguían teniendo guardada. | Ver «Resueltos». |
| A7-d | ✅ · parcial | S | **Barbería muy grande:** Spark permite 20 000 borrados al día. | Si Firestore responde `RESOURCE_EXHAUSTED`, la pantalla dice que se llegó al límite del día y que mañana sigue donde quedó (antes: error desconocido). No cuenta lo borrado; probado solo con tests (el emulador no tiene cuotas). |
| PLAY-1 | **P0 · parcial** | S | Páginas listas en `web/` (privacidad y borrar cuenta), workflow manual de GitHub Pages y respuestas del formulario en [RELEASE.md](RELEASE.md). Falta poner responsable y correo, y publicarlas. · **Política de privacidad y formulario de "Seguridad de los datos"** en Play Console. | Datos que se guardan: email, nombre, teléfono, citas. Play también pide un **enlace web para solicitar el borrado** sin instalar la app (página simple que explique el borrado desde la app y dé un correo de contacto). |
| X3 | P2 | S | **El ícono es provisional** (tijeras vectoriales). | Reemplazar por el ícono de marca cuando exista. |
| N1 | ✅ | L | **El personal no puede reservar por un cliente** (por teléfono o de mostrador). | Ver «Resueltos». |
| N2 | ✅ | M | **Sin excepciones de horario.** | Ver «Resueltos». |
| N1-b | ✅ | S | **El cliente sin app no recibía recordatorio.** | "Avisar por WhatsApp" en la agenda: abre `wa.me` con el mensaje escrito (servicio, día, hora, barbero); lo envía el personal. Solo citas sin app con teléfono válido y antes de la hora. 10 dígitos = México (+52). |
| N1-c | P3 | M | **Un cliente sin app que después se registra** no hereda sus visitas. | Unir por teléfono cuando el dueño lo decida (pantalla de clientes). |
| N2-b | ✅ | S | **Bloquear un día con citas ya reservadas** no avisaba ni las cancelaba. | Al guardar el día libre (un barbero o toda la barbería, día completo o rango) se cuentan las citas que choca (1 consulta del día) y se ofrece "Cancelar N citas" o "Dejarlas". Puerto `TimeOffAppointments` en catálogo; `:app` lo conecta con booking. |
| N2-d | P3 | S | Los clientes **sin app** de las citas canceladas por un día libre no se enteran solos. | El diálogo pide avisarles por teléfono; ofrecer ahí sus enlaces de WhatsApp (N1-b). |
| N2-c | ✅ | S | **"Hoy" del día libre salía en UTC** (el reloj de la app), no en la zona de la barbería: desde las 18 h de CDMX ya era "mañana" y no se podía bloquear el día en curso. | `ShopCalendar` en catálogo; `:app` lo conecta con la zona de booking (sin leerla: CDMX, nunca UTC). |
| N3 | ✅ | M | **Recordatorios de cita** (fase 8). | Notificaciones locales con WorkManager. Push del servidor requiere Blaze (no). |
| N4 | P2 | M | **Reagendar.** Hoy es cancelar y volver a reservar, y pierde la regla de 2 h. | Caso de uso que haga las dos cosas en una transacción. |
| N5 | ✅ | S | **Zona horaria fija.** | Tarjeta "Zona horaria" en el inicio del dueño (18 zonas; la regla valida la misma lista y un test las compara). No se cambia con citas por venir: su hora quedaría corrida (1 lectura, índice `status + date`). |
| N6 | ✅ · parcial | M | **Registrarse e iniciar sesión con Google** (además del correo), según los lineamientos de Google. | Credential Manager (`GetSignInWithGoogleOption`) + Firebase Auth (gratis en Spark). Botón con la "G" y colores de marca; sin perfil → "Completa tu registro" (cliente o dueño); borrar cuenta confirma con Google. Probado de punta a punta en el emulador con un token de prueba. **Falta N6-a:** L1 + `webClientId` + SHA-1 para probarlo con Google real. |
| N6-b | P3 | S | Cuenta de correo **sin verificar** + entrar con Google con el mismo correo → Firebase quita la contraseña y deja Google. | Es lo seguro; falta decirlo (texto de ayuda o aviso al entrar). |
| T1 | ✅ | M | **Un solo tema y la fuente del sistema** (no era la tipografía pedida). | Tipografía "Atrevido": Syne (títulos) + Manrope (texto), OFL, dentro de la app. 6 temas (Obsidiana y oro por defecto, Poste clásico claro, Poste nocturno, Whisky y cuero, Verde inglés, Vino y carbón). El dueño elige en "Ajustes de la barbería"; se guarda en `tenants/{id}.theme` (regla con lista blanca + test que la compara con `ShopTheme`) y lo ven su equipo y sus clientes. Sin lecturas extra: viene con el documento de la barbería. `PaletteTest` exige contraste WCAG AA en todos. |
| T1-b | P3 | S | Quien es personal de una barbería y reserva como cliente en **otra** ve los colores de la suya. | Elegir el tema según el modo (dueño/barbero/cliente) en `AppThemeViewModel`. |
| Q-R | ✅ · parcial | M | **Compartir la barbería con un QR.** | El dueño ve el QR en su tarjeta y lo comparte como imagen (ZXing, en el teléfono). El cliente toca "Escanear QR" (Google Code Scanner, sin permiso de cámara) o abre el enlace: `unirse.html?c=` → `barberia://unirse?c=` → se une solo. **Falta:** publicar `web/unirse.html` (PLAY-1) y probar el escáner con un teléfono real. |
| — | Fuera | — | Pagos en la app (MercadoPago) y push del servidor. | Requieren Cloud Functions → plan Blaze. Se retoman si se cambia de plan. |

## 4. Calidad y pruebas

| ID | Prioridad | Esfuerzo | Deuda | Cómo resolverla |
|---|---|---|---|---|
| Q1 | ✅ | M | **0 tests instrumentados.** | Ver «Resueltos». |
| Q1-b | ✅ | M | Los tests instrumentados **no corrían en el CI**. | Job `instrumented`: `android-emulator-runner` (API 34) + `firebase emulators:exec` que llama a `scripts/android-tests.sh`. |
| Q2 | P1 | M | **Las pruebas de punta a punta no están en el repo.** Se hicieron con un script local de adb. | Versionarlas con Maestro (YAML legible) o Compose UI Test; correrlas en CI con un emulador. |
| Q7 | ✅ | S | **Tests de reglas con fechas fijas** (20 nov y 1 dic de 2026): al pasar esas fechas 5 tests fallaban y el CI se habría puesto en rojo. | Ahora la cita es "dentro de 20 días". |
| U15 | ✅ | S | **El inicio del dueño no se desplazaba:** con las tarjetas nuevas los botones quedaban fuera de la pantalla. | Se desplaza; arriba lo diario (código, Agenda, Catálogo, Clientes) y abajo "Ajustes de la barbería". |
| Q3 | ✅ · parcial | S | **ktlint** corre en el CI (kotlinter 5.7.0, reglas en `.editorconfig`). **detekt** espera versión estable para Kotlin 2.4 (hoy solo 2.0.0-alpha). | Retomar detekt cuando salga 2.0 estable. |
| Q4 | P2 | M | Sin tests de UI (Compose) ni capturas de referencia. | Compose UI Test para formularios críticos (login, reserva). |
| Q5 | P2 | M | Accesibilidad revisada solo en puntos sueltos (botón flotante, etiquetas de estado). | Revisión completa: contraste, tamaños táctiles, TalkBack en cada pantalla. |
| Q6 | P3 | S | La revisión de versiones n/n-1 es manual. | Script que compare el catálogo de versiones con Maven, o Renovate con política "n-1". |

## 5. Arquitectura

| ID | Prioridad | Esfuerzo | Deuda | Cómo resolverla |
|---|---|---|---|---|
| AR1 | ✅ | S | **Textos fijos en `HomeScreen`** ("Agenda", "Catálogo", "Clientes", "Cerrar sesión", "Revisa tu correo…"), fuera de `strings.xml`. | Moverlos a recursos. |
| AR2 | P2 | M | **El home vive en `:app`** (`HomeViewModel`, `HomeScreen`): lógica de pantalla en el composition root. | Crear `feature:home:presentation`. |
| AR3 | P2 | M | **`feature:booking` creció demasiado:** reservas + agenda + clientes + lealtad (27 archivos). | Dividir en `feature:agenda` y `feature:clients`; el mapa mostrará el antes y el después. |
| AR4 | P3 | M | **Acoplamiento entre features.** Tres módulos de presentación dependen de `auth:domain` solo para saber quién es el usuario. | `core:session` con una interfaz mínima (`CurrentUser`); auth la implementa. |
| C17 | P3 | — | Editar el catálogo sin red falla (las transacciones necesitan servidor). | Aceptado para el lanzamiento. |

## 6. Lanzamiento

| ID | Prioridad | Esfuerzo | Falta | Notas |
|---|---|---|---|---|
| L1 | **P0** | S | **Proyecto real de Firebase** (Spark), `firebase.properties` y publicar reglas e índices. | Pasos en [FIREBASE.md](FIREBASE.md). Lo hace el dueño de la cuenta de Google. |
| ~~L2~~ ✅ | P0 | S | Llave real creada el 7 dic (`~/keys/barberia-upload.jks`). **Firma de release.** El build ya firma con `keystore.properties` (probado con una llave de prueba). Falta que el dueño cree su llave de subida. | Pasos en [RELEASE.md](RELEASE.md). |
| L3 | ✅ | S | **Ícono de la app y fuentes.** | Ícono adaptativo ✅; fuentes Syne + Manrope en `core:designsystem` (ver T1; reemplazan a Playfair/DM Sans por decisión del dueño). |
| L4 | ✅ | S | **Crashlytics y Analytics** (fase 8). | Gratis en Spark. Sin datos personales en los eventos. |

---

## Orden sugerido

| Bloque | Qué incluye | Por qué |
|---|---|---|
| 1. Decisiones (sin código) | F7-1, F7-3, F7-6, F7-8, A14 | Hay que elegir política antes de programar. |
| 2. Fase 8 | V3 (App Check), N3 (recordatorios), L4 (Crashlytics), L3 (ícono y fuentes) | Ya era la siguiente fase y cierra el riesgo de abuso. |
| 3. Huecos de negocio | F7-1 ✅, F7-2 ✅, N1 ✅, N2 ✅ | Lo que más va a notar una barbería real en su primera semana. |
| 4. Red de seguridad | Q1, Q2, Q3 | Antes de que el código crezca más. |
| 5. Fase 9 | A7 ✅, A7-b ✅, A16 ✅, PLAY-1, L1, L2 | Publicación. |
| 6. Después del lanzamiento | El resto de P2 y P3 (AR1-AR4, F7-4, F7-5, N4-N6, Q4-Q6) | Mejoras sin bloqueo. |

---

## Resueltos

| ID | Decisión | Cómo quedó |
|---|---|---|
| F7-1 | Contar desde cero | Penalización cada 3 faltas (3, 6, 9…); el total de faltas se conserva como historial. Dominio y reglas (`noShows % 3 == 0`). |
| F7-3 | Sí, cancelar | Al penalizar se cancelan sus citas futuras en esa barbería, con cualquier barbero, y se liberan los horarios. Cualquier personal puede ver y cancelar las citas de un cliente **solo si está penalizado**. La agenda avisa cuántas se cancelaron. |
| F7-6 | Sí: quienes reservaron | La ficha se crea en la primera reserva, en ceros y en la misma transacción. El cliente no puede regalarse visitas (reglas). Quien solo se unió con el código y no reservó no aparece. |
| F7-8 | Solo el dueño | Canjear premios: regla `isSelf(tenantId)`. |
| A14 | Sí (gratis en Spark: 1,000 correos de verificación al día) | El dueño ve "Verifica tu correo" con "Ya lo verifiqué" y "Reenviar" (máx. 1 cada 60 s). Catálogo, agenda, clientes y código quedan bloqueados hasta verificar; las reglas exigen `email_verified` para catálogo, códigos e invitaciones. |
| A15 | (nuevo) | Tras verificar se fuerza un token nuevo (`getIdToken(true)`); si no, las reglas veían "no verificado" hasta 1 hora. |
| AR1 | — | Los textos del home pasaron a `strings.xml`. |
| X1 | (nuevo) | El home del dueño arrancaba suponiendo "verificado": mostraba un instante el código e intentaba crearlo (rechazado) y podía no reintentar al verificar. Ahora espera a cargar el usuario y el código se crea solo con el correo verificado. |
| X2 | (nuevo) | Si fallaba cancelar alguna cita futura del penalizado, el aviso lo callaba. Ahora dice cuántas faltan. |
| N3 | Fase 8 | Recordatorio local 3 h antes (todavía se puede cancelar). Revisa que la cita siga vigente y no haya empezado (R2, R6); se sincroniza al abrir el home (R3, otro teléfono o reinstalación); se pide permiso en Android 13+ (R4); se borra al cancelar (R5). |
| L4 | Fase 8 | Crashlytics: solo envía en release (debug/QA apagado). Subir el mapa de R8 queda para cuando exista el proyecto real (L1). Declarar en Play (PLAY-1). |
| V3 (parcial) | Fase 8 | App Check con Play Integrity instalado en release. **Falta:** registrar la app en App Check y activar "Enforce" en la consola (primero modo monitor), cuando exista el proyecto real. |
| N1 | Huecos de negocio | **"+ Agendar cliente"** en la agenda: nombre, teléfono opcional (solo dígitos), servicio, barbero (el barbero solo en su agenda), día y hora. Se acepta el turno que empezó hace hasta 14 min (cliente que ya está en el local). La cita queda con `clientUid = null`: sin ficha, sin visitas, sin penalización ni límite de citas. Reglas: solo el personal la crea (un cliente no puede esquivar su penalización así), teléfono ≤ 20, inicio hasta 20 min atrás; atender o no-show sin ficha. En la agenda se ve "Sin app · teléfono". |
| N2 | Huecos de negocio | **Días libres** por barbero (todo el día o un rango: "hoy salgo temprano") y **"Cerrar la barbería un día"** (todos los barberos). Viven en el documento del catálogo: 0 lecturas extra. Los pasados se borran al guardar y hay máx. 30 por barbero. La disponibilidad los respeta y los días libres completos salen deshabilitados al reservar. |
| N1-a | (nuevo) | Las reglas no validaban el nombre del cliente en las reservas; ahora `clientName` es texto de 1 a 80. Una cita de cliente no puede llevar `clientPhone`. |
| L3 (parcial) | Fase 8 | Ícono adaptativo (con versión monocromática). **Faltan** las fuentes Playfair/DM Sans: hay que agregar los archivos (licencia OFL) o usar fuentes descargables. |
| A7 | Fase 9 | **"Eliminar mi cuenta"** en el home de cliente, dueño y barbero. Pide marcar "entiendo que no se puede deshacer" y la contraseña (Firebase exige un inicio de sesión reciente; también confirma que es el dueño de la cuenta). Orden: confirmar → borrar datos → perfil → cuenta de Auth; si algo falla, la cuenta sigue y se reintenta (cada paso continúa donde quedó). **Cliente:** sus citas en *todas* las barberías se encuentran con una consulta de grupo (`appointments where clientUid == uid`, índice en `fieldOverrides`); las que aún puede cancelar se cancelan (liberan el horario) y todas quedan sin uid ni nombre; su ficha en cada barbería se borra antes de anonimizar. **Dueño:** además se borra su barbería: citas y días (lotes de 200 + 200), fichas, invitaciones, catálogo, código y al final la barbería. Reglas: `delete` propio en perfil, ficha, barbería y sus subcolecciones; anonimizar solo la cita propia ya no cancelable. La agenda muestra "Cliente que eliminó su cuenta". |
| A7-a | (nuevo) | La casilla "Entiendo…" solo respondía al tocar el cuadrito, no el texto: ahora toda la fila se toca (`toggleable`, rol de casilla). |
| A16 + A7-b | Fase 9 | **"Quitar acceso a la app"** en cada barbero del catálogo (también desactivado). Busca las cuentas que usaron alguna invitación de ese barbero (las invitaciones usadas no se borran) y crea `tenants/{t}/revoked/{uid}`; dice a cuántas cuentas se quitó (o que no había ninguna). Las reglas de barbero (`isBarberOf`, `isStaffOfTenant`) agregan `!exists(revoked/uid)`: 1 lectura más solo en operaciones de barbero. El barbero ve "El dueño te quitó el acceso…" o "Esta barbería ya no existe" en su home (2 lecturas al abrirlo; dueño y cliente no gastan) y **"Seguir solo como cliente"** borra su rol (regla `leavesStaff`: todo o nada, solo BARBER). Para volver basta una **invitación nueva**: al aceptarla se borra la revocación en el mismo batch, solo si la invitación es posterior a la revocación. Al borrar la barbería (A7) también se borran sus revocaciones. |
| A16-a | (nuevo) | Al perder el acceso, la agenda seguía mostrando las citas de la caché local: ahora se vacía al recibir el error. |
| A16-b | (nuevo) | "Seguir solo como cliente" guardaba el cambio pero la pantalla no avanzaba: borrar el modo **antes** navegaba, destruía la pantalla y cancelaba el resto. Lo mismo pasaba (por suerte sin efecto) al eliminar la cuenta. Ahora el modo se borra al final. |
| A16-c | (nuevo) | La agenda decía "Sin conexión" ante una falta de permiso: ahora "Ya no tienes acceso a esta barbería" (`BookingFailure.NoAccess`). |
| F7-2 | Huecos de negocio | **"Deshacer"** junto a "✓ Atendida" / "✗ No llegó", solo para el dueño y durante 15 min desde que se marcó (hora del servidor). La cita vuelve a reservada (conserva su horario) y la ficha se corrige en la misma transacción: una visita menos (no si ya canjeó un premio con ella) o una falta menos; si esa falta fue la que penalizó, se quita la penalización y el aviso. Sin cuenta: solo la cita. Reglas `undoesMark` en cita y ficha. |
| R9 | (nuevo, seguridad) | El servidor no validaba `updatedAt` en las citas: un barbero podía poner cualquier hora (el plazo de deshacer depende de ella). Ahora debe ser `request.time`. |
| R10 | (nuevo, seguridad) | Se podía marcar "no llegó" **sin sumar la falta** en la primera cita de un cliente: la ficha se crea apuntando a esa cita y la regla solo miraba eso. Ahora la ficha debe escribirse en el mismo batch (`updatedAt == request.time`). |
| E1 | (nuevo, estabilidad) | **Un error no manejado en una pantalla cerraba la app** (`viewModelScope` sin manejador) y, si era en un intent, la pantalla dejaba de responder. Ahora `MviViewModel` lo atrapa, la cola sigue y en release se reporta a Crashlytics como no fatal. |
| E2 | (nuevo) | "Mis citas" no tenía `catch`: con un error de Firestore (permiso, índice faltante en producción) la app se cerraba. Ahora muestra el motivo. |
| A16-e | — | Todos los Flow del repositorio fallan con `BookingException` y cada pantalla muestra la falla real (sin acceso, sin conexión…). |
| A16-d | — | "+ Agendar cliente" se oculta sin acceso (aunque se cierre el aviso). |
| A16-f | — | Al cerrar sesión, soltar el rol o borrar la cuenta se deja una marca y en el siguiente arranque se borra la caché de Firestore antes de la primera consulta (`clearPersistence`). |
| A7-c | — | Si la barbería guardada ya no existe, se olvida (no gasta una lectura en cada arranque) y se avisa "Tu barbería ya no está en la app". Los recordatorios ya eran seguros: el aviso revisa que la cita exista (R2). |
| U12 | (nuevo) | Al cliente se le ofrecía "Cancelar cita" con menos de 2 h (o ya empezada) y al tocar daba error. Ahora dice que ya no se puede y que avise a la barbería. |
| F7-2-c | — | Con la agenda abierta la hora avanza cada minuto: aparece "Atendida" al llegar la hora y "Deshacer" se va a los 15 min (también cierra U7). |
| E3 | (nuevo, error) | **Tras cualquier error de carga, la pantalla dejaba de actualizarse** (el `catch` estaba en el flujo de afuera y lo terminaba): en la agenda, cambiar de día ya no cargaba nada; en el home del cliente, unirse a otra barbería no mostraba sus citas. Igual en clientes, reservar, lealtad y catálogo. Ahora el `catch` va adentro de cada consulta. |
| E4 | (nuevo, error) | "Agendar cliente" usaba `.first()` después de un `catch`: con un error del catálogo lanzaba `NoSuchElementException` (antes de E1 cerraba la app). Ahora `firstOrNull()`. |
| E5 | (nuevo) | Si una acción de la agenda fallaba de forma inesperada, los botones de esa cita quedaban bloqueados. Ahora se liberan y se muestra el error. |
| U13 | (nuevo) | Una cita que ya pasó (sin marcar) decía "faltan menos de 2 horas": ahora "Ya pasó la hora de esta cita". |
| Q1 | P1 | **10 tests instrumentados** con el SDK real de Firebase y las reglas reales (`scripts/android-tests.sh`): reservar y horario tomado, cancelar, marcar + deshacer (F7-2), agenda sin acceso, consulta de grupo + anonimizar + borrar barbería (A7), invitar/aceptar/revocar/volver (A16), registrar dueño en un batch y eliminar cuenta. Módulo `core:firebase-testing`. |
| E6 | (nuevo) | En debug/QA los errores inesperados de pantalla (E1) se tragaban en silencio: ahora van a logcat. |
