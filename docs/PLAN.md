# Plan de construcción — Barber-aApp (Kotlin + Firebase Spark)

## Reglas del juego

| Regla | Cómo se cumple |
|---|---|
| **Costo cero** | Solo plan **Spark**: Auth (email), Firestore, FCM, Crashlytics, Analytics, App Check, Remote Config. **Sin** Cloud Functions, Storage ni SMS (son solo Blaze). |
| **Librerías n o n-1** | Cada versión del catálogo es la última estable o la anterior. Se revisa al inicio de cada fase (ver *Versiones*). |
| **TDD** | Rojo → verde → refactor. Primero el test del caso de uso, luego el código mínimo. Ningún caso de uso entra sin test. |
| **Clean + MVI + SOLID** | Ver [ARCHITECTURE.md](../ARCHITECTURE.md). El dominio no sabe que existe Firebase. |

## Estrategia de pruebas (pirámide)

| Nivel | Qué prueba | Herramienta | Dónde corre |
|---|---|---|---|
| 1. Dominio (la mayoría) | Casos de uso y reglas de negocio puras | JUnit4 + coroutines-test, fakes a mano | JVM, sin emulador |
| 2. Reducers MVI | `reduce(state, result)` puro | JUnit4 | JVM |
| 3. ViewModels | Intent → State/Effect con fakes de casos de uso | coroutines-test + Turbine | JVM |
| 4. Repositorios | Mapeo DTO ↔ dominio y errores, con *gateways* falsos | JUnit4 | JVM |
| 5. Reglas de seguridad | Quién puede leer/escribir qué | `@firebase/rules-unit-testing` | Emulador de Firestore |
| 6. Integración Firebase | Repositorio real contra el emulador | Instrumentado (androidTest) | Emulador Android + Firebase |

Los niveles 1–4 corren con `./gradlew test`. El 5 con `npm test` en `firebase/`. Nunca contra el proyecto real: así no se gasta cuota.

> Backlog completo de pendientes y deuda técnica, con prioridad y esfuerzo: [DEUDA_TECNICA.md](DEUDA_TECNICA.md).

## Fases

| Fase | Entrega | Estado |
|---|---|---|
| 0 | Versiones n/n-1, plan, estrategia TDD | ✅ |
| 1 | Endurecer MVI y sesión (huecos 1–10 del diagnóstico) | ✅ |
| 2 | Auth con Firebase: login, registro dueño/cliente, recuperar contraseña, modo local, roles en Firestore | ✅ |
| 3 | Reglas de Firestore + tests en emulador + `firebase.json` | ✅ |
| 4 | Catálogo de servicios y barberos (dueño) | ✅ |
| 5 | Disponibilidad y reserva sin choques (cliente) | ✅ |
| 6 | Agenda del día, completar / cancelar / no-show (barbero y dueño) | ✅ |
| 7 | Clientes, penalizaciones y lealtad | ✅ |
| 8 | Recordatorios locales, Crashlytics, App Check, versión release | ✅ (App Check se activa con el proyecto real) |
| 8.5 | Huecos de negocio: el personal agenda clientes sin app (N1) y días libres (N2) | ✅ |
| 9 | Eliminar cuenta (requisito de Google Play) y publicación | 🟡 eliminar cuenta ✅; publicación espera el proyecto real (L1, L2, PLAY-1) |
| 10 | Licencias y 15 días gratis (modelo de la farmacia); Básico 3 y Pro 5 barberos, anual o de por vida | ✅ |
| 10.5 | Uso: teclado sin tapar modales, rojo solo para lo destructivo, primeros pasos del dueño, horarios con reloj | ✅ |
| 12 | Componentes y rediseño: inicios del personal y del cliente sin íconos, con pestañas de texto | ⏳ personal y cliente listos (teléfono); falta tableta |
| 11 | Panel del CEO: barberías, activar, suspender, pagos | ✅ (teléfono) |
| 12 | Módulo de componentes + rediseño del inicio (teléfono y tableta) | ⏳ |
| 13 | Catálogo de cortes con imágenes y foto de referencia | ⏳ |
| 14 | Preparar el crecimiento: Spark → Blaze | ⏳ |
| 15 | KMP e iOS | ⏳ al último |

## Modelo de datos (pensado para gastar poco)

```
users/{uid}                         perfil + staffTenantId + staffRole   (1 lectura al iniciar sesión)
tenants/{ownerUid}                  barbería. El id ES el uid del dueño → las reglas no gastan lecturas extra
tenants/{t}/members/{uid}           barberos activos
tenants/{t}/catalog/main            TODOS los servicios en 1 documento   (1 lectura, se cachea)
tenants/{t}/availability/{barber_yyyyMMdd}  horarios ocupados del día   (1 lectura por día consultado)
tenants/{t}/appointments/{id}       citas (escucha en vivo solo las de hoy, con limit)
tenants/{t}/clients/{uid}           no-shows, penalización, puntos
```

Reservar = **transacción**: crear la cita y marcar el horario en `availability`. Son 2 escrituras y evita dobles reservas sin servidor.

## Huecos de casos de uso detectados

Lista viva: cada hueco se convierte en un test antes de cerrarse.

### Auth y cuenta
- [x] A1. No existe "olvidé mi contraseña".
- [x] A2. No se verifica el email al registrarse. Se envía el correo; todavía no bloquea el acceso (decidir en fase 9).
- [x] A3. Validación de registro: contraseña mínima, teléfono, nombre vacío.
- [x] A4. `switchMode` dependía del backend; con Firebase el modo es una preferencia local y debe sobrevivir al reinicio.
- [x] A5. Al cerrar sesión hay que borrar el modo elegido y los cachés.
- [x] A6. Un dueño que también es cliente de otra barbería: ¿qué modos ve? Todo el personal tiene modo cliente; el dueño también es barbero.
- [x] A7. Eliminar cuenta y datos (obligatorio en Google Play). Ver fase 9.
- [x] A8. Sesión sin internet: entrar con la sesión cacheada, no mandar al login.
- [x] A9. Registrar dueño crea `users` + `tenants` juntos (batch). Si falla uno, no puede quedar a medias. Batch + borrar la cuenta si falla el perfil.

### Encontrados al construir (fases 1–3)
- [x] A10. Firebase guarda el email en minúsculas: si el perfil lo guardaba como se escribió, la regla lo rechazaba y el registro fallaba. Se normaliza en el dominio.
- [x] A11. Carrera al registrarse: la sesión se abría antes de escribir el perfil y el dueño aparecía como cliente. El repositorio refresca el perfil al terminar.
- [x] A12. Textos sin color sobre fondo oscuro (faltaba un `Surface` raíz).
- [x] A13. Dos clics en "Enviar" corrían en paralelo: la base MVI ahora procesa intents en cola.
- [x] A14. El dueño verifica su correo antes de operar (app y reglas). A15: se fuerza token nuevo al verificar.

### Revisión antes de la fase 4
- [x] H1. Al registrar dueño se navegaba un instante al home de cliente (la cuenta existía antes que el perfil). La sesión queda en `Loading` mientras se registra.
- [x] H2. Sin red tras iniciar sesión, la app se quedaba en el login sin aviso. Nuevo destino `Offline` desde cualquier pantalla.
- [x] H3. En "sin conexión" no había forma de cerrar sesión.
- [x] H4. El modo guardado no era de un usuario: se guarda como `uid:MODO`.
- [x] H5. Las reglas permitían listar todas las barberías (un script podía gastar la cuota). Solo `get`.
- [x] H6. **R8 rompía la navegación en release** (renombraba `AppMode`). Lo encontró el nuevo build `qa`; regla de keep en `app/proguard-rules.pro`.
- [x] H7. `firebase-tools` global estaba en 15.15 (n-21). Se fija 15.36.0 en `firebase/package.json`.

### Reservas
- [x] B1. No permitir reservar en el pasado ni fuera del horario del barbero. → anticipación mínima 30 min.
- [x] B2. El servicio no puede terminar después del cierre. → el servicio cabe completo en un turno (no cruza el descanso).
- [x] B3. Dos clientes reservando el mismo horario a la vez (transacción). → mapa de bloques de 5 min por barbero y día; las reglas prohíben sobrescribir un bloque.
- [x] B4. Cliente penalizado no puede reservar hasta `penaltyUntil`. → app y reglas (P2).
- [x] B5. Límite de citas activas por cliente (evita acaparar horarios). → máximo 2 citas activas.
- [x] B6. Zona horaria: guardar en UTC y mostrar en la de la barbería. → zona horaria de la barbería; `startsAt` en UTC.
- [x] B7. Cancelación: hasta cuántas horas antes y qué pasa con el horario liberado. → hasta 2 h antes; también lo exigen las reglas (el dueño puede siempre).

### Huecos de negocio (N1 y N2)
- [x] N1. El personal agenda a quien llama o llega al local → cita con `clientUid = null`, nombre y teléfono; sin ficha ni penalización. Solo el personal (un cliente no puede esquivar así su penalización).
- [x] N1-a. Las reglas no validaban el nombre del cliente → `clientName` de 1 a 80; la cita de un cliente no lleva teléfono.
- [x] N1-d. Quien ya está en el local no podía entrar "ahora" (30 min de anticipación) → el personal puede usar el turno que empezó hace hasta 14 min (regla: 20 min con tolerancia de reloj).
- [x] N1-e. Atender o marcar no-show una cita sin cuenta → sin ficha (la regla P7 la exigía).
- [x] N2. Días libres (completo o rango) por barbero y "cerrar la barbería" → en el catálogo, sin lecturas extra; disponibilidad y selector de días los respetan.
- [x] N2-a. El documento del catálogo podía crecer sin límite → se borran los días libres pasados al guardar; máx. 30 por barbero.
- [x] N1-b. Recordatorio para el cliente sin app (WhatsApp desde la agenda, `wa.me`).
- [x] N1-d. El aviso por WhatsApp no decía el nombre de la barbería → la agenda guarda el nombre y el mensaje dice "tu cita en {barbería}".
- [x] N1-c. Unir el historial de un cliente sin app cuando se registra: en Clientes, «Unir visitas sin app» busca por teléfono (con o sin lada) las visitas atendidas sin cuenta y las suma a la ficha (+1 por cita, en el mismo batch; reglas `linksWalkIn` / `inheritsVisit`, solo el dueño y solo a fichas que ya existen). Las faltas sin app no se heredan.
- [x] N2-b. Bloquear un día que ya tiene citas: avisa cuántas y ofrece cancelarlas.
- [x] N2-d. Avisar a los clientes sin app de las citas canceladas por un día libre: al cancelarlas, el diálogo muestra «Avisar a Pedro (11:00)» por cada cliente sin app con teléfono, que abre WhatsApp con el mensaje escrito (`TimeOffCancelled.toNotify`, sin servidor).
- [x] N2-c. "Hoy" del día libre en la zona de la barbería (antes salía en UTC).
- [x] N5. El dueño elige la zona horaria (no con citas por venir).
- [x] U14. Al personal, cancelar después de la hora (o un rechazo de las reglas) ahora dice "Ya pasó la hora: márcala como atendida o «no llegó»" (`StaffCancelAfterStart`).

### Marca, temas y QR (diciembre 2026)
- [x] T1. Tipografía "Atrevido" (Syne + Manrope, dentro de la app) y 6 temas; el dueño elige y lo ven su equipo y sus clientes (`tenants/{id}.theme`, lista blanca en reglas).
- [x] T1-a. El rojo de error del tema oscuro no llegaba a 4.5:1 sobre negro → `ErrorOnDark`; `PaletteTest` revisa todos los temas.
- [x] T1-b. Personal que reserva como cliente en otra barbería ve los colores de la suya (P3). **Hecho (8 dic):** el tema sigue al modo: en modo cliente, los colores de la barbería donde reserva (`AppThemeViewModel` + `selectedMode`).
- [x] Q-R. QR del código: el dueño lo ve y lo comparte; el cliente lo escanea (Google Code Scanner) o abre `unirse.html` → `barberia://unirse`.
- [x] Q-R-a (13 dic, Carlos en su Galaxy A33). ~~Publicar `unirse.html`~~ (sitio de Ordo, `/barberia/unirse.html`, 9 dic) y probar el escáner en un teléfono real.
- [x] Q7. Tests de reglas con fechas fijas que ya pasaron → fechas relativas.
- [x] U15. El inicio del dueño no se desplazaba (botones fuera de la pantalla).
- [x] N6. Registro e inicio con Google (Credential Manager + Firebase Auth), además del correo. Botón con la marca de Google
  (oscuro/claro según el tema). Si la cuenta de Google no tiene perfil, la sesión queda en `NeedsProfile` → "Completa tu registro"
  (cliente o dueño). Para borrar la cuenta se confirma con Google en vez de contraseña. Contra el emulador se usa un token de prueba.
- [x] N6-a. Probar Google de verdad (Carlos entró como dueño con Google en el release del teléfono, 2026-12-07): necesita L1 + `webClientId` en `firebase.properties` y las huellas SHA-1 (debug y subida) en Firebase (tú).
- [x] N6-b. Quien se registró con correo **sin verificarlo** y luego entra con Google con el mismo correo pierde su contraseña **Hecho (8 dic):** la pantalla de verificar avisa que entrar con Google con ese correo deja solo Google.
  (Firebase deja solo Google, por seguridad). Avisarlo en la pantalla o documentarlo en la ayuda (P3).

### Operación
- [x] C1. Marcar no-show suma al contador y penaliza al llegar al límite. → al 3er no-show, 14 días (P1).
- [x] C2. Los puntos de lealtad se dan una sola vez por cita completada (idempotente). → la regla solo suma 1 cuando la cita pasa de BOOKED a COMPLETED (P3).
- [x] C3. Borrar un servicio que tiene citas futuras. → nunca se borra, se desactiva (sigue existiendo para citas viejas).
- [x] C4. Desactivar a un barbero con citas futuras. → se desactiva y sale de las reservas.
- [x] C5. Horarios del barbero: turnos que se enciman, días libres. → rangos válidos en pasos de 5 min, sin encimarse, turno partido permitido.

### Encontrados en la fase 4 (catálogo)
- [x] C6. Nombres repetidos sin importar mayúsculas/espacios; tampoco al reactivar uno inactivo.
- [x] C7. Duración de 5 a 480 min en pasos de 5; precio en centavos, de 0 a 100 mil pesos.
- [x] C8. Máximo 50 servicios y 20 barberos (también en las reglas): el documento no crece sin control.
- [x] C9. Dueño editando desde dos teléfonos: transacción + `version` que las reglas obligan a subir de 1 en 1.
- [x] C10. Barbería nueva sin documento: se ve como catálogo vacío y el primer guardado lo crea.
- [x] C11. Quien no es dueño ve el catálogo en solo lectura.
- [x] C12. Precio escrito como texto ("150", "150,5", "$19.99") → centavos sin redondeos.
- [x] C13. El botón flotante se anunciaba solo como "+" en TalkBack.
- [x] C14. `CatalogEditor` recibía una lambda que Koin no puede verificar → interfaz `IdGenerator` (lo detectó `KoinGraphTest`).
- [x] C15. La traducción de errores de Firebase estaba en `auth:data`; se movió a `core:firebase` para no duplicarla.
- [x] C16. Vincular un barbero del catálogo con una cuenta → invitaciones de un solo uso (A1).
- [ ] C17. Editar el catálogo sin red falla con aviso (las transacciones necesitan servidor). Aceptado para el lanzamiento.

### Fase 7 (clientes, lealtad y penalizaciones)
- [x] W2. Invitación de un barbero que el dueño desactivó después → ya no sirve.
- [x] W3. Dos invitaciones para el mismo barbero ligan dos cuentas a él (riesgo bajo). **Hecho (8 dic):** si el barbero ya tiene cuenta, crear otra invitación pide confirmar (`BarberHasAccount` → diálogo).
- [x] W4. El personal podía cancelar después de la hora y **esconder un no-show** → solo antes de la hora (app y reglas).
- [x] P1. Al 3er no-show, penalización de 14 días (reglas limitan cuándo y cuánto).
- [x] P2. Penalizado no reserva (app y reglas; 1 lectura extra por reserva).
- [x] P3. Cada visita suma una sola vez (solo con la transición BOOKED → COMPLETED de esa cita).
- [x] P4. Premio cada 10 visitas; no se canjea más de lo ganado.
- [x] P5. El dueño ve sus clientes (máx. 50) y quita penalizaciones; un barbero no.
- [x] P6. El cliente ve su progreso y hasta cuándo está penalizado.
- [x] P7. **Marcar atendida/no-show sin actualizar la ficha del cliente** → las reglas lo exigen en el mismo batch.
- [x] P8. La ficha solo la ven el cliente y el personal de esa barbería.
- [x] P9. Transacción: dos citas del mismo cliente marcadas a la vez no pisan el conteo.
- [x] U9. Etiqueta de estado igual al botón ("No llegó") → "✓ Atendida" / "✗ No llegó".
- [x] U10. El penalizado hacía todo el flujo y lo rechazaban al confirmar → "Reservar" deshabilitado.
- [x] U11. "1 visitas · 3 no llegó" → "Visitas: 1 · Faltas: 3 · Premios: 0".

### Fase 6 (agenda e invitaciones)
- [x] V1. Salir de la barbería con citas activas las ocultaba → no se permite.
- [x] V2. La ventana de 30 días solo estaba en la app → las reglas limitan a 31 días.
- [x] V3. Saltándose la app se puede reservar fuera de horario o crear muchas citas (las reglas no recorren listas) → App Check: Play Integrity en release (`app/src/release/.../AppCheckSetup.kt`), aplicado en Firestore el 9 dic (V3-a, V3-b). Queda V3-c.
- [ ] V3-c. Aplicar App Check también en Authentication cuando la app ya se baje de Play y la consola muestre que las peticiones verificadas son casi todas (Carlos, consola).
- [x] A1. Invitación de un solo uso (6 caracteres, vence en 7 días) para ligar barbero del catálogo ↔ cuenta.
- [x] A2. El barbero solo lee su agenda (las reglas exigen el filtro por `barberId`); el dueño ve a todos y filtra.
- [x] A3. La agenda se lee por día (sin índice compuesto: solo igualdades).
- [x] A4. Atendida solo después del inicio; no-show con 10 min de tolerancia (también en reglas para el personal).
- [x] A5. El personal cancela cuando sea y libera los bloques.
- [x] A6. Estados finales no cambian.
- [x] A7. Resumen del día (citas, atendidas, no-shows, cobrado / esperado).
- [x] A8. Invitación usada, vencida o persona que ya es personal → rechazada (app y reglas).
- [x] A9. Al aceptar la invitación la sesión se refresca y aparece el modo Barbero.
- [x] A10. El perfil no sabía qué barbero del catálogo es → `staffBarberId`.
- [x] A11. **Reloj del teléfono adelantado** (0.4 s en el emulador) hacía que el servidor rechazara invitaciones de 7 días exactos → 5 min de tolerancia en la regla. Lo encontró la prueba de punta a punta.
- [x] A12. Correr los tests de reglas borraba los datos del emulador que usaba la app → los tests usan el proyecto `demo-rules`.
- [x] U6. "1 citas" → plurales. U7. Botones de atendida/no-show en citas futuras → solo cuando aplican. U8. "Modo barber" → etiqueta en español.
- [x] A13 / W1. El dueño solo tiene modo Barbero si está ligado a un barbero del catálogo.

### Revisión de la fase 5 (antes de las pantallas y en la prueba de punta a punta)
- [x] R1. Una cita podía declarar bloques que no eran de su hora y **bloquear el día entero** del barbero → las reglas exigen que los bloques correspondan a inicio y duración (máx. 8 h).
- [ ] R2. El precio lo escribe el cliente (podría poner $0). Se valida entero ≥ 0; el cobro es en el local. Revisar si se cobra en la app.
- [x] R3. `startsAt` inventado para cancelar tarde → debe caer en la fecha y hora de la cita (±14 h por zona).
- [x] R4. "Mis citas" leía hasta 50 sin orden; las nuevas podían no aparecer → solo de hoy en adelante, ordenadas (índice compuesto).
- [x] R5. El dueño podría leer todo el historial de citas → la agenda lee por día (A3).
- [x] R6. No había forma de leer nombre y zona horaria de la barbería.
- [x] R7. El dueño no podía crear su código ni guardarlo en su barbería; las reglas validan que el código sea suyo.
- [x] R8. La barbería del cliente se guarda en el teléfono (0 costo); al reinstalar se vuelve a poner el código.
- [x] B15. Si otro tomó la hora al confirmar, se avisa y se recargan los horarios.
- [x] B16. Cambiar servicio, barbero o día limpia la hora elegida.
- [x] U1. "1 días a la semana" → plurales.
- [x] U2. Se podían elegir días en que el barbero no trabaja.
- [x] U3. **Otro usuario del mismo teléfono heredaba la barbería guardada** (lo encontró la prueba de punta a punta).
- [x] U4. "Mis citas" mostraba (y cobraba lecturas de) las canceladas.
- [x] U5. Chips sin seleccionar se veían como deshabilitados → `BarberChip` en el design system.

### Encontrados en la fase 5 (reservas)
- [x] B0. Sin poder listar barberías (H5), el cliente no tenía cómo encontrar la suya → `shareCodes/{CODE}` de 6 caracteres sin letras confusas.
- [x] B8. No reservar más de 30 días adelante.
- [x] B9. Servicio o barbero desactivado entre abrir la pantalla y confirmar: se valida contra el catálogo del momento.
- [x] B10. La regla de cancelación necesitaba la hora como instante → `startsAt` (UTC) en la cita.
- [x] B11. Firebase envolvía el "horario tomado" lanzado en la transacción y se veía como error desconocido.
- [x] B12. `GetAvailableSlots` devolvía lista vacía ante un error de red ("no hay horarios") → ahora devuelve el error.
- [x] B4. Cliente penalizado no puede reservar → con la fase 7 (penalizaciones). → app y reglas (P2).
- [x] B13. Pantallas de reserva (código de barbería, servicio, barbero, día, hora, confirmar, mis citas) + código del dueño.
- [x] B14. Prueba de punta a punta en emulador con el build QA: dueño arma catálogo y obtiene código; cliente se une, reserva y cancela; un segundo cliente ve el horario ocupado; el día queda liberado al cancelar.

### Revisión antes de la fase 5
- [x] G1. **Pérdida de datos**: el formulario de horario solo editaba el primer turno y al guardar borraba el turno partido.
- [x] G2. Si fallaba la escucha del catálogo se mostraba "sin conexión" en vez del motivo real (p. ej. sin permiso).
- [x] G3. No existía una vista general de la app: `scripts/app_map.py` genera `docs/APP_MAP.md` + JSON y el CI falla si se desactualiza.

### Encontrados en la fase 9 (eliminar cuenta, A7)
- [x] A7. Eliminar cuenta y datos desde la app, sin Cloud Functions (ver DEUDA_TECNICA «Resueltos»).
- [x] A7-a. La casilla de confirmación solo respondía al cuadrito.
- [x] A7-e. Una cita anonimizada se veía como "Sin app" con nombre vacío → "Cliente que eliminó su cuenta" (`isFromDeletedAccount`).
- [x] A7-b. Barberos de una barbería borrada quedaban con un rol que apuntaba a nada → "Seguir solo como cliente".
- [x] A16. El dueño no podía quitar el acceso a un barbero → `revoked/{uid}` + reglas; vuelve con invitación nueva.
- [x] A16-a. La agenda mostraba citas de la caché tras perder el acceso.
- [x] A16-b. Borrar el modo antes de terminar cancelaba la operación (soltar rol, eliminar cuenta).
- [x] A16-c. "Sin conexión" en vez de "sin acceso" en la agenda.
- [x] A16-d/e/f. Botón de agendar sin acceso, mensajes reales de error, caché borrada al salir.
- [x] A7-c. La barbería guardada ya no existe → se olvida y se avisa.
- [x] F7-2. Deshacer atendida/no-show (dueño, 15 min), con reglas.
- [x] R9. `updatedAt` de las citas lo pone el servidor.
- [x] R10. Marcar exige escribir la ficha en el mismo batch.
- [x] E1/E2. Errores no manejados ya no cierran la app; "Mis citas" muestra el motivo.
- [x] U12. Cancelar solo se ofrece al cliente con más de 2 h.
- [x] F7-2-b. Deshacer el no-show que penalizó devuelve las citas que la penalización canceló: al cancelarlas se anota `penaltyOf` (regla `cancelsForPenalty`) y, ya deshecho el no-show, el dueño las vuelve a reservar si su horario sigue libre (regla `restoresAfterPenalty`, hasta 30 min). La agenda avisa cuántas volvieron y cuántas no porque alguien tomó el horario.
- [x] F7-2-c. La agenda abierta actualiza la hora cada minuto.
- [x] E3. Un error de carga dejaba la pantalla sin actualizarse (catch fuera del flatMapLatest).
- [x] E4. `first()` tras `catch` en "Agendar cliente".
- [x] E5. Botones bloqueados tras un error inesperado en la agenda.
- [x] U13. Cita ya pasada decía "faltan menos de 2 horas".
- [x] Q1. Tests instrumentados de los gateways contra Emulator Suite (10, `scripts/android-tests.sh`).
- [x] E6. Errores inesperados visibles en logcat en debug/QA.
- [x] Q1-b. Los instrumentados corren en el CI (job `instrumented`).
- [x] A7-d. Límite diario de Spark: mensaje claro y se reintenta al día siguiente.
- [ ] PLAY-0. Cuenta de Play Console personal (25 USD). Las cuentas personales nuevas necesitan una prueba cerrada de 12 personas durante 14 días antes de producción; el nombre legal se muestra en «Acerca del desarrollador» (detalle en RELEASE.md).
- [ ] PLAY-1. Enlace web para pedir el borrado (lo exige Play además del botón en la app). 9 dic: se usan las páginas legales del sitio de Ordo (repo `pos-farmacia`) con apartado «Ordo Barbería»; las de `web/` se borraron. Falta ponerlas en Play Console.
- [x] L2-a. `release` se firma con `keystore.properties` (ver RELEASE.md).
- [x] L2. Llave de subida real creada (7 dic) con `scripts/crear-llave.sh` en `~/keys/barberia-upload.jks` (la contraseña se pide en una ventana de la Mac; no pasa por la terminal ni por git). `assembleRelease` y `bundleRelease` salen firmados (verificado con `apksigner`).

### Huecos de uso (diciembre 2026, antes del rediseño)
- [x] UX-1. El teclado tapaba los formularios en modales (catálogo) y en pantallas con campos → `BarberFormDialog` (se recorre con `imePadding` y se desplaza) e `imePadding` en las pantallas con campos.
- [x] UX-2. Rojo en todos lados (errores de red, avisos, "sin horario", plan) → color de **aviso ámbar** (`tertiary`, `Tone.WARNING`) en los 6 temas, probado en `PaletteTest`. El rojo queda **solo** para borrar, cancelar citas y quitar acceso.
- [x] UX-3. Primeros pasos del dueño: elegir de una lista lo que ofrece (`ServiceSuggestions`, `AddServicesUseCase`, todo o nada) y tarjeta "Primeros pasos" en el inicio (`SetupProgress`) que se va sola.
- [x] UX-4. Horarios: horas con reloj en vez de teclado (`BarberTimeField`), fecha del día libre con calendario (`BarberDateField`, sin días pasados) y "copiar este horario a los demás días".
- [x] UX-5. El calendario y el reloj salen en el idioma del teléfono (en un teléfono en inglés, "December"). Aceptable; revisar si se fija a español (P3). **Hecho (8 dic):** el reloj y el calendario se muestran siempre en español (`InSpanish` en BarberPickers).
- [x] UX-6. "Agendar cliente" (sin app) y la reserva del cliente aún eligen fecha con sus propios controles; unificarlos con `BarberDateField` en el rediseño (P3). **Hecho (8 dic):** no hace falta: «Agendar cliente» y la reserva ya usan la misma tira de días (`BarberDayTile`); el calendario queda para fechas lejanas (días libres).

### Ventas y horas pico (VT, diciembre 2026)
- [x] VT-1. Pantalla "Ventas" del dueño: cobrado, cortes, ticket promedio, no llegaron, ventas por día, mapa de horas pico (día × hora) y top de servicios y barberos. Pensado para Spark: **un documento por mes** (`tenants/{t}/stats/{yyyy-MM}`) que se suma con `FieldValue.increment` en la **misma transacción** que marca Atendida / No llegó / Deshacer; ver un mes cuesta **1 lectura**. Las reglas atan cada escritura a la cita cambiada en el mismo lote (`lastOp`, misma `updatedAt`, mismo mes) y limitan el paso (±1 cita, tope de dinero). Probado en el emulador (Atendida sumó en vivo).
- [x] VT-2. No hay respaldo de meses anteriores: solo cuenta desde que existe la pantalla (P3; se podría recalcular una vez leyendo las citas del mes). **Hecho (8 dic):** no aplica: en prod no hay citas anteriores a VT-1 (la app aún no se publica).
- [ ] VT-3. Las reglas no pueden comprobar que el monto sumado sea exactamente el precio de la cita (Firestore no compara incrementos con otro documento); un empleado con acceso podría inflar sus números hasta el tope por operación (P3, aceptable para el MVP).
- [x] VT-4. Los extras (PROD-2) suman dentro del precio de la cita, pero no se ven por separado en Ventas (P3). **Hecho (8 dic):** el resumen guarda `extrasCents` (reglas con tope) y Ventas muestra «De servicios» / «De extras» cuando hubo; cuentan desde esta versión.

### Inicio y agenda del dueño (diciembre 2026, ronda 2)
- [x] AG-4. En la agenda, lo ya hecho va en una lista corrida (una fila por cita, ~52 dp) en vez de tarjetas grandes; "No llegó" tachado.
- [x] HOME-1. Tarjetas del inicio del mismo alto en cualquier pantalla (`BarberTileRow` + `IntrinsicSize.Min`, textos a 1–2 líneas) y acciones en cuadrícula 2 × 2 (Agendar, Catálogo, Ventas, Clientes).
- [x] HOME-2. "Cobrado hoy" con el historial de cortes del día (las 3 últimas en el inicio y todas en una hoja, con enlace a Ventas del mes). Sin lecturas extra: sale de la agenda del día que ya se escucha.
- [x] HOME-3. Siguiente cita en una franja (hora en bloque dorado, cliente, servicio · barbero, precio); sin pendientes dice cuántas se atendieron.

### Diálogos, productos, marca y estilos (diciembre 2026, ronda 3)
- [x] UI-2. Diálogos con diseño propio en toda la app (`BarberFormDialog`): línea del color de la barbería arriba, título con subtítulo opcional y botones a lo ancho (principal relleno; rojo si borra). La invitación del barbero ya no usa el `AlertDialog` genérico.
- [x] PRD-1. Productos (cera, gel, perfume, aceite…) separados de los servicios extra: al agregar se elige "Producto" (solo nombre y precio, sin tiempo) o "Servicio extra" (minutos y si ocupa al barbero); el catálogo los lista en dos secciones. Sin cambio de datos ni reglas (un producto es un extra de 0 min).
- [x] PRD-2. Venta de mostrador: en Ventas, «+ Venta de mostrador» (producto en fichas con precio, cantidad − n +, total). Se guarda `tenants/{t}/sales/{id}` y en el mismo batch suma al resumen del mes (`counterSales`, `counterCents`, `cents` y el día; `lastSale` = la venta). Reglas: solo personal; precio × cantidad, 1–99 piezas, hasta $100,000; el resumen suma exactamente lo de la venta y nada de citas; la venta no se edita. El ticket promedio no cuenta el mostrador.
- [x] PRD-2-a. Hueco encontrado: borrar la cuenta del dueño fallaba si tenía ventas (las reglas no dejaban listar ni borrar `stats`). Ahora el dueño lista y borra `stats` y `sales`.
- [x] PRD-2-b. El barbero vende en mostrador: cuadro «Venta de mostrador» en su inicio, que abre Ventas en modo «solo vender» (sin el resumen del mes). Puede deshacer su venta en los primeros 15 min.
- [x] PRD-2-c. Deshacer una venta de mostrador hecha por error: «Deshacer venta» en el aviso «Vendido». La venta queda marcada (`undoneAt`, no se borra) y el mes resta justo lo suyo (`lastUndo`), en un batch. Reglas: una vez; el dueño siempre, quien la vendió en los primeros 15 min.
- [x] PRD-2-d. «Mostrador hoy» en Ventas del dueño (9 dic): las ventas de mostrador del día (la más reciente primero, con hora y total) y «Deshacer» en cada una; las deshechas quedan marcadas. Consulta `sales where date ==` (sin índice compuesto, máx. 100; una lectura por venta del día). El barbero no la ve: las reglas solo dejan listar al dueño, y él sigue deshaciendo su venta en 15 min desde el aviso. Tests de dominio, datos, ViewModel, reglas y flujo 09 de Maestro.
- [x] BR-4. Marca en negro y oro: poste dorado sobre obsidiana en el ícono, splash del sistema (Android 12+, sin el blanco por defecto), splash de la app e inicio de sesión ("THE ROOM · BARBERÍA" en oro).
- [x] BR-5 (16 dic, falta subirlo Carlos). Ícono 512 y gráfico destacado 1024×500 en negro y oro, generados del ícono real de la app con las fuentes de la app: `python3 scripts/play_assets.py` → `../diseno/play/negro-oro/`.
- [x] BR-5-b (16 dic). Capturas de Play: `scripts/capturas-play.sh` siembra una barbería de demostración (`e2e/capturas/seed.mjs`: «The Room Barbería», 3 barberos, agenda, ventas del mes, cliente con 7 visitas; nada de personas reales), corre `e2e/capturas/{cliente,dueno}.yaml` con Maestro con la barra de estado en modo demostración y enmarca cada captura en 1080 × 1920 con su texto (`play_assets.py --capturas`) → `../diseno/play/negro-oro/capturas/`. Nota: la app escribe los estilos por su nombre («Mid Fade»), no por id.
- [x] PLN-5 (16 dic). `web/planes.html` copiada al sitio de Ordo como `barberia/planes.html` y enlazada desde la sección 16 de los términos (commit 3bf3cfcf en `pos-farmacia`, sin publicar).
- [x] PLAY-2 (16 dic). [PUBLICAR_PASO_A_PASO.md](PUBLICAR_PASO_A_PASO.md): todo lo de Carlos en orden, con las respuestas de Play Console (clasificación IARC, acceso a la app para el revisor, público objetivo) y el mensaje para juntar a los 12 testers. Hueco encontrado: Play pide **cuentas de prueba en producción para el revisor** (dueño y cliente); queda en el paso 7.
- [x] MON-1 (17 dic). Coma de miles en todos los montos («$56,900», «$1,234,567.80»; negativos «-$1,200.50»): `Money.label` es el único formato de dinero de la app (`MoneyLabelTest`). Lo vio Carlos en las capturas de Ventas.
- [x] CUT-2 (17 dic). Foto de referencia del corte, **solo en el teléfono** (sin Storage). En la tarjeta de la cita (Inicio y Mis citas) «📷 Agregar foto del corte que quieres» → «Tomar foto» (cámara del sistema con `TakePicture`, sin permiso de cámara) o «Elegir de la galería» (selector de fotos del sistema, sin permisos). Se ve en miniatura, se toca para verla en grande y se quita.
  - Dominio: `CutPhotoStore`, `CutPhotosUseCase` (al cargar las citas borra las fotos de citas terminadas o canceladas; las que no vienen en la lista no se tocan), `AttachCutPhotoUseCase`, `RemoveCutPhotoUseCase`; `EraseUserDataUseCase` borra todas las de la cuenta.
  - Datos: `CutPhotoFiles` (`files/cut_photos/<uid>/<cita>.jpg`, ids validados para que no salgan de la carpeta, escritura con temporal) y `AndroidCutPhotoStore` (endereza con EXIF, achica a 1600 px, JPEG 85).
  - Encontrado al probar en el emulador: con `inJustDecodeBounds`, `decodeStream` siempre devuelve null y se tomaba como «no se pudo abrir»; lo cubre `AndroidCutPhotoStoreTest` (Robolectric con gráficos nativos).
  - Probado en el emulador: galería, cámara, verla en grande, quitarla y que siga al cerrar la app.
- [ ] CUT-2-b (P3). Si se pasa a Blaze: subir la foto para que el barbero la vea antes de la cita (Storage).
- [x] ST-1. "Estilos" en vez de "íconos": los 16 cortes más pedidos (8 barbas en servicios de barba) a la vista dentro del servicio, un toque para agregar; "Ver todos los cortes" abre la galería con "Más pedidos" primero. El orden de elección es el que ve el cliente (los mejores primero).

- [x] CAT-1. Catálogo › Barberos en tarjetas: inicial, nombre, estado del horario (o «Desactivado») y el interruptor arriba; días libres como fichas con ✕; Horario, + Día libre e Invitar en dorado a todo el ancho; «Quitar acceso» discreto abajo. Antes, tres controles a la derecha dejaban el texto en una columna que se partía palabra por palabra (visto en un Samsung A33). Test de Robolectric a 360 dp.

- [x] TXT-1. Tarjeta del barbero que se explica sola: «⚠ Falta su horario: toca «Horario»…», título «Días libres (toca la ✕…)» y fichas «Libre jue 10 dic», «Darle la app» (antes «Invitar») con una línea de para qué sirve, y «Activo / Apagado» bajo el interruptor.
- [x] HOR-1. Horario del barbero: fichas Lun…Dom y un solo «Entra / Sale» para todos los días (el día que se prende toma el horario de los demás). «Horario distinto por día» muestra una línea por día. Antes cada día sumaba dos campos y un botón y el diálogo crecía sin fin.
- [x] HOME-1. Tarjetas del inicio rellenas, con borde dorado y flecha «›» para que se note que abren otra pantalla; el título puede usar dos renglones.
- [x] NAV-1. Transición entre pantallas: deslizar 260 ms en vez del fundido de 700 ms (al volver al inicio se encimaban las dos pantallas).

### Analytics y Crashlytics (diciembre 2026)
- [x] AN-1. Firebase Analytics (solo release; en debug/QA a logcat): pantallas vistas con nombre corto y sin argumentos, y eventos `booking_created`, `walkin_created`, `appointment_completed` (valor en MXN) y `appointment_no_show`. Sin datos personales en eventos. Sin ID de publicidad: se quitan `AD_ID` y `ACCESS_ADSERVICES_*` del manifiesto. `google_app_id` sale de `firebase.properties` (`resValue`).
- [x] CR-1. Crashlytics ya reportaba cierres y errores no fatales de pantallas; ahora cada reporte lleva el uid, el rol y la barbería (nunca correo ni teléfono) y un rastro de pantallas.
- [x] AN-3. **Bug de AN-1 (encontrado con `assembleQa`)**: con el recurso `google_app_id`, `FirebaseInitProvider` creaba la app por defecto desde recursos sin `project_id` ni `google_api_key` y Firestore tronaba al abrir (release incluido). Ahora `release` y `qa` declaran los tres recursos juntos. Lección: todo cambio de Firebase/manifiesto se prueba en `assembleQa` antes de publicar.
- [x] UI-3. Diálogos con contexto (propuesta en Claude Design): ícono en medallón dorado (rojo si borra) junto al título, `BarberDialogContext` (bloque de fecha + la cita) al cancelar, `BarberReceipt` (desglose y total grande) al agregar productos, código de invitación en recuadro dorado que se copia al tocar. Íconos en todos los formularios del catálogo y del panel del vendedor.
- [x] ST-2. Un servicio de corte solo ve estilos de corte; uno de barba solo barbas (bigote primero si lo dice); un combo ("Corte y barba") ve ambos, cortes primero.
- [x] SVC-1. La lista de sugerencias trae un solo «Corte» (antes «Corte clásico» y «Degradado (fade)»): el fade, taper, etc. son sus estilos. Los servicios ya creados no se tocan.
- [x] CB-1. En «Corte y barba» el cliente elige primero el corte y, ya elegido, aparece «¿Y la barba?». Se guarda como un estilo «Mid Fade + Full Beard» (`ComboStyle`); la reserva valida cada parte y la regla del estilo en la cita sube de 24 a 51 caracteres. Reglas publicadas en prod el 9 dic (junto con OWN-1).
- [x] SWP-1. Los diálogos grandes (`BarberFormDialog`) se cierran deslizándolos hacia abajo, con manija arriba; el contenido se desplaza primero y solo ya arriba del todo el gesto baja el diálogo.
- [x] COM-1. «Hora de comida» en el horario de cada barbero: interruptor y rango («Sale a comer» / «Regresa»), igual para todos los días que trabaja. Se guarda como turno partido (`LunchBreak`), así el cálculo de horarios ya no ofrece citas en ese hueco; al reabrir se reconoce si todos los días tienen el mismo hueco. Las citas ya apartadas en esa hora no se tocan.
- [x] MC-1. «Mis citas» del cliente rediseñada: cada cita que viene es una tarjeta como la del inicio (estado: Reservada / Confirma que vas / ✓ Confirmada / Por aprobar, cuánto falta, día y hora grandes, corte con dibujo, total, confirmar, en camino, cambiar y cancelar); antes de las 24 h dice desde cuándo podrá confirmar; las que ya pasaron y la barbería no marca van abajo en gris («Ya pasaron»). Antes era una lista plana con las pasadas mezcladas.
- [x] MC-2. Inicio del cliente con todas sus citas: debajo de la próxima, «También tienes» con un renglón por cada otra cita activa (día, hora, servicio, barbero y estado); tocarla lleva a «Mis citas». Se quitó el aviso «Tienes N citas más» de hasta abajo.
- [x] ETA-2. «¿En cuánto llegas?», «Voy en camino» y «Llego tarde» aparecen solo cuando el cliente ya confirmó que va (antes se ofrecían aunque no hubiera confirmado). Las reglas no cambian.
- [x] HC-1. Inicio del cliente (propuesta B): encabezado sin la pastilla «Cliente» y con la dirección; la próxima cita compacta (servicio, barbero, duración y precio en una línea, sin fila de total), con lo urgente como botón principal (confirmar / voy en camino) y abajo «Cómo llegar» y «Cambiar o cancelar» (abre «Mis citas»); con cita, «Reservar otra» y «Lo de siempre» en una fila (sin cita sigue el botón grande); sellos de más de 8 visitas como barra visible; se quitó la tarjeta de dirección. Maestro 03 y 05 ajustados.
- [x] PROX-1. Inicio del personal: bajo la siguiente cita, «Después» con hasta 4 citas más por atender hoy (hora, cliente, servicio · barbero, precio) y «+ N más en la agenda». `TodayOverview.upcoming` (reservadas y por aprobar que no han terminado, en orden).
- [x] CLI-1. El badge de «Mis clientes» contaba las citas por atender hoy, pero la pantalla solo mostraba fichas de clientes ya atendidos («Aún no hay clientes atendidos»). Ahora arriba sale «Por atender hoy (N)» con hora, nombre, servicio y barbero; tocar abre la agenda.
- [x] DS-1. Sistema de diseño nuevo (lienzo «Sistema de diseño», 12 dic) y modularizado en 3 módulos: `:core:designsystem:theme` (14 colores con nombre por tema en `BarberTokens`, esquema de Material armado con ellos, radios 12/14/20/píldora y espacios), `:core:designsystem:components` (piezas; `api(theme)`) y `:core:designsystem:icons` (íconos de cortes y barbas, generados; solo los usan las features que los muestran). Los 6 temas son los del lienzo y reusan las claves guardadas en Firestore (sin migrar datos ni publicar reglas): OBSIDIAN→Obsidiana y oro, POLE_CLASSIC→Poste clásico, WINE→Rojo navaja, BRITISH_GREEN→Petróleo y madera, POLE_NIGHT→Azul noche, WHISKY→Concreto y nogal; el selector los muestra en el orden del lienzo. Piezas nuevas: `BarberStatus` (Estado), `BarberAvatar`, `BarberAppointmentRow` (FilaCita), `BarberMetricCard` y `BarberProgress`; botones en píldora de 48 dp, peligro relleno, chip de 44 dp con segunda línea, diálogo y hoja con radio 20 y línea, barra inferior del lienzo, ruedas con borde del acento, mosaico de cortes y «Deshacer» invertido. Se quedan Manrope y Syne. Hueco cerrado: el rojo de Rojo navaja (#E5484D) daba 4.35:1 sobre su tarjeta; se usa #E64F54 (4.55:1). Bordes de campos: la línea del lienzo no llega a 3:1, así que `outline` se acerca al texto 2 lo justo.
- [x] DS-1-b. Revisión de huecos de DS-1: (1) el acento de Rojo navaja como texto sobre tarjetas `surfaceVariant` y cajas del acento suave daba 4.10–4.32:1 → #E85E63 y `PaletteTest` ahora revisa esos pares en los 6 temas; (2) `BarberPill`, la fecha de `BarberDialogContext` y la pastilla de estado de la Agenda usaban el acento con transparencia (no se garantizaba el contraste) → acento suave con su texto y `BarberStatus`; (3) se borraron 18 colores viejos sin uso de `BarberColors` (queda solo el ámbar de avisos).
- [x] DS-2. Piezas que faltaban del lienzo: `BarberSegmented` (Segmento; ya en Registro y Completar perfil), `BarberAlert` (Aviso con ícono, detalle y botón; ya en «Hoy» para citas sin marcar y productos por acabarse, con «Surtir») y `BarberShiftBar` (BarraTurno: dos extremos cada 15 min y comida rayada; ya en el horario del barbero, modo «todos los días»). Todas en la galería y con tests (`Pieces2Test`, `ShiftBarTimeTest`).
- [x] DS-2-b. Huecos de DS-2: el Segmento elegido no se distinguía en los temas oscuros (ahora lleva borde del acento), la comida en la BarraTurno salía como un cuadro negro (ahora rayada), «24:30» se aceptaba como hora (`ShiftBarTimeTest`), un texto sin uso (`today_unmarked_body`) y la bitácora con «(este)» en vez del commit.
- [x] DS-3. Piezas en pantallas: Agenda con `BarberMetricCard` compacta (Citas / Cobrado / Por cobrar, ya con mayúscula porque ahora son título) y la lista de la tableta con `BarberAppointmentRow` (nuevo `selected`/`highlight`); el color por estado en un solo lugar (`statusTone`, `StatusToneTest`); `BarberAvatar` en la tarjeta del barbero y en Mis clientes. Maestro: `02_dueno_cobra` y `04_dueno_agenda` siguen el nuevo orden y mayúscula (sin correr: el seed borra los datos del emulador).
- [x] DS-3-b. Huecos de DS-3 y lo que faltaba: la BarraTurno decía «Sale 00:00» al cerrar a medianoche y repetía las horas que ya están en los campos (`showTimes`); perdía el dedo al arrastrar si la entrada era antes de las 6:00 porque su inicio cambiaba a media arrastrada (`shiftBarStart` solo baja; `ShiftBarTimeTest`); ahora pinta la comida y también va en el modo «por día». El historial de «Hoy» (tarjeta y hoja) es de `BarberAppointmentRow` con lo cobrado en verde, y las dos hojas que quedaban de Material (historial y código para compartir) son `BarberSheet`. Revisado en el emulador: clientes, barberos, horario y la lista de la tableta (densidad 200).
- [x] DS-3-c. (13 dic: `02_dueno_cobra` y `04_dueno_agenda` pasan en la corrida completa de Maestro.) Quedan: los mosaicos de «Hoy» (`BarberTile`) se dejan como están porque navegan (la métrica del lienzo no se toca); correr `scripts/e2e.sh` (`02_dueno_cobra`, `04_dueno_agenda`) cuando se pueda resembrar el emulador. Visto de paso: el aviso de citas sin marcar tarda ~15 s en salir al abrir en frío en el emulador (listener de Firestore); revisar si pasa en el teléfono.
- [x] NAV-3. Barra de abajo del dueño como en el lienzo: Hoy · Agenda · Catálogo · Clientes · Más (`homeTabs`, `tabLabel`, `HomeTabsTest`). Agenda y Clientes son pestañas sin flecha (`onBack` opcional en `BarberTopBar`, `AgendaRoute` y `ClientsRoute`; siguen existiendo sueltas para avisos y Clientes→Agenda). «Revisar» y los mosaicos de Hoy cambian de pestaña; tocar Agenda abajo vuelve a hoy (`openToday`). «Más» = Ajustes con una sección «Negocio» (Ventas del mes, Inventario) arriba. Íconos `MoreHoriz` y `Group` (trazo de Material). Maestro: `01` usa «Catálogo», `07` usa «Más», `06` revisa que el barbero no vea las del dueño (sin correr).
- [x] NAV-3-b. Huecos de NAV-3: tras «Revisar», el mosaico «Agenda» y «Clientes → agenda» reabrían el día de la cita vieja (ahora todo camino sin día abre hoy: `openTab` limpia `agendaAt`); el índice de la pestaña ya no se corrige escribiendo estado al dibujar; `HomeRoute` ya no recibe `onOpenAgenda`/`onOpenAgendaAt` (sin uso). Visto de paso: un ANR al arrancar el segundo emulador (CPU al 92 %, carga 11); no se repitió con los dos ya encendidos.
- [x] NAV-4. Barbero: Hoy · Mi agenda · Perfil (`homeTabs`, `tabLabel`, `HomeTabsTest`). «Mi agenda» es la misma pestaña de Agenda (el ViewModel ya filtra a sus citas); «Perfil» es su Ajustes con el ícono de persona. El título de la agenda sigue a la pestaña («Mi agenda», `title` en `AgendaScreen`, `AgendaScreenTest`) y «Cambiar de modo» dice «barbero / cliente» al barbero (antes decía «dueño / cliente»). Probado en el emulador del barbero con una invitación de prueba (luego «Quitar acceso» para dejar los datos como estaban). Maestro `06` revisa que no vea Catálogo ni Clientes (sin correr).
- [x] EMU-1. Emuladores lentos (perdían teclas, un ANR): dibujaban la pantalla con el CPU (SwiftShader), con 2 núcleos y siempre en frío. `test-emulator.sh` ahora usa `-gpu host`, `-cores 4` y arranque rápido (variables `EMU_GPU`, `EMU_CORES`, `EMU_SNAPSHOT` para volver a lo de antes). El CI no cambia (usa sus propias opciones).
- [x] NAV-5. Cliente: Inicio · Reservar · Mis citas · Premios · Perfil (`ClientTab`, `clientTabLabel`, `ClientTabsTest`). «Reservar» no es pestaña: abre el flujo de reserva que ya existía (`onBook`), con su flecha; al volver, la barra sigue donde estaba (con penalización vigente lleva a Inicio, donde está el aviso, U10). «Premios» (`RewardsTab`, lienzo `ClientePremios`): premio y sellos en un renglón (barra `BarberProgress` si la meta pasa de 12), cuánto falta, Visitas · Canjeados · Por pedir (`BarberMetricCard`), sellos extra por invitar y «Recomienda y gana sellos» con el enlace de REF-1. Sale de la misma ficha que la tarjeta de Inicio (`LoyaltyViewModel`, ahora con el reductor puro `LoyaltyState.reduce`, `LoyaltyReducerTest`): **sin lecturas nuevas** de Firestore. «Perfil» = Ajustes del cliente con ícono de persona. Maestro: `08` usa «Perfil», `05` revisa Premios (sin correr). Probado en el emulador del cliente.
- [x] NAV-5-b. Huecos de NAV-5, resueltos: (1) «Tus sellos» y «N amigos ya vinieron» en Premios: `GetMyStampsUseCase` (`StampHistoryTest`) junta las últimas 10 visitas atendidas (`pastVisits`: clientUid + status COMPLETED + date desc, índice compuesto nuevo) y las invitaciones del cliente (`myReferrals`: `by == uid`; regla nueva: quien invita lista solo las suyas, `referrals.rules.test.js`). Se piden **una vez**, al abrir Premios y solo si hay premios (`LoyaltyIntent.LoadHistory`, `LoyaltyViewModelTest`): ≤ 10 + ≤ 20 lecturas. Los amigos salen sin nombre (su ficha no es del cliente). (2) La barra de sellos de metas largas (Inicio y vista previa del dueño) es `BarberProgress`: en 0 también se ve. (3) Si el dueño apaga los premios no hay pestaña Premios (`clientTabs`, `ClientTabsTest`); si estaba abierta, se ve Inicio. Probado en el emulador con una visita y un invitado temporales (borrados después). Reglas e índice publicados en prod (`barberiashop-5c9da`) el 12 dic, con el sí de Carlos (el emulador no exige índices; en prod sin él «Tus sellos» fallaría).
- [x] CITA-1 (12 dic, a pedido de Carlos tras probar en su teléfono). (1) CNT-1: el contador ya no redondea hacia arriba (9:11 → 10:30 decía «En 2 h»): con menos de 3 h dice «En 1 h 19 min» y después la hora más cercana (`DayPartsTest`; también en Hoy del personal). (2) ICO-1: la tarjeta de la cita lleva el dibujo del corte aunque no haya elegido estilo: el del servicio o el primero de su familia («Corte clásico» → clásicos); mascarilla o tinte, sin dibujo (`CutIconTest`). (3) CONF-1: «Confirmo que voy» se abre **3 h antes** (antes 24 h) en la app y en las reglas (`ConfirmAttendanceTest`, `agenda.rules.test.js`). CONF-2: ya confirmada, no se ofrece «Cambiar»: solo «Ya no puedo ir» (cancelar, hasta 2 h antes) (`HomeNextCardTest`). (4) CONF-3: el barbero ve en Hoy «N citas sin confirmar» de las que empiezan en menos de 1 h (sin cancelar sola) (`UnconfirmedSoonTest`). (5) LATE-1: «¿Vas tarde? +10 / +20 min» de 90 min antes a 15 después; solo sube; el barbero ve «Llega N min tarde» en la agenda y en Hoy. Campo `late {at, minutes}`; regla `announcesLate` al final del `allow update` (en medio pasaba el tope de 1000 expresiones al cancelar) (`LateNoticeTest`, `agenda.rules.test.js`). (6) NOTE-1: nota opcional para el barbero al reservar: chips «Voy con prisa / Traigo foto del corte / Es mi primera vez» y texto corto (≤ 80); se ve en la agenda y en Hoy (`BookingUseCasesTest`, `license.rules.test.js`). (7) MAX-1: el dueño decide cuántas citas activas puede tener cada cliente (1–5, 2 si no lo cambia) en Ajustes › Citas por cliente; campo `maxActive` del tenant (las reglas validan el rango; el conteo sigue en la app) (`ShopBookingLimitTest`, `theme.rules.test.js`). Probado en los emuladores cliente y dueño. Reglas publicadas en prod (`barberiashop-5c9da`) el 12 dic, con el sí de Carlos.
- [x] CITA-1-b (12 dic). (1) Con su «Voy en camino» la tarjeta calcula si llega tarde (más de 5 min) y resalta «+10» o «+20» con «Según tu aviso, llegas tarde» (`Appointment.suggestedLate`, `LateNoticeTest`). (2) La nota para el barbero pasó a la barra de abajo («📝 Agregar nota para el barbero»), siempre a la vista; abre un diálogo con los atajos y el campo. (3) MOD-1: atajos de hora bajo las ruedas (Desde 9:00/10:00, Hasta 19:00/20:00, comida 14–16 h) (`QuickPickTest`).
- [x] E2E-1 (12 dic). Los 12 flujos de Maestro en verde tras resembrar. Ajustes solo de los flujos (la app estaba bien): 01 baja hasta la fila de cortes y verifica «Cortes Fade · 2»; 05 espera «1 de 10» (la visita que cobra 02) y «Tus sellos»; 06 baja hasta «Mis barberos»; 09 verifica que la segunda venta sigue («Deshacer venta», «De mostrador · 1 venta»).
- [x] FOL-1 (12 dic). Seguimiento al abrir la app del personal: la cita de hoy más vieja que ya empezó y nadie marcó abre un aviso. En su horario: «¿Ya llegó Ana?» → «Sí, ya está aquí» (no pregunta hasta que termine), «Sí, atendido · $150», «No vino» (desde los 10 min) o «Luego» (20 min). Al terminar: «¿Atendiste a Ana?». Dice cuántas faltan. El dueño ve todas; el barbero, las suyas (`TodayTest`, `FollowUpDialogTest`).
- [x] AG-6 (12 dic). Agenda: lo libre va arriba en «Libre · caben N cortes más» (con el servicio más corto; de todos los barberos o del filtrado) y, con un barbero a la vista, cada hueco dice «caben N cortes» con «+ Agendar». Las hechas se tiñen de verde muy suave y las que no vinieron de rojo muy suave. La propina pasó a un «+$» pequeño y apagado (`AgendaTest`, `AgendaScreenTest`).
- [x] AG-7 (12 dic). «+ Producto» en la cita dice «Cera · $120 · quedan 5» si el dueño controla las piezas (mostrador ya lo hacía) (`AgendaTest`).
- [x] FOL-2 (12 dic). Seguimiento después de contestar: (1) a un cliente **sin app** (el único del que hay teléfono) se le ofrece WhatsApp con el mensaje listo: «¡Gracias por venir…!» si se atendió, «…¿Quieres que te apartemos otra hora?» si no vino. (2) Cierre del día en Hoy: «Ya no hay citas pendientes hoy · 3 atendidas · 1 no vinieron · $450 cobrado» (`TodayTest`, `FollowUpDialogTest`).
- [x] RATE-1 (12 dic). Calificación del cliente: en su inicio, «¿Cómo te fue con Luis?» con 5 estrellas de un toque (o «Ahora no»), para su último corte atendido de los últimos 7 días; 1 lectura solo si hay qué preguntar y no se vuelve a preguntar (se guarda en el teléfono). El personal ve «★ 5» en la agenda. Regla `ratesVisit` (al final de la cadena, con guardia barata): solo el cliente, solo atendida, una vez, 1–5 enteras, `at` del servidor, hasta 7 días (`VisitRatingTest`, `BookingDataTest`, `BookingPresentationTest`, `RateVisitCardTest`, `agenda.rules.test.js`). Regla publicada en prod el 12 dic.
- [x] RATE-2. En Ventas, «Calificaciones»: cada barbero activo con «★ 4.5 · 12 calificaciones» o «Sin calificaciones», de siempre (no del mes). Una consulta de promedio por barbero (`GetBarberRatingsUseCase`; 1 lectura por cada 1000 citas calificadas) al abrir Ventas, no por mes. Índice `barberId + rating.stars` publicado en prod; las reglas ya lo permitían (test `ratings.rules.test.js`). Visto en emulador.
- [x] NEWS-1. Noticias del CEO con campanita: en el panel del proveedor, «Noticias» escribe título y texto y elige Clientes, Dueños o ambos; se ven en la campanita del inicio (dueño: las de dueños; cliente y barbero: las de clientes) con el número de no vistas, y se pueden borrar. Un documento por público (`news/clients`, `news/owners`, últimas 20): 1 lectura y caché; lo visto se guarda en el teléfono. Reglas: solo el CEO escribe, cualquiera con sesión lee (`news.rules.test.js`), publicadas en prod. No es notificación push (Spark). Probado en emulador (cliente y dueño).
- [x] NEWS-2. Aviso al teléfono por FCM (gratis en Spark, sin servidor): el teléfono sigue el tema de su público (`news_owners` el dueño; `news_clients` cliente y barbero; ninguno sin sesión) y el CEO manda el aviso desde la consola de Firebase → Messaging → tema. Con la app abierta lo dibuja `NewsMessagingService` (canal «Noticias»); cerrada, el sistema. En debug/QA (proyecto demo) FCM queda apagado. Falta verlo llegar en un teléfono con el build de release (en emulador no hay FCM).
- [x] NEWS-3. «Mandar noticia» también llega como aviso sin pasar por la consola: el teléfono revisa `news/{público}` cada 4 h (WorkManager, 1 lectura por revisión → 6 al día) y avisa lo que llegó después del último aviso y que no vio en la campanita; la primera vez solo marca desde cuándo. Se arranca/detiene con la sesión. Probado en emulador: noticia solo a dueños → aviso «Promo de diciembre» en el dueño y nada en el cliente. Al instante sigue siendo por la consola de Firebase (NEWS-2); si se mandan las dos, el teléfono puede avisar dos veces.
- [x] GAME-1. Memorama de cortes para el cliente (módulo `feature:game`, sin Firebase: 0 lecturas). Fácil 3×4, Normal 4×4 y Difícil 4×5 con los íconos de cortes y barbas; Fácil y Normal nunca traen dos parecidos (una carta por categoría), Difícil sí. Movimientos, tiempo (se pausa al salir de la app), 1–3 estrellas y récord por nivel en DataStore. Entradas: Perfil → «Jugar memorama» (también en la pantalla de unirse) y, el día de su cita, «¿Esperando tu turno? Juega memorama» debajo de la cita. Cartas de 64 dp o más, anunciadas («Carta 3, boca abajo»). En debug/QA el reparto es fijo (semilla 7) para Maestro: flujo `14_cliente_memorama`. Probado en emulador.
- [ ] GAME-1-b. «¿Te gustó el Low Fade? Resérvalo» al final del memorama: por defecto no (decisión de Carlos, JUEGO.md).
- [ ] CITA-1-c. Pantalla propia «Cambiar tu cita» con «Mejor cancelar» (hoy reusa el flujo de reservar). Solo si Carlos la quiere.
- [x] MOD-1 (12 dic). Revisados los 12 modales/pantallas del canvas contra la app: ya existían (con otro texto) agendar cliente, canjear premio, acciones de la cita (aprobar, atendida/no vino, se atrasa, pasar a otro barbero, extras, propina), quitar acceso, borrar cuenta (casilla + contraseña), quitar penalización, salir de la barbería (no deja con citas activas), suspender licencia, deshacer, unir visitas sin app, sumar inventario, campo de hora y cambiar cita. Faltaban y se hicieron: (1) ETA-1 «¿En cuánto llegas? 5 / 10 / 15 / 20 min» con un toque, **sin GPS y aunque la barbería no tenga mapa** (antes sin coordenadas no había «Voy en camino»); con mapa sigue «Calcularlo con mi ubicación». `onTheWay.distanceKm` ahora es opcional (regla y dominio) (`OnTheWayTest`, `agenda.rules.test.js`, `BookingPresentationTest`). (2) CAL-1 «Agregar a mi calendario» al reservar (no en solicitudes): abre el calendario del teléfono con servicio, barbería, barbero, hora y dirección; sin permisos (`BookedDialogTest`). Pendiente de diseño fino: atajos en el campo de hora y la pantalla dedicada «Cambiar tu cita» con «Mejor cancelar» (hoy es el mismo flujo de reservar). Regla de ETA-1 publicada en prod el 12 dic, con el sí de Carlos.
- [x] NOC-1. «Agendar cliente» abre en el siguiente día que trabaja si hoy ya no cabe el servicio (el elegido o el más corto) en el turno de nadie (p. ej. a las 23:30). `Barber.hasTimeLeft`. «Hoy» se puede seguir tocando.
- [x] SOP-1. «Hablar con soporte» sin `config/vendor` publicado ya no dice «revisa tu conexión»: dice que soporte aún no publica su WhatsApp. Para que redirija, el CEO lo pone en Panel del proveedor › Contacto.
- [x] BIO-1. Bloqueo con huella, cara o PIN del teléfono (androidx.biometric 1.4.0): interruptor «Bloquear con huella» en Ajustes de dueño, barbero y cliente (guardado por perfil en el teléfono, sin contraseñas). Se bloquea al abrir la app con sesión guardada y al volver tras 1 min en segundo plano; quien acaba de iniciar sesión no; si el teléfono ya no tiene bloqueo se apaga solo. Solo aparece si el teléfono tiene huella o PIN.
- [x] BIO-1b. La app ofrece la huella al entrar («¿Proteger la app con tu huella?» · Activar / Ahora no), una sola vez por perfil; si dice que no o la cambia en Ajustes ya no pregunta. Solo si el teléfono tiene huella o PIN.
- [x] NET-1. Sin red ya no se espera 30 s: lo que solo hace el servidor (Auth y transacciones de citas/catálogo) falla al instante si el teléfono no tiene red (`NetworkStatus`, ConnectivityManager) y su tope baja a 12 s. En el inicio de sesión: «Olvidé mi contraseña» muestra «Enviando correo…» con ruedita y el error sale en un modal («No se pudo completar» · Entendido). Contra el emulador por `adb reverse` (localhost) no se revisa la red.
- [x] LOAD-1. Loader de la marca (`BarberLoader`: el poste con las franjas subiendo, en los colores de cada barbería) en los botones que cargan y `BarberLoadingOverlay` «Guardando…» que tapa el formulario (`BarberFormDialog(saving = …)`, en todos los diálogos del catálogo). El error del catálogo ya no es un aviso abajo tapado por el formulario: sale en `BarberErrorDialog` encima de todo (igual que en el inicio de sesión).
- [x] KB-1. Tocar fuera de un campo oculta el teclado (`Modifier.hideKeyboardOnTapOutside()` en la raíz de la app, los diálogos de formulario y las hojas). El foco pasa al contenedor: con `clearFocus` Android a veces se lo regresaba al campo.
- [x] NET-2. El error de las 16 pantallas que lo avisaban en línea (registro, Google, verificar correo, modo, acceso del personal, borrar cuenta, reservar, inicio del cliente, agenda, agendar cliente, clientes, colores, compartir código, ventas, contacto del proveedor) sale en `BarberFailureDialog` (modal, «Entendido»; vuelve a salir si se repite tras limpiarse). Loader `saving` en ventas de mostrador, recorrer citas, suspender/activar licencia, y `BarberLoadingDialog` «Cancelando tu cita…». 7 botones con nombre completo de Material pasaron a los de un toque (TAP-1).
- [x] NAV-2. «Mis servicios» de la barra se abre dentro del inicio (`CatalogRoute(onBack = null)`, sin flecha): la barra de abajo ya no desaparece. «Atrás» en otra pestaña regresa a Hoy. Las tarjetas del inicio (Mis barberos, primeros pasos) siguen abriendo la pantalla con flecha.
- [x] SES-1. Sesión que ya no sirve (cuenta borrada o deshabilitada, contraseña cambiada en otro teléfono; en pruebas, el emulador re-sembrado): al abrir la app y cada vez que Firestore niega algo, `SessionExpiry` pide a Auth un token nuevo (`FirebaseSessionValidity`, `isDeadSession`); si Auth lo rechaza, cierra la sesión y el inicio de sesión muestra «Tu sesión expiró». Sin red no se toca nada. Costo: una llamada a Auth al abrir, sin lecturas de Firestore.
- [x] LOC-2. «Usar mi ubicación» tardaba (solo esperaba al GPS, hasta 15 s) y la dirección guardada no salía en «Hoy» hasta reabrir la app. Ahora un punto de hace menos de 2 min sirve al instante y si no se pregunta a la vez a fused, red y GPS; «Buscando…» sigue hasta tener la dirección. `observeBarbershop` avisa a «Hoy» cuando la app cambia la barbería (sin lecturas de más: relee de la caché recién invalidada).
- [x] SVC-2. Al agregar servicios de «¿Qué ofreces?» se abre cada uno (Servicio 1 de N) para poner precio, duración y cortes; cancelar pasa al siguiente. Los precios de la lista dicen «sugerido».
- [x] CB-2. «Corte y barba» trae los cortes que ya ofrecen los servicios de solo corte y solo pide las barbas; sin cortes elegidos todavía, pide los dos.
- [x] BACK-1. Gesto de regresar «predictivo»: `enableOnBackInvokedCallback` y, en las pestañas de Inicio, la vista se corre y se encoge siguiendo el dedo antes de volver a «Hoy».
- [x] DEL-1. «Eliminar mi cuenta» pasa al fondo de Ajustes en «Zona de peligro» (texto rojo con aviso), lejos de «Cerrar sesión». Sigue dentro de la app (Google Play).
- [x] SOP-2. «Hablar con soporte» abre WhatsApp (wa.me) al número de soporte si `config/vendor` no tiene uno publicado; también como fila en Ajustes de la barbería. Sin precios ni datos de pago (PLN-2).
- [x] RW-3. «Premios por visitas» rediseñado: vista previa con los sellos como los ve el cliente, meta en grande, premios comunes a un toque y secciones.
- [x] REM-2. Cerrar sesión no borra la cuenta, pero olvidaba todo. Ahora el inicio de sesión trae escrito el último correo (solo el correo, en preferencias privadas; se olvida al eliminar la cuenta) y usa el administrador de contraseñas de Google (Credential Manager): al entrar ofrece guardarla y al volver la llena con la huella y entra solo. La app nunca guarda la contraseña.
- [x] MODE-1. El dueño (o barbero) que entra como cliente ya puede regresar: flecha en «Encuentra tu barbería» y «Cambiar de modo» en Ajustes, sin cerrar sesión (`ChangeModeUseCase` olvida el modo y vuelve a «¿Cómo quieres entrar?»).
- [x] PEND-1. Citas de días pasados que nadie marcó: antes se quedaban «agendadas» sin aviso. «Hoy» del dueño muestra cuántas son (últimos 30 días, un listener con índice status+date, máx. 30) y «Revisar» abre la agenda en el día de la más vieja.
- [x] STY-1. Mascarilla, tinte, cejas, afeitado, diseño… ya no llevan cortes: el formulario no muestra estilos, al guardar se quitan y el cliente no elige estilo (salvo que el nombre diga «corte»).
- [x] MARK-1. «Marcar todos los de …» en cada categoría de cortes (vuelve a tocar para quitarlos; respeta el tope de 60).
- [x] LOC-3. Si el dueño escribe otra dirección después de «Usar mi ubicación», se quita el punto y el mapa busca lo escrito (antes llevaba a donde estaba el teléfono).
- [x] INV-1. Inventario de productos: un documento `tenants/{t}/inventory/stock` (`stock` por producto, `tracked` lo que el dueño cuenta). Se descuenta en la misma escritura al vender en mostrador y al marcar «Atendida» una cita con productos (por nombre en el catálogo); deshacer regresa las piezas. Pantalla «Inventario» (desde Ventas y desde el aviso de «Hoy»): contar piezas, «Llegó mercancía» (+6/+12/+24, con increment), corregir y dejar de contar. «Quedan N» al vender; aviso en «Hoy» con 3 piezas o menos. Reglas: el personal lee y cambia solo `stock`; el dueño también `tracked`.
- [x] INV-1-b. Reglas de INV-1 publicadas en producción (11 dic).
- [x] SWP-1. Servicios, extras y barberos: deslizar la fila a la izquierda la apaga y baja a «Ver apagados (N)» (plegado), con «Deshacer» abajo; ahí deslizar la enciende. No se borra nada. El lugar del dueño no se desliza.
- [x] HORA-1. Elegir hora (horarios, comida, cierres): la hora en fichas 00–23 y los minutos (:00 :15 :30 :45) guardan y cierran; «Otro minuto» abre el reloj para los de 5 en 5. Antes eran 4 toques y atinarle al reloj.
- [x] HORA-2. La hora ahora se elige con dos ruedas (hora y minutos de 5 en 5) que se abren ahí mismo bajo el campo, sin ventana: girar o tocar guarda. Reemplaza las fichas de HORA-1 (Carlos eligió la opción C).
- [x] HORA-12. Horas a 12 horas con a.m./p.m. en toda la app («5:30 p.m.»): citas, agenda, recordatorios, ventas, horarios y la barra del turno. El selector de hora tiene tres ruedas (1–12, minutos, a.m./p.m.). Lo que se guarda y lo que leen los formularios sigue en 24 h (`TimeRange.hhmm`); `TimeRange.label` / `clock12` son solo para mostrar. Los flujos de Maestro se ajustaron pero no se han corrido.
- [x] ZONA-1. Se quitó la opción «Zona horaria» de los ajustes del dueño: toda barbería nace en hora del centro (`America/Mexico_City`, la de Guadalajara/CDMX) y ya no se cambia. Se borraron `ShopZoneCard`/`ShopZoneViewModel`, `ChangeShopZoneUseCase`, `updateZone`/`updateTimezone` y el error `InvalidZone`; las reglas ya no dejan tocar `timezone`. Las barberías existentes conservan su zona. De paso: tres frases que terminaban en hora («a.m..») se reescribieron.
- [x] HOY-1. En «Hoy», la hoja del horario lista cada barbero con su horario de hoy; tocarlo abre directo SU horario y al cerrar o guardar regresa a «Hoy» (antes mandaba a la lista de Barberos).
- [x] HOY-1-b. El horario del barbero ya no navega al catálogo y de regreso (dos animaciones, el catálogo cruzándose con «Hoy»: se sentía lento); ahora es una hoja encima de «Hoy».
- [x] SWP-2. El fondo rojo de «Apagar» se transparentaba detrás de las filas quietas; ahora solo aparece mientras se desliza.
- [x] PROX-1. Sin más citas hoy, «Hoy» dice el siguiente día con citas («Mañana: 3 citas · la primera a las 10:00»; tocarla abre la agenda en ese día). Además «Hoy» cambia de día solo a la medianoche (antes se quedaba en ayer hasta reabrir la app).
- [x] R3-TZ. No era la medianoche: el test usaba una fecha fija (1 ene 2027) como «fecha equivocada», y desde el 12 dic la cita de prueba (hoy + 20 días) caía justo ese día, así que la regla la aceptaba. Ahora es la fecha de la cita + 3 días.
- [x] MODE-2 (resuelto, ver 13 dic abajo). Dueño como cliente de su propia barbería: al unirse con su código salió «Sin conexión» (falla de red o tiempo de espera, no de permisos). Falta el log del teléfono para ver qué lectura falla. 12 dic: en el emulador (debug, mismas reglas) el dueño se une como cliente con su código sin error, así que la causa está en producción (red o App Check), no en el código ni en las reglas. Siguiente paso: repetirlo en el Samsung con `adb logcat` y una versión QA contra prod.
- [x] BIO-2. Entrar con huella después de cerrar sesión, todos los perfiles y opcional: se ofrece solo si esa cuenta tiene «Bloquear con huella» (BIO-1) y su correo es el último que entró. Contraseña: cifrada con una llave RSA del Keystore que pide huella fuerte para abrir y se invalida si se agrega otra huella. Google: huella y luego el inicio silencioso de la cuenta ya autorizada. `QuickSignIn` / `KeystoreQuickSignIn`. Probado en emulador con huella virtual (13 dic): entra con la huella registrada, otro dedo no entra, y si se agrega otra huella al teléfono el botón se quita y se avisa «Cambiaron las huellas de este teléfono…». Con huella disponible el login muestra solo «Entrar con huella»; correo, contraseña y Google quedan detrás de «Entrar con otra cuenta» (que empieza con el correo vacío). Falta probar Google en un teléfono real.
  13 dic, decidido por Carlos: sí, para **todos los perfiles** (dueño, barbero y cliente) y **opcional** (se ofrece, no se impone).
- [x] TAP-1. Un toque = una acción. MVI: un intent igual al que sigue en cola o corriendo se ignora (p. ej. el 2.º toque de «Olvidé mi contraseña» mientras se envía); los de +/−, día/mes siguiente y agregar estilo son `RepeatableIntent`. Botones: `core.designsystem.tap.{Button,OutlinedButton,TextButton,FilledTonalButton,ElevatedButton}` (mismos parámetros que Material) ignoran un 2.º toque en < 600 ms; también BarberButton, BarberDangerButton, renglones de Ajustes y Volver. Las pantallas nuevas deben importar los de `tap`, no los de `material3`.
- [x] PROX-2. De noche (sin citas por delante hoy), el inicio del personal podría mostrar las de mañana: necesita una segunda escucha (lecturas); solo si se pide. Probado en emulador (13 dic, forzando la tarea): dueño «Mañana: 2 citas · La primera: Rosa… a las 11:30 a.m.», cliente «Mañana tienes cita · Corte… a las 10:00 a.m.»; se vuelve a programar solo.
  ✅ 13 dic. Resumen a las **10 p.m.** (hora de la barbería). **Cliente:** al sincronizar sus citas se programa un aviso la noche anterior a cada día con citas («Mañana tienes cita · Corte con Luis a las 10:00 a.m.»); al disparar se vuelven a leer y, si ya no hay vigentes, no avisa. **Dueño:** un trabajo que corre cada noche, lee las citas de mañana de toda la barbería (1 consulta) y se reprograma («Mañana: 5 citas · La primera: Ana con Luis a las 10:00 a.m.»). Barberos no. `NightSummary`, `TomorrowSummaryUseCase`, `OwnerNightSummaryScheduler`. Sin probar en teléfono.
  13 dic, decidido por Carlos: sí, como **resumen de noche** con las citas de mañana (aviso local en el teléfono, sin push: Spark).
- [x] HR-1. Horario de atención = unión de los horarios de los barberos activos (sin pantalla aparte que se contradiga). Dueño, barbero y cliente ven "Abierto · cierra 20:00" / "Cerrado · abre mañana 10:00" y la semana completa al tocarlo; el dueño va directo a Barberos con "Cambiar horarios". Los primeros pasos llevan a Barberos. Sin lecturas extra (el catálogo ya se lee).
- [x] HOME-4. Encabezado del inicio (personal y cliente): barbería con su poste dorado y estado, saludo según la hora ("Buenas noches, Bruno") y fecha, en una tarjeta.
- [x] HOME-5. El nombre de la barbería ya no se corta con «…»: hasta dos renglones y letra que se ajusta (`HomeHeaderTest`).
- [x] NAV-1. Barra inferior con el nombre de cada pestaña siempre visible; la elegida en dorado (`NavBarTest`).
- [x] NS-1. Nivel de confianza del cliente (nuevo / cumplido / ha faltado) en la agenda y en Clientes; solo lo ve el personal, una lectura por cliente del día (`ClientTrustTest`, `AgendaTest`).
- [x] NS-2. Confirmar asistencia: el cliente toca «Confirmo que voy» en las 24 h previas (una vez, hora del servidor); la agenda muestra «✓ Confirmó» o «Sin confirmar». «Ya no puedo» = cancelar. Regla `confirmsAttendance` (desplegada a prod).
- [x] NS-3. Reserva con aprobación: si 1 de cada 5 citas fue falta, la cita nace PENDING (aparta el horario); su barbero o el dueño la aprueban o la rechazan antes de la hora; el cliente ve «Por aprobar» y puede retirarla hasta la hora. Las reglas lo exigen (`mustAsk`, misma lectura que la penalización). Desplegado a prod.
- [x] NS-4. «Voy en camino»: de 90 min antes a 15 min después, el cliente avisa una vez; el teléfono calcula la distancia a la barbería y guarda solo `onTheWay {at, etaMinutes, distanceKm}` (las reglas rechazan coordenadas). La agenda muestra «🚗 En camino · ~N min». Permiso de ubicación aproximada, solo al tocar. Nota para el formulario de Play en RELEASE.md. Desplegado a prod.
- [x] PL-1. (Reemplazado por PLN-2: ya no se muestra en la app.) "Ver planes y cómo pagar" en Tu plan: precios por plan (anual / de por vida), datos para transferir (banco, titular, CLABE que se copia) y WhatsApp con el mensaje del comprobante ya escrito. El vendedor captura banco, CLABE y precios en su panel (`config/vendor`, reglas + test).
- [x] NT-1. Avisos de citas nuevas al dueño (toda la barbería) y al barbero (las suyas): WorkManager cada 15 min consulta `createdAt >` la última revisión (1 lectura por revisión + las nuevas; máx. 20). Solo reservas de clientes con cuenta y futuras; nunca repite. Índice compuesto `barberId + createdAt`. Los clientes ya tenían recordatorio local 3 h antes (R1).
- [ ] NT-2. Push inmediato (FCM) necesita un servidor que lo mande: en Spark no hay Cloud Functions. Opciones: plan Blaze con una función `onCreate` (costo casi cero a este volumen) o un servicio externo. Mientras, NT-1 avisa con hasta ~15 min de retraso (más si Android ahorra batería) (P2).
- [x] EM-1. Correo con formato real (regex: usuario con puntos, dominio con TLD de 2+ letras); mismo mensaje con ejemplo.
- [x] EM-2. Correos temporales (mailinator, yopmail, 10minutemail, guerrillamail, temp-mail…, y sus subdominios) no se aceptan al registrarse.
- [x] EM-3. "¿Quisiste decir …@gmail.com?" cuando el dominio está a 1–2 letras de uno común (gmial, hotmial…).
- [x] EM-4. Cuentas falsas: el cliente reserva solo con el correo verificado (regla `isClientBooking` + test; Google ya viene verificado). En la app, sin verificar ve solo la tarjeta de verificar. Antes solo se exigía al dueño (A14).
- [x] PL-1b. La hoja de planes temblaba dentro de Ajustes (una hoja dentro de otra): ahora se muestra en la misma hoja con "← Tu plan".
- [x] PLN-1. Planes y precios (9-dic-2026): Básico 3, Pro 5 y **Equipo 10** barberos; vigencia de **1 mes**, 1 año o de por vida. Lista en `PlanPrices` (pesos, IVA incluido): Básico 249 / 1,990 / 4,990 · Pro 429 / 3,490 / 8,490 · Equipo 599 / 4,990 / 11,990. Fundador = 50 % del primer año. El panel del CEO propone el monto (editable) y suma los pagos de mes en «cobrado este mes». Reglas: `TEAM` con `maxBarbers == 10` y `term == 'MONTH'` en `licenseHistory` (tests).
- [x] PLN-2. Sin cobro en la app (política de pagos de Google Play): se quitó la hoja «Ver planes y cómo pagar» (precios, banco, CLABE y el WhatsApp del comprobante). «Tu plan» muestra solo el estado y «Hablar con soporte» (WhatsApp con un mensaje neutro). `config/vendor` guarda solo nombre y WhatsApp (las reglas rechazan banco, CLABE y precios). Los precios públicos van en `web/planes.html`; la app no enlaza a esa página. Sustituye a PL-1.
- [ ] PLN-3. Cobro con tarjeta (Mercado Pago, link o suscripción mensual) y activación automática por webhook: necesita Cloud Functions (Blaze). Siguiente fase (P2).
- [x] PLN-4. 3 días de gracia (9 dic): un plan pagado vencido pasa a `LicenseState.Grace` y sigue recibiendo reservas; el dueño ve «Tu plan venció · tus clientes pueden reservar N días más» y el CEO lo ve en «Vencidas» y en «Atender» («recibe reservas N días más · por cobrar»). La prueba y las suspendidas no tienen gracia. Renovar dentro de la gracia sigue desde el vencimiento (los días de gracia no son gratis). Reglas: `vigente` acepta ACTIVE con `expiresAt + 3 d > request.time` (tests). Probado en el emulador: dueño con el plan vencido ayer ve el aviso y un cliente reserva.
- [x] PLN-4-b. Reglas de PLN-4 publicadas en prod (`barberiashop-5c9da`) el 9 dic.
- [x] PLN-5 (16 dic, ver abajo). Publicar `web/planes.html` con PLAY-1 (WhatsApp ya puesto el 9 dic). Si cambian los precios, cambiar también `PlanPrices.kt` (P1, S).
- [x] LOC-1. Ubicación: el dueño escribe la dirección o toca "Usar mi ubicación" (GPS del teléfono + Geocoder de Android, sin llave de mapas; no pisa lo que escribió). El cliente ve la dirección y "Cómo llegar" (Google Maps con coordenadas o con la dirección). Campo `location` en `tenants/{t}` (reglas: 5–160 letras, lat/lng en rango y las dos o ninguna; tests). Permiso de ubicación solo al tocar el botón.
- [ ] LOC-2. Play Console → Seguridad de los datos: declarar "Ubicación precisa" (la de la barbería, la da el dueño, se muestra a sus clientes) (P1, S).
- [x] F7-5. Clientes: buscar por nombre (sin acentos) y «Ver más» de 50 en 50 (hasta 500).
- [x] F7-5-b. «Buscar «x» en todos los clientes» cuando no están todos cargados: una consulta por el principio del nombre en `nameKey` (sin acentos ni mayúsculas; hasta 20 lecturas, solo si se toca). La ficha guarda `nameKey` en cada escritura (reglas: texto opcional de hasta 80).
- [x] F7-5-c. Fichas sin `nameKey` (9 dic): antes de la primera «Buscar en todos» de la sesión, dos conteos (≈2 lecturas); solo si no cuadran se leen las fichas (hasta 500) y el dueño pone la clave a las que no la tienen, sin tocar `updatedAt` (el orden de la lista no cambia). Regla `addsSearchKey`: solo el dueño, solo `nameKey`, solo si no tenía. Si falla, la búsqueda sigue y se reintenta. Tests de reglas (48/48) y del repositorio.
- [x] N4. «Cambiar hora»: aparta la nueva y cancela la anterior; respeta las 2 h y no cuenta la vieja en el límite.
- [x] F7-9. Agenda: sin red al marcar aparece «Reintentar».
- [x] F7-4. Clientes y lealtad recalculan la penalización cada minuto.
- [x] F7-7. La ficha del cliente toma el nombre de la cita al marcar atendida o no-show (vacío no lo borra).
- [x] AUTH-1. Consola de Auth: protección contra enumeración de correos (ya activa) y política de contraseñas **exigida** con mínimo 8 (igual que la app). Los correos de verificación y de contraseña salen en español (`setLanguageCode("es")`).
- [ ] PL-2. El dueño no puede subir el comprobante desde la app (sin Storage en Spark); va por WhatsApp (P3).
- [~] AN-2. Firebase ya está ligado a Google Analytics (propiedad 567979550, flujo Android) ✅. Falta solo declarar Analytics y Diagnóstico de fallos en Seguridad de los datos de Play.
- [x] VT-4 (corrección). Los extras agregados a una cita sí suman a Ventas: forman parte del precio de la cita. Lo que falta es verlos por separado.

### Huecos del rediseño (bloque 12)
- [x] R-0. El inicio era una columna de botones y tarjetas de ajustes mezcladas → "Hoy" (`TodayViewModel`, `todayOverview`) + pestañas de texto; sin íconos.
- [x] R-1. Inicio del cliente sin íconos: pestañas Inicio · Mis citas · Ajustes; "Tu próxima cita" grande (hora, servicio, barbero, "en N min / h / días" que se refresca cada minuto) y cancelar en rojo solo si todavía se puede. Probado en el emulador con una cita real.
- [x] R-5. Cancelar una cita (cliente) pide confirmación: "¿Cancelar tu cita?" con la cita, "Conservar" y "Cancelar cita" en rojo. Solo se abre si todavía se puede cancelar.
- [x] R-2. Tableta (9 dic): con ancho «Expanded» de WindowSizeClass (≥ 840 dp, medido con `BoxWithConstraints`: también responde a pantalla dividida y no suma dependencias) la agenda va en dos paneles: a la izquierda semana, números, huecos y una línea por cita; a la derecha la tarjeta completa de la elegida con sus acciones (por defecto la de ahora). En teléfono no cambia. Tests del ViewModel y de pantalla en tableta y teléfono; probado en el emulador a 1280×800 dp.
- [x] MOV-1. Mover una cita desde la agenda (9 dic): «Mover» en cada cita reservada que aún no empieza abre agendar con el cliente fijo y su servicio, barbero, día y hora elegidos; se cambia lo que haga falta. Es la misma persona: se crea la nueva (`movedFrom`) y se cancela la anterior (`movedTo`) en una sola transacción; sus propios bloques cuentan como libres (se puede correr 15 min). Cambiar el servicio cambia duración y precio y conserva los extras. Reglas: `isStaffMove` (copia uid, nombre y teléfono; barbero solo lo suyo), `movesOut` y `movesWithinDay` (mismo día: suelta justo los bloques viejos y toma los nuevos); agendar sin app ya no acepta `movedFrom`. Las ramas nuevas empiezan con una comparación barata: el presupuesto de 1000 expresiones es por escritura y cancelar se pasaba. Tests de reglas (9), dominio (5), datos, ViewModels, instrumentado con SDK real y flujo 11 de Maestro.
- [x] MOV-1-b. El cliente con app ve «La barbería cambió tu cita. Estos son los datos nuevos.» en su próxima cita y en «Mis citas» (9 dic). Sale de `movedFrom`, sin lecturas de más; no dice la hora anterior (costaría leer la cita vieja).
- [x] MOV-1-c. Medición de las reglas: `cd firebase && npm run cost` corre solas las 5 escrituras más pesadas (mover, atender con venta, propina, deshacer, reservar) y suma las expresiones del reporte de cobertura del emulador. Ese número no es el de Google (cuenta cada subexpresión), así que sirve para comparar: falla si alguna crece más de 15% sobre `firebase/rules-cost.json` (9 dic: mover 6660, atender 7552, propina 5944, deshacer 5096, reservar 4594). Antes de sumar una rama a citas, correrlo.
- [x] ESC-1. Medir lecturas (9 dic): `ReadMeter` en `core:firebase` (todas las lecturas pasan por `read()`; los listeners cuentan solo lo que llega del servidor), encendido solo en debug/QA con `adb shell setprop log.tag.BarberiaReads DEBUG`; `scripts/lecturas.sh` corre los recorridos de Maestro y deja `build/lecturas.md`. Resultado: ~1 800 lecturas por barbería al día → ~28 barberías en Spark (HOJA_DE_RUTA).
- [x] ESC-2. Catálogo y barbería compartidos entre pantallas (9 dic): un listener del catálogo por barbería (`shareIn`, 5 s de gracia; el error viaja como valor para no tumbar el scope) y la barbería 2 min en memoria, que se invalida con cada cambio desde la app; la licencia siempre va al servidor. Medido con `scripts/lecturas.sh`: 224 → 147 lecturas en los 11 recorridos (−34 %), ~36 barberías en Spark. Un cambio hecho en otro teléfono (nombre, zona, premios, licencia activada por el proveedor) tarda hasta 2 min en verse.
- [x] ESC-3 (12 dic). Un solo listener del inventario (`inventory/stock`) por barbería para todas las pantallas (`shareIn`, 5 s de gracia), como el catálogo en ESC-2. Sigue en tiempo real: cada cambio llega al momento a todas (`BookingDataTest` ESC-3). Medido: 178 → 170 lecturas en los 11 recorridos (−4.5 %); el mostrador pasó de 8 a 4 lecturas del inventario (las 4 son los cambios reales al vender y deshacer). ~31 barberías en Spark.
- [x] MOV-2. Barbero enfermo (9 dic): con un barbero en el filtro, el dueño toca «Pasar sus citas a otro barbero» y elige a quién (solo los que trabajan ese día). `ReassignDayUseCase` las mueve una por una a la misma hora con MOV-1 (cliente intacto, cada una en su transacción); las que no caben se quedan y se listan («No cupieron con Pepe: 12:00 Beto…») para moverlas o cancelarlas a mano. La vieja de una cita movida ahora dice «Movida» y no «Cancelada» (`movedTo`). Sin reglas nuevas. Probado en el emulador con un segundo barbero agregado a mano (la semilla e2e tiene uno solo).
- [x] TARDE-1. Cita atrasada o cliente que llega tarde (9 dic): «Se atrasa» en las citas reservadas de hoy (hasta 1 h después de su fin) abre «¿Cuánto se atrasa?» con 15/30/45/60 min y muestra antes de confirmar qué se recorre («14:30 → 14:45 · Toño»). Si la cita no ha empezado se corre ella; si ya empezó se queda y se empujan solo las siguientes que se enciman (un hueco libre absorbe el atraso). `shiftPlan` redondea a bloques de 15; `ShiftFollowingUseCase` mueve de la última a la primera con MOV-1 y, si una no cabe (fuera de horario), ella y las de antes se quedan y se listan. Sin reglas nuevas: nunca mueve una cita ya empezada. Probado en el emulador; sin flujo de Maestro fijo porque depende de la hora del día.
- [x] PROP-1. Propinas (9 dic): en «Hecho» de la agenda, una cita atendida tiene «Propina» ($20/$50/$100 u otra de $1 a $5,000); se guarda una vez en la cita (`tipCents`, `tipAt`) y en el mismo batch suma a `stats/{mes}` (`tipsCents` y `tips.{barbero}`, con `lastTip`). No entra en lo cobrado (es del barbero): Ventas muestra «Propinas» y «Propinas por barbero». Con propina ya no se deshace «Atendida». Reglas: `addsTip` empieza con una comparación barata para no gastar el límite de 1000 expresiones en las demás escrituras; las otras escrituras del resumen no pueden tocar propinas. 8 tests de reglas (`tips.rules.test.js`), suite 288/288; probado en el emulador.
- [x] PROP-1-b. «Cierre de hoy» en Ventas (solo el dueño): cobrado hoy (citas atendidas + mostrador), propinas aparte y por barbero, y cuántas citas faltan marcar. Se calcula con las citas del día; no guarda nada.
- [x] R-3. Pantalla de componentes (9 dic): solo en debug (source set `debug` de `core/designsystem` y `app`; verificado que no entra en el APK de QA), sin ícono: `adb shell am start -n com.barberiashop.app.debug/com.barberia.app.ComponentGalleryActivity`. Botones, campos, avisos, selección y recibo en los 6 temas, con chips para cambiar. `ComponentGalleryTest` pasa la revisión de accesibilidad en cada tema. Encontró dos fallas de `BarberButton` cargando, ya arregladas: TalkBack no decía nada (solo había ruedita) y la ruedita oscura sobre gris casi no se veía (ahora conserva su color).
- [x] R-6. Navegación con íconos (Carlos: el "Volver" de texto y las pestañas de solo texto no se veían bien): flecha `BarberBackButton` / `BarberTopBar` y barra inferior `BarberNavBar` con ícono + texto (Hoy · Clientes · Ajustes y Inicio · Mis citas · Ajustes). Íconos de `material-icons-core`.
- [x] R-7. Reservar: el cliente no veía el costo al elegir la hora. Resumen fijo abajo con servicio, barbero, día, hora y **Total**, y el botón de confirmar siempre a la vista.
- [x] RW-1. Premios por visitas definidos por cada dueño (`tenants/{t}.rewards`: encendido, 3–30 visitas, premio ≤ 40 letras). Ajustes → "Premios por visitas". El cliente ve "Visitas: X de N para {premio}"; canjear y deshacer usan la meta de la barbería (reglas incluidas). Probado en los emuladores.
- [x] RW-2. Si el dueño cambia la meta, los premios ya ganados se recalculan con la nueva (nunca negativos). Avisarlo en la tarjeta (P3). **Hecho (8 dic):** la tarjeta de premios avisa al cambiar la meta (de X a Y visitas).
- [x] EMU-1. Emuladores de prueba visibles: `scripts/test-emulator.sh ver todos` enciende 3 teléfonos con ventana (cliente 5700, dueño 5702, barbero 5704), fuera del adb de Android Studio.
- [x] R-4. La tarjeta "Siguiente" vista en el emulador con una cita de hoy: decía "en 591 min" → ahora "en 10 h" (`Until`, mismo cálculo para cliente y personal).
- [x] R-8. Reservar más claro: cada paso es una pregunta con número/palomita; servicios como tarjetas (nombre, minutos, precio); barberos con inicial en círculo; días como calendario (Hoy, Mañana, Mié 9 dic). La hora se quedó igual. "Tu próxima cita": fecha en bloque, hora grande, total, cuánto falta en pastilla y "Cancelar cita" como botón rojo de ancho completo. Premios como sellos (un círculo por visita).
- [x] R-9. Ajustes por secciones: perfil arriba (inicial, nombre, correo, rol), "Tu barbería" (plan, premios, colores), "General" (zona) y "Cuenta" (cerrar sesión y eliminar en rojo, ambos de ancho completo). Igual en Ajustes del cliente.
- [x] R-10. Tras entrar con Google, "Hola, …" (elegir modo) no tenía cómo regresar → flecha y botón atrás cierran la sesión y vuelven al inicio.
- [x] R-11. Compartir la barbería: QR grande, "Enviar por WhatsApp" (directo si está instalado), "Cartel para imprimir o estados" (imagen 1080×1350 con nombre, QR y código) y "Copiar enlace". La página `unirse.html` manda el código en el *referrer* de Google Play.
- [x] R-12. Leer el *referrer* de Google Play al instalar (Install Referrer API) para unir al cliente a la barbería sin escribir el código (P1; requiere la librería `installreferrer`).
- [x] REF-1. Programa de recomendaciones, **segunda versión** (decidido el 9 dic; detalle en HOJA_DE_RUTA): dueño→dueño un mes gratis a cada uno al primer pago real, tope 6 meses al año, lo aplica el CEO; cliente→cliente en la misma barbería al ir a su primera cita, y cada dueño lo puede apagar (P2).
  ✅ 9 dic. Dueño→dueño: el código es el de la barbería; se escribe al registrarse (`referredBy`, una barbería que existe); el CEO ve «Recomendado por» y da «Dar mes gratis a los dos» (+30 días, `referralMonths`/`referralYear` ≤ 6, renglón `REFERRAL` en el historial). Cliente→cliente: «Invita a un amigo» manda `unirse.html?c=…&r=uid`; el amigo nuevo anota `referrals/{uid}` al unirse; cuando ya fue a su primera cita, el dueño da «un sello a los dos» en Clientes (`bonus` en la ficha, cuenta para el premio). Se apaga en Ajustes › Premios. Reglas y 8 tests.
- [x] REF-1-b (12 dic). `unirse.html` valida `r` (letras y números, ≤128) y lo pasa a la app (`barberia://unirse?c=…&r=…`) y a Play (`referrer=c%3D…%26r%3D…`); si no es válido lo ignora. Commit d09db0f3 en `pos-farmacia` y publicado en `medikapp-descargas` (Pages), con el sí de Carlos; comprobado en vivo.
- [x] REF-1-c (13 dic). Premio cliente→cliente: 1 corte gratis por cada 3 amigos que vengan a su primera cita. Al confirmar («Ya vino: dar premio» en Clientes) el amigo gana su sello de bienvenida (`bonus`) y a quien invitó se le suma 1 en `referred` (ya no un sello); los premios ganados son `sellos/N + referred/3` (`ClientRecord.availableRewards` y `earnedRewards()` en las reglas, que también impiden subir `referred` fuera de ese batch). En Premios el cliente ve «Te faltan N amigos para tu corte gratis». Reglas desplegadas en prod. Flujo de Maestro `15_dueno_referido` (Max llega a 3 amigos y queda con 1 premio).
- [x] SMALL-1 (13 dic). Teléfonos chicos y letra grande (Xiaomi, Honor y otros de 5"): probado en emulador a 360 × 640 dp con letra al 130 % (`adb shell wm size 720x1280; wm density 320; settings put system font_scale 1.3`; se regresa con `wm size reset; wm density reset; font_scale 1.0`). Arreglado: (1) barra de abajo, las etiquetas se pegaban («ReservarMis citas») o se cortaban («Catálo…»); (2) la hora grande de la cita se cortaba («3:05 p.r») o se partía; (3) tarjetas de números partían la etiqueta («Canjead / os»); (4) memorama Difícil no cabía a lo alto; (5) la cabecera del dueño apretaba el nombre: en angosto, estado, rol, campanita y código bajan a un renglón propio; (6) la burbuja de «Mis clientes» tapaba el título; (7) «Producto / s» en Catálogo. Pieza nueva `BarberFitText` (un renglón que se encoge). Pruebas: `SmallScreenTest`, `BigClockTest`, `MemorySmallScreenTest`. Robolectric mide mal algunas fuentes: la cabecera y la burbuja se comprobaron con capturas en el emulador.
- [x] SMALL-1-c. Los flujos de Maestro están escritos para un teléfono normal: en 360 × 640 dp con letra al 130 % el 01 falla porque espera textos que quedan más abajo (falta `scrollUntilVisible`). Los 15 pasan en tamaño normal. Adaptarlos para correrlos también en chico. 14 dic (avance): los 15 pasan con la pantalla a 1080 × 2150 (como el CI, API 34, que deja menos alto): scroll antes de lo que queda bajo «¿Cómo te fue?» (03, 13), «Cortes de hoy» (04) y el memorama (14); el toque de «Iniciar sesión» es opcional (a veces el teclado ya envió el formulario). ✅ 14 dic: 15/15 también en 360 × 640 dp con letra al 130 % (`CHICO=1 scripts/e2e.sh`) y en tamaño normal. Cada cosa que puede quedar bajo la pantalla se busca con scroll (hacia arriba si está arriba, como el resumen de la agenda o lo libre); las esperas son de lo que siempre se ve arriba; «Tu plan» espera un texto propio (soporte también está en «Más»).
- [x] SMALL-2 (13 dic). Visto en el Galaxy A33 (letra 115 %): botones de alto fijo cortaban el segundo renglón («Cambiar de modo (dueño /», «Cambiar o»). `BarberButton`, `BarberDangerButton` y la nueva `BarberOutlinedButton` (cambiar de modo, cerrar sesión) llevan el texto en un renglón que se encoge; igual los botones de la cita del cliente y del diálogo. Prueba en `SmallScreenTest`; visto en el A33.
- [x] MODE-2 (13 dic). Probado en el A33 con prod: dueño → «Cambiar de modo» → Cliente → código H72PCV → su cita de mañana; y de regreso a dueño.
- [x] E2E-1 (16 dic). Maestro fallaba en el CI solo cerca de la medianoche de la Ciudad de México (02 el 15 dic: «Ana E2E» no estaba en la agenda; 03 el 16 dic: salía «¿Ya te toca?» en vez de «Aún no tienes cita.»). La semilla crea la cita de «hoy» y al pasar las 00:00 a media corrida se vuelve de «ayer»; la app hacía lo correcto. `scripts/e2e.sh` espera a las 00:01 si faltan menos de 25 min para la medianoche (el job de Maestro pasa a 60 min de tope).
- [x] A7-d-b (15 dic). Al llegar al límite diario de borrados de Spark, «Eliminar mi cuenta» dice cuántos registros se alcanzaron a borrar en ese intento («Esta vez se borraron 400 registros…»); `DailyLimit(erased)` en booking y auth. El repositorio cuenta lo que borra (sin lecturas extra). Sigue sin poderse probar contra la cuota real (el emulador no tiene cuotas).
- [x] SMALL-1-b (15 dic). Botón flotante «+ Agendar cliente» de la Agenda tapaba renglones en pantalla chica: ahora se encoge a solo el + al bajar la lista y recupera el texto al subir (`FabCollapse`, sin comerse el desplazamiento). El nombre va en el botón para TalkBack y Maestro, encogido o no.
- [x] OEM-1 (13 dic). Xiaomi (HyperOS/MIUI), Redmi, POCO, Honor, Huawei, Oppo, realme, vivo y OnePlus cierran apps en segundo plano y los avisos (NEWS-3, recordatorios) pueden no llegar. En Ajustes del dueño, del barbero y Perfil del cliente sale «¿No te llegan los avisos?» solo en esas marcas y mientras la app siga restringida (`BatteryHelp.shouldShow`, se revisa al volver); abre la información de la app (Batería → Sin restricciones, Inicio automático) o, si no existe, la lista de optimización de batería. Sin el permiso REQUEST_IGNORE_BATTERY_OPTIMIZATIONS (Play lo limita). Pruebas: `BatteryHelpTest`, `BatteryHelpRowTest` (simula un Xiaomi).
- [x] DEL-1 (14 dic). `deletedAccounts/{uid}` (de la farmacia, HOJA_DE_RUTA). Hueco de A7: si se borraba el perfil pero fallaba borrar la cuenta de Auth (sin red, inicio de sesión viejo), al volver a entrar la app pedía «Completar perfil» y dejaba rehacer perfil y barbería con el mismo uid. Ahora el borrado del perfil deja en el mismo batch la marca `{at}` (solo la hora, sin datos personales); las reglas no dejan crear `users/{uid}` ni `tenants/{uid}` con marca, y la sesión, sin perfil y con marca, termina de borrar la cuenta (o cierra la sesión si Firebase no lo deja). Cuesta 1 lectura solo cuando no hay perfil. Tests en `account.rules.test.js`, `FirebaseAccountRepositoryTest` y el instrumentado de A7.
- [x] TERMS-1 (14 dic). Prueba legal de que el dueño aceptó términos y aviso de privacidad (de la farmacia, HOJA_DE_RUTA). Casilla obligatoria para el dueño en «Crear cuenta» y en «Completar perfil» (Google), con enlaces a `legal/terminos.html` y `legal/privacidad.html`; el cliente no la ve. Se guarda `acceptedTerms = {version: LegalTerms.VERSION, at: serverTimestamp}` en `tenants/{uid}`; la regla de crear lo exige (`at == request.time`, versión de 1–20 letras, sin campos extra) y ningún update lo deja cambiar. Al cambiar los textos publicados, subir `LegalTerms.VERSION`. Tests en `license.rules.test.js`, dominio, datos y ViewModels.
  - [x] TERMS-1-c (15 dic, revisión en el emulador). El error de la casilla salía en rojo y abajo de los enlaces: ahora en ámbar justo bajo la casilla, como los demás campos, y se trae a la vista (AV-1).
  - [x] TERMS-1-d (16 dic). Sección 16 «Ordo Barbería (app The Room)» en `legal/terminos.html` del repo `pos-farmacia` (commit 4e0f6b5f, sin publicar): prueba de 15 días y 5 barberos, planes, pagos fuera de la app, vencimiento y gracia, relación barbería–clientes, recomendaciones, premios, aceptación y borrado. `LegalTerms.VERSION` = 2026-12-16. **Falta que lo revise el abogado y publicar el sitio** (con el sí de Carlos).
  - [x] DEL-1-b (16 dic). La marca de cuenta eliminada (identificador interno y fecha, sin nombre, correo ni teléfono) explicada en `eliminar-cuenta.html` y en la sección 13 del aviso (mismo commit 4e0f6b5f, sin publicar).
  - [ ] TERMS-1-b. Publicar en prod las reglas y la app **juntas** (también DEL-1: con las reglas de hoy, el batch que deja la marca falla y no se podría borrar la cuenta): las reglas de hoy rechazan `acceptedTerms` (la app nueva no podría abrir barberías) y las nuevas lo exigen (una app vieja tampoco). Como aún no hay versión en Play (PLAY-1), basta publicar las reglas justo antes de subir la primera versión.
- [x] CANCEL-1 (14 dic, **P0**). El cliente con ficha (todos los que ya reservaron) no podía cancelar: la regla de update de citas pasaba del tope de 1000 expresiones por petición (batch cita + día), porque la cancelación normal se evaluaba después de 11 funciones (propina, mudanza, extras, penalización…). La app lo mostraba como «ya es tarde para cancelar». También rompía el anonimizar de A7. El CI estaba en rojo por esto al menos desde el 12 dic (`cancelar_libera_el_horario`, `a7_encuentra_mis_citas…`); los tests de reglas no lo veían porque sembraban la cita sin ficha. Arreglo: el cambio de estado va primero en la cadena (las demás escrituras se descartan con `hasOnly`). Test `CANCEL-1` en `booking.rules.test.js` y caso `cancelar_cliente` en `npm run cost`. Reglas publicadas en prod el 14 dic (con el sí de Carlos).
- [ ] OEM-1-b. Probar en un Xiaomi u Honor real que el aviso de noticias llega con «Sin restricciones» (Carlos no tiene uno; pedir prestado o con un tester de la prueba cerrada).
  13 dic, decidido por Carlos: **dueño → 1 mes gratis por cada 3 barberías invitadas que se suscriban** (pagan), en lugar del mes por cada una. **Cliente → 1 corte gratis por cada 3 amigos que reserven y asistan**; esto queda **pendiente** (se hace después).
  ✅ 13 dic (parte del dueño). El CEO da «Dar mes gratis» por cada recomendado que paga: el recomendado gana su mes siempre; quien recomienda, solo al 3.º, 6.º, 9.º… (`Referrals.rewardedBy`/`referrerEarns`). Tope 4 meses al año (dominio y reglas). Bajo quien recomienda: «Recomendó N de 3». Textos de «Recomienda la app» al día. La parte del cliente (1 corte por 3 amigos que asisten) sigue pendiente.
- [x] OWN-1. El dueño también atiende (pedido de Carlos, 9 dic): «Yo también atiendo» en Servicios y barberos › Barberos lo agrega como barbero con su nombre, primero en la lista y marcado `owner`. No cuenta para el plan (Básico = 3 barberos + el dueño); las reglas solo descuentan la marca en el primero (`counted()`), así no sirve para colar más barberos. Apagarlo lo desactiva y prenderlo reusa el mismo (sus citas siguen). Sin «Darle la app» ni «Quitar acceso» para él. Reglas + 2 tests.
- [x] OWN-2. Inicio más claro (pedido de Carlos, 9 dic): etiqueta de rol arriba a la derecha (DUEÑO / BARBERO / CLIENTE); dirección del local bajo el nombre (sin dirección, el dueño ve «Agrega la dirección de tu local» y lo lleva a Ajustes); «Catálogo» se dividió en «Mis servicios» (cuántos activos) y «Mis barberos» («1 de 3» lugares del plan, «tú también atiendes»). La pantalla se llama «Servicios y barberos».
- [x] OWN-3. (13 dic: los 13 flujos pasan, 01 y 06 incluidos.) Correr Maestro (01 y 06 cambiaron por OWN-2) cuando Carlos termine de probar en los emuladores: la semilla borra sus datos.
- [x] B5-b. El cliente quedaba sin poder reservar con una cita de hoy que ya pasó y nadie marcó (contaba para el máximo de 2), y el aviso salía al final, debajo de ~96 horarios, borrando la hora elegida (parecía que «no deja seleccionar»). Ahora cuenta solo la cita que no ha terminado (`Appointment.endsAt`), el aviso va junto al botón «Confirmar» y la hora solo se borra si ya la tomó alguien (visto por Carlos el 9 dic).
- [x] MAP-1. En el inicio del dueño, debajo de la dirección, «Ver en el mapa» abre el local en Google Maps (`ShopLocation.mapUrl`, búsqueda; el cliente sigue con «Cómo llegar»).
- [x] CFG-1. Menos toques al configurar: un barbero nuevo (y «Yo también atiendo») ya llega con horario (el del primer barbero activo que tenga uno; si no, lunes a sábado de 10:00 a 20:00) y se puede reservar con él sin abrir «Horario»; el servicio nuevo trae 30 min y chips de 15/20/30/45/60 min para elegir la duración de un toque.
- [x] SRV-1. Al reservar, con un servicio elegido se ocultan los demás; «Cambiar servicio (ver N más)» los vuelve a mostrar. Lo de sumar algo (p. ej. barba) sigue en «¿Algo más?» (extras del dueño).
- [x] AV-1. Todo aviso que aparece se trae a la vista solo y TalkBack lo lee (`Modifier.noticeFocus` en `BarberNotice`, `BarberNoticeCard` y el error de `BarberTextField`); los avisos de error de todas las pantallas (cliente, dueño, barbero, proveedor, acceso) pasan a `BarberNotice`.
- [x] CONF-3. Al reservar, el diálogo «¡Tu cita quedó!» sale de inmediato y el confeti cae encima de él (antes primero el confeti y luego el diálogo). `BarberFormDialog` acepta un `overlay` dentro de su ventana.
- [x] NAV-1. Barra del dueño: Hoy · Mis servicios (tijeras) · Ajustes. «Mis clientes» pasó al inicio (donde estaba Mis servicios) con badge de los que faltan por atender hoy (`TodayOverview.waiting`: reservadas o por aprobar que no han terminado). Tijeras propias en `BarberIcons.Scissors` (sin cargar el paquete extendido de íconos); el servicio ya no usa la llave de mecánico.
- [x] DUR-1. Duración legible en todo el catálogo y la reserva («1 h», «1 h 30 min»; `durationLabel`). En el servicio, «Minutos» y «Precio» van en una fila y abajo fichas de 15/30/45 min, 1 h, 1 h 30, 2 h.
- [x] ST-2. Cortes del servicio: sin «Más pedidos» ni galería aparte; las categorías del servicio (13 de cortes, 3 de barba) en fichas con cuántos llevas elegidos y abajo todos sus cortes con dibujo, dentro del mismo formulario.
- [x] SRV-2. Hasta 2 servicios por cita (el catálogo sigue con n): «¿Otro servicio en la misma cita?» suma tiempo y precio («Corte + Barba»). La cita guarda `serviceIds` (solo con dos; el primero es `serviceId`) y las reglas aceptan exactamente 2. Mover la cita con el mismo servicio conserva el segundo; «Cambiar hora» y «Reservar lo mismo» llegan con los dos; en ventas la pareja tiene su propia línea. Agendar sin app sigue con un servicio. Probado de punta a punta con Maestro (`13_cliente_dos_servicios`).
  13 dic, decidido por Carlos: el catálogo puede tener **n servicios**, pero una cita lleva **como máximo 2**.
- [x] R-13. Abajo del inicio de sesión se ve la versión y a dónde apunta: "v1.0.0 (1) · debug · Emulador" o "Producción" (`BuildLabel`).
- [x] R-14. "¿Qué te hacemos?": un servicio tiene estilos (Low/Mid/High fade, Taper, Tijera…) que define el dueño en el catálogo (sugerencias con un toque + "Otro estilo"; máx. 8 de 24 letras). Al reservar, el cliente elige uno o "Lo platico con el barbero"; la cita guarda `style` (las reglas lo validan) y la agenda/próxima cita muestran "Corte clásico · Mid fade". Un estilo que ya no existe se rechaza al reservar.
- [x] R-15. Barra de abajo moderna: píldora flotante; la pestaña elegida muestra ícono y nombre, las demás solo ícono (con descripción para TalkBack).
- [x] R-16. Ajustes como lista (ícono, título, resumen) que abre hojas: plan, premios, colores y zona en el dueño; barbería, "¿Eres barbero?" y cuenta en el cliente.
- [x] R-17. Estilos con dibujo: 161 cortes en 13 categorías (`design/haircuts/haircut_catalog.json` → `scripts/haircuts.py` genera `Haircuts.kt` y `HaircutIcons.kt`). El dueño elige en una galería por categoría (máx. 20 por categoría, grid de 4) y el servicio admite hasta 60 estilos; el cliente ve dos filas de 4 y "Ver los N estilos" abre una hoja por categoría (el elegido ahí pasa al frente), con la descripción del elegido y siempre "Lo platico con el barbero". Ícono sobre tarjeta crema porque el cabello es negro y el tema es oscuro.
- [x] R-17-b. Renombrar un corte ya no le quita el ícono (9 dic). En vez de guardar otro campo (y tocar citas, servicios y reglas), cada corte del paquete puede llevar `aliases` con sus nombres anteriores y `scripts/haircuts.py` **se niega a generar** si un corte cambió de nombre sin dejar el anterior (lo compara con el `Haircuts.kt` que ya existe). `Haircuts.byName` además ignora acentos, mayúsculas y espacios de más, y acepta el id. Probado simulando un renombre. Los escritos a mano ("Tijera") siguen con la inicial: no son del paquete.
- [x] R-17-c. El dibujo del corte sale en "Tu próxima cita" y en cada cita de la agenda (`BarberHaircutBadge`).
- [x] PROD-1. Extras que define el dueño (cera, gel, masaje…): pestaña "Extras" del catálogo con nombre, precio, minutos (0 = producto) y "ocupa al barbero" (máx. 30, en el mismo documento del catálogo). El cliente los agrega en "¿Algo más?" al reservar; el resumen muestra la duración y el total. Solo los que ocupan al barbero alargan la cita y los horarios; la cita guarda nombre y precio (máx. 10, las reglas lo validan) y `price` es el total. Probado en el emulador (Corte + Cera + Masaje 15 min = 45 min, $410).
- [x] PROD-1-b. La agenda muestra los extras de cada cita como etiquetas y "Tu próxima cita" dice "Con Cera, Masaje capilar".
- [x] PROD-1-c. (tope de 30 s en `firebaseCall`: avisa como error de red) Con la sesión vencida (token inválido) guardar en el catálogo se queda esperando sin aviso: el diálogo no se cierra ni dice nada (P3; visto con el emulador de Auth reiniciado).
- [x] PROD-2. En la agenda, "+ Producto" en cada cita reservada: el barbero o el dueño eligen extras del catálogo y ven el total nuevo antes de agregar. Las reglas solo dejan **agregar** (no quitar ni bajar el precio), hasta 10, mientras la cita siga reservada y solo su barbero o el dueño. El cliente lo ve en "Tu próxima cita".
- [x] PROD-2-b. Quitar un producto agregado por error: en el diálogo «+ Producto» de la agenda, lo que ya trae la cita sale con ✕. Regla `removesExtra`: uno a la vez, la escritura dice cuál (`removedExtra`), los demás quedan igual y en orden, y el precio baja justo lo suyo; su barbero o el dueño y solo con la cita reservada.
- [x] SUG-1-d. "Mis citas" solo trae las reservadas: si el cliente cancelaba, su "último corte" se quedaba con la cita cancelada. Ahora una guardada de días futuros que ya no aparece se olvida; la de hoy se conserva (pudo ser atendida).
- [x] AG-1. Agenda del dueño, diseño A (elegido por Carlos entre lista, línea de tiempo y columnas): tres números (citas, cobrado, por cobrar), bloques "Ahora" (pendientes que ya empezaron, resaltadas), "Después" y "Hecho", precio a la derecha y extras como etiquetas (`agendaSections`, `DaySummary.toCollect`).
- [x] AG-5 (antes «AG-2» abierto; el ID ya lo usaba la barra de la semana). Huecos libres en la agenda (9 dic): con un barbero a la vista (el filtrado o el único), «Después» intercala «Libre · 11:30 – 14:00» entre las citas, con «+ Agendar» que abre agendar con el día, el barbero y la hora ya elegidos (la hora en cuanto hay servicio). `freeGaps`: su horario menos sus citas (una cancelada libera) y su tiempo libre; hoy desde ahora (redondeado a 5 min); solo huecos donde cabe el servicio más corto. Sin lecturas extra. Tests de dominio (7), ViewModel de agenda y de agendar, y flujo 10 de Maestro.
- [x] SUG-1. Sin cita reservada, el inicio del cliente dice "¿Ya te toca?" con su último corte (servicio, estilo, barbero y hace cuántos días) y "Reservar lo mismo" abre reservar con servicio, estilo y barbero elegidos (lo que ya no exista se omite). El último corte lo guarda el teléfono al ver sus citas (`LastVisitStore`, DataStore): 0 lecturas extra.
- [x] SUG-1-b. Estilo más pedido para quien nunca ha ido (9 dic): al marcar «Atendida» el resumen del mes cuenta `styles.{servicio}.{estilo}` en el mismo batch (0 lecturas extra). Cuando el dueño abre Ventas del mes en curso, si el más pedido cambió se escribe `popular` {serviceId, style} en el documento de la barbería (una escritura, solo si cambió). El cliente ya lee ese documento: si no tiene último corte (ya se buscó, SUG-1-c) ni cita, su inicio dice «Lo más pedido aquí» con «Reservar este corte» (servicio y estilo elegidos). Si el servicio ya no está en el catálogo no sale. Reglas: `styles` es un mapa en el resumen y `popular` solo lo escribe el dueño con forma válida (4 tests, suite 292/292). Probado en el emulador con las reglas reales (Ventas publicó «Mid fade»); la tarjeta, con test de UI. Se actualiza solo cuando el dueño ve Ventas.
- [x] SUG-1-c. Teléfono nuevo o datos borrados (9 dic): si no hay último corte guardado, se busca una sola vez en su ficha (`lastAppointmentId`) y, si esa cita fue atendida, se guarda (2 lecturas; un marcador en el teléfono evita repetirlo; si falla, se reintenta). Nunca pisa lo guardado. Si lo último fue una falta, no se sugiere. Sin cambios en reglas (el cliente ya lee su ficha y su cita).
- [x] REM-1. Aviso local "¿Ya te toca?" a los 21 días de su última visita, a las 10:00 de la barbería, si no tiene otra cita (WorkManager, uno por barbería; se quita al reservar). Al tocarlo abre la app con la tarjeta de SUG-1. Probado con tests; en el emulador solo la tarjeta (el aviso necesita esperar los días).
- [x] REM-1-b. Que el dueño elija los días (hoy 21 fijo; el texto dice "3 semanas"). Carlos confirmó 21 (7 dic): queda como P3, solo si un dueño lo pide. ✅ 9 dic: en Ajustes › Premios, «Recordarles volver a las» 2–6 semanas (`rewards.revisitDays`, 7–60 en reglas).
- [x] R-18. Íconos de barba (32 estilos, `design/beards/beard_catalog.json`) en el mismo catálogo de estilos: 3 categorías nuevas (Barba completa, corta y contornos, Bigote). Si el servicio se llama "Barba", "Bigote", "Perfilado"… la galería abre primero en las barbas (`Haircuts.categoriesFor`). 193 estilos en 16 categorías. Probado en el emulador del dueño (servicio Barba con 4 estilos).
- [x] R-18-b. Ya lo resolvió ST-2: un combo («Corte + barba», «Corte y barba») muestra primero los cortes y luego las barbas. Caso exacto agregado al test (9 dic).
- [x] BOM-1. Compose BOM 2026.12.00 (Material3 1.5.0) con compileSdk 37.1 (9 dic): plataforma `android-37.1` instalada; `compileSdk { version = release(37) { minorApiLevel = 1 } }` en build-logic y en `:app`. Tests, ktlint, QA y los 7 flujos de Maestro en verde.

- [x] L1-a. Proyecto real creado en Firebase (Spark): `barberiashop-5c9da`. La app Android quedó registrada como `com.barberiashop.app`, así que el `applicationId` cambió a ese (el `namespace` y los paquetes de Kotlin siguen `com.barberia.app`). `firebase.properties` se arma del `google-services.json` (los dos fuera de git).
- [x] L1-b. Consola (7 dic): Google y correo/contraseña activados, `webClientId` en `firebase.properties`, SHA-1 de debug en la app, Firestore Standard creado en `northamerica-south1` (México, modo producción; la ubicación ya no cambia).
- [x] L1-c. Reglas e índices publicados en prod (7 dic): `firebase deploy --only firestore --project prod --account <cuenta del proyecto>`. Repetirlo cada vez que cambien `firestore.rules` o los índices.
- [x] L1-d. SHA-1 y SHA-256 de la llave de subida (y SHA-1 de debug) registradas en la app Android de Firebase.
- [ ] L1-e. Al activar Play App Signing, registrar en Firebase la SHA-1/SHA-256 de la **llave de firma de la app** de Play Console, o Google Sign-In falla en las instalaciones desde Play (P0 al publicar).

- [x] BR-1. Marca «The Room» (carpeta `../diseno/play/TheRoom-PlayStore`, fuera de git): nombre de la app y del inicio de sesión, y el ícono adaptativo redibujado en vector (poste de barbero oro, crema y cobre sobre #0E0E0E; monocromo para íconos temáticos). Probado en el emulador.
- [x] L1-f. Release firmado probado en el emulador contra `barberiashop-5c9da`: abre en «Producción», sin fallos de R8 ni de Firebase.
- [x] N6-a. Entrar con Google y con correo en el release real (hecho por Carlos en el teléfono, 2026-12-07) (necesita la cuenta de Google del dueño en el teléfono; lo hace Carlos) (P0 al publicar).

- [x] L1-g. Consola (7 dic): plantillas de correo en español (Latinoamérica) y nombre público «The Room». Release instalado en el teléfono físico (SM-A336M). Mapa de R8 subido a Crashlytics con el CLI.
- [x] CR-1. Mapa de R8 a Crashlytics automático (9 dic): plugin google-services 4.6.0 con `app/src/release/google-services.json` (bajado con `firebase apps:sdkconfig`, fuera de git) y `missingGoogleServicesStrategy = IGNORE` para debug/QA. Release sube el mapa al compilar con un `mapping_file_id` único (antes en ceros: cada subida pisaba la anterior). Los recursos de Firebase de release salen del json (iguales a `firebase.properties`); el release abre sin fallos en el emulador.
- [x] V3-a. App Check registrado con Play Integrity (7 dic; Carlos autorizó aceptar las condiciones de la API). Firestore y Authentication en «No se aplica» (monitor).
- [x] V3-b. App Check **aplicado** en Cloud Firestore el 2026-12-09 por decisión de Carlos, antes de publicar en Play (0% verificadas en ese momento). Consecuencia: las apps instaladas a mano (adb) en prod no pueden leer ni escribir Firestore; solo las bajadas de Play pasan Play Integrity. Authentication sigue en Supervisión. Para volver atrás: App Check → APIs → Cloud Firestore → ⋮ → «Quitar la aplicación forzosa».
- [x] CON-1. Consola de Firebase (8 dic): proyecto marcado como **Producción** (etiqueta «Prod» y avisos antes de cambios); remitente **«The Room»** en las plantillas de verificación, restablecer contraseña y cambio de correo (antes salía solo `noreply@…firebaseapp.com`). Lo que queda en la consola depende de Play: huellas de la llave de Play (L1-e) y App Check en Authentication.
- [x] F7-11. Costo de marcar una cita medido desde las reglas: 3–4 lecturas y 3 escrituras (tabla en FIREBASE.md).
- [x] Q2. Pruebas de punta a punta con Maestro 2.13.0 (9 dic): `e2e/flows` corre en orden 01 el dueño elige dos cortes para su servicio, 02 el cliente se une con el código, ve esos estilos y reserva mañana a las 10:00, 03 el dueño agenda a un cliente sin app mañana a las 11:00 y en la agenda ve las dos citas. `e2e/seed.mjs` borra y siembra el Emulator Suite por REST (cuentas verificadas, barbería en prueba, catálogo y código ABC234). `scripts/e2e.sh` compila la app QA, fija la zona horaria del emulador y, en la Mac, conecta al adb normal solo el emulador del adb privado mientras corre. Job `e2e` en el CI con capturas como artefacto.
- [x] Q2-b. Horario de 00:00 a 24:00 (9 dic): «Abierto todo el día» en el encabezado y «Todo el día» en la hoja de horario; si solo cierra a las 24:00, «cierra a medianoche». `OpenStatus.Open.allDay` con test y aserción en el flujo 03 de Maestro.
- [x] Q2-c. Maestro ampliado a 6 flujos (9 dic): 02 el dueño cobra la cita de hoy de Ana (sembrada) y la deshace y vuelve a cobrar; 03 Ana ve «Visitas: 1 de 10» y reserva; 05 Ana cancela su cita de mañana; 06 el dueño le da la app a Luis, Beto entra con ese código como barbero y ve el inicio del personal. En el CI el emulador usa el perfil `pixel_6` (el de fábrica, 320×640, tapaba la contraseña con el teclado).
- [x] Q2-d. Entre las 00:00 y las 00:15 (Ciudad de México) la semilla no podía poner una cita de hoy que ya empezó y `02_dueno_cobra` fallaba. Ahora la cita empieza a las 00:00 (ya empezó, se cobra igual).
- [x] F7-10. Canje de premio probado de punta a punta: la semilla pone a Leo E2E con 10 visitas y `12_dueno_premio` lo canjea en Clientes.
- [x] Q1-c. El job `instrumented` estaba en rojo desde el 8 dic: 9 de 10 fallaban con `NoConnection`. Causa: `runTest` usa reloj virtual y el tope de 30 s de `firebaseCall` (PROD-1-c) vencía al instante mientras el SDK contestaba en otro hilo; además, desde EM-4 los tests de reservas no verificaban el correo del cliente. Ahora usan `emulatorTest` (tiempo real, `core:firebase-testing`) y verifican el correo. Verde en local y en el CI (9 dic).
- [x] Q6. `scripts/versions.py` revisa n/n-1; se aplicaron los parches AGP 9.5.3, lifecycle 2.11.1 y kotlinter 5.7.1.
- [x] Q4. Pruebas de pantallas en la JVM (Robolectric 4.18.1 + `ui-test-junit4` del BOM, con tamaño de teléfono `w411dp-h891dp`): `LoginScreenTest` (ViewModel real + Auth falso: entrar, correo inválido, credenciales malas) y `BookingScreenTest` (elegir servicio, día que no trabaja deshabilitado, hora y confirmar). Corren en `./gradlew test` y en el CI; el plugin `barberia.android.compose` ya trae las dependencias.
- [x] Q5. Accesibilidad (8 dic):
  - **Contraste:** `PaletteTest` ahora revisa también texto secundario sobre tarjeta y fondo, cajas de acento y secundarias, botón secundario, texto sobre error y bordes de campos (3:1, WCAG 1.4.11). Fallaban 14 pares; se ajustaron bordes (más claros en los temas oscuros), las cajas de acento de Obsidiana y Verde inglés y el azul de Poste de noche.
  - **Tacto y TalkBack:** módulo `:core:ui-testing` con `assertAccessible()`: todo lo que se toca tiene nombre para TalkBack, área táctil de 48 dp y se ve de al menos 24 dp (WCAG 2.5.8). Se aplica en login, reserva y agenda; el plugin `barberia.android.compose` lo agrega a las pruebas. Los chequeos de Google (ATF) no corren con Robolectric (comprobado), por eso el propio.
  - Ningún botón de ícono sin descripción. Falta: probar con TalkBack en un teléfono y extender `assertAccessible()` a más pantallas.

- [x] AR2. El home salió de `:app` a `:feature:home:presentation` (HomeScreen, HomeViewModel con su prueba, textos y `homePresentationModule`); `:app` queda como raíz de composición (navegación, Koin, tema). Probado en el emulador (QA).
- [x] AR3. `feature:booking:presentation` (6 000 líneas) se dividió por quién lo usa: queda el lado cliente + lo común + los textos; `feature:agenda:presentation` (agenda, Hoy, Agendar cliente) y `feature:shop:presentation` (ajustes del dueño, ventas, clientes), cada uno con su módulo Koin. Dominio y datos siguen juntos a propósito: un solo batch escribe cita, ficha y ventas. Las 133 pruebas siguen (49 + 46 + 38); probado en el emulador (agenda y ajustes).
- [x] BR-2. El dueño recién registrado (correo o Google) veía «¿Cómo quieres entrar? Dueño / Cliente» justo después de elegir «Tengo una barbería». Ahora el registro guarda el modo dueño, y `saveMode` usa el uid de Auth (antes el del perfil, que al registrarse aún no estaba y guardaba vacío). Probado en el emulador.
- [x] BR-2-b. El cliente que acepta su invitación entra directo al inicio del barbero (9 dic): antes solo se refrescaba la sesión y salía «¿Cómo quieres entrar? Barbero / Cliente». Ahora `EnterAsBarberUseCase` (core:session, sin depender de auth) guarda el modo Barbero y luego refresca; el personal que ya lo era (p. ej. el dueño) conserva su modo. Flujo 06 de Maestro actualizado (ya no toca «Barbero»); 11/11.
- [x] CONF-2. Al reservar solo salía el confeti y la pantalla se cerraba sola: el cliente no veía qué quedó (9 dic). Ahora, al terminar el confeti, «¡Tu cita quedó!» con día, hora, corte y estilo, barbero y total; «Solicitud enviada» si la barbería debe aprobarla (NS-3) y «Cambiamos tu cita» al cambiar la hora. Se sale con «Listo». Flujo 03 de Maestro lo revisa; 11/11.

- [x] BR-3. Pantalla «Eliminar cuenta» rediseñada: barra con flecha, encabezado con ícono, tarjeta «Qué se borra» con íconos, aviso rojo aparte para el dueño, casilla en su propia caja (borde rojo al marcarla), botón final rojo lleno y «Cancelar» de ancho completo. Antes todo iba en texto corrido y la casilla pegada al texto. Probado en el emulador.
- [x] WI-1. «Agendar cliente»: con un solo barbero o un solo servicio ya va elegido y no se pregunta; el selector de barbero solo aparece si hay más de uno. Antes el dueño tenía que elegir barbero y, si no lo hacía, tocar el día no mostraba nada.
- [x] WI-2. Las horas siempre se ven en su paso y, si falta algo, lo dicen («Elige un servicio / un barbero para ver las horas»). El botón «Agendar» está siempre abajo y dice qué falta (hora o nombre). Pasos numerados como en la reserva del cliente y días tipo calendario.
- [x] WI-3. Sin servicios o sin barberos con horario, «Agendar cliente» no muestra un formulario vacío: avisa y lleva al catálogo (al barbero le pide hablar con el dueño).
- [x] WI-4. Teléfonos a 10 dígitos (solo números) al agendar, registrarse y completar el perfil con Google; contador «x/10». `PhoneInput` en `core/common`.
- [x] WI-5. Si el dueño elige un barbero que no trabaja el día marcado, salta al siguiente día que sí trabaja.
- [x] OB-1. Dueño nuevo: «Primeros pasos» va justo debajo del saludo y «Agendar cliente» lleva al catálogo («primero arma tu catálogo») hasta que haya servicio y barbero con horario.
- [x] QR-1. El código y el QR van arriba a la derecha del inicio del dueño (botón con el ícono QR y el código); al tocarlo abre una hoja con el QR grande, WhatsApp, cartel y copiar enlace. Se quitó la tarjeta de abajo.
- [x] AG-2. Agenda: barra superior con «Hoy» (solo si se está en otro día), mes con flechas para cambiar de semana, semana de lunes a domingo tocable con «hoy» marcado, filtro por barbero solo si hay más de uno, vacío con ícono y botón flotante «+ Agendar cliente».
- [x] WI-6. Con el teclado abierto se recortaba el formulario (relleno del teclado aplicado dos veces); corregido.
- [x] AG-3. Tarjeta de cita compacta: hora grande a la izquierda con barra del color del estado, cliente y servicio en medio, precio y etiqueta de estado (Reservada/Atendida/No llegó) a la derecha; acciones solo si sigue reservada y lo hecho se atenúa. Con 10 citas caben ~5 por pantalla (antes 3). Probado con 10 citas sembradas en el emulador.

### Huecos del bloque 10 (licencias)
- [x] LIC-0. Ninguna barbería tenía licencia → prueba de 15 días forzada por las reglas al crearla; reservas y citas sin app exigen `licensed()`.
- [x] LIC-0-b. La tarjeta de la licencia salía dos veces cuando era urgente (inicio y Ajustes) → solo en un lugar según urgencia.
- [x] LIC-1. El límite de barberos también en las reglas: `activeCount` cuenta los `active == true` del catálogo uno por uno (máx. 20, las reglas no recorren listas) y no deja crecer más allá de `license.maxBarbers`. Quedarse igual o bajar siempre se puede (si el plan bajó, el dueño no se traba). Sin campos nuevos ni cambios en la app; 5 tests en `license.rules.test.js`.
- [x] LIC-2. El aviso "no está recibiendo reservas" sale arriba de reservar, antes de elegir servicio y horario (`takesBookings` con la licencia que ya trae la barbería).
- [x] LIC-3. Contacto del CEO en `config/vendor` (nombre + WhatsApp; lo lee cualquiera con sesión, solo el CEO lo escribe desde el panel). El aviso urgente de licencia muestra "Escribir a {nombre} por WhatsApp" con el mensaje listo. Solo se lee cuando el aviso es urgente.
- [x] LIC-4. Barberías creadas antes del bloque 10 no tienen licencia y quedan sin reservas. En producción no hay; si apareciera una, el panel del CEO la pone en «Atender» (Sin licencia) y «Activar» le da su licencia (probado: dominio y reglas, 9 dic).
- [x] LIC-5. El panel del CEO (activar, suspender, anotar pagos): bloque 11, módulos `feature/vendor/*`. Ajustes → "Panel del proveedor" (solo si existe `vendors/{uid}`).

### Huecos del bloque 11 (panel del CEO)
- [x] VEN-0. Probado en el emulador del dueño (Gina como proveedor): activar Básico 1 año con $1,200 y nota, suspender (con confirmación en rojo) y reanudar; los números del mes se actualizan.
- [x] VEN-1. La entrada al panel también está en Ajustes del cliente (9 dic), antes y después de unirse a una barbería: `ClientHomeScreen` recibe `extraSettings` y `:feature:home` le pasa `VendorEntryCard` (booking no conoce vendor). Flujo 08 de Maestro (Ana es proveedora en la semilla).
- [x] PASS-1. Ojito en las contraseñas (9 dic): `BarberTextField` con `isPassword` muestra/oculta el texto (inicio de sesión, registro y borrar cuenta). Dos íconos de Material dibujados en el módulo, sin `material-icons-extended`. Test de Robolectric sobre el texto dibujado.
- [x] JOIN-1. «Encuentra tu barbería» con un solo camino (9 dic): «Escanear QR» es el botón principal; «o escribe su código» con «Entrar» activo solo con código; la invitación del barbero pasó de formulario siempre visible a un enlace «¿Eres barbero? Tengo una invitación» que abre una hoja; cerrar sesión y borrar cuenta, discretos al pie. Test de Robolectric y flujo 06 de Maestro.
- [x] Q2-f. En el CI Android a veces mata la app recién abierta tras `clearState` («Destroy timeout of remove-task») y se queda en negro: `common/login.yaml` reintenta el arranque (`retry`, 2 veces).
- [x] Q2-e. Después de las 10:00 la cita de mañana 10:00 queda a menos de 24 h, la tarjeta suma «Confirmo que voy» y `05_cliente_cancela` no veía «Visitas»: ahora desplaza.
- [x] VEN-2. (Desplegado el 7 dic.) Producción: desplegar `firestore.indexes.json` (exención del índice de grupo `licenseHistory.at`) antes de usar el panel, o la consulta de ingresos falla (P1 al publicar).
- [x] VEN-3. El panel del CEO ya no lee todas las barberías en cada «Actualizar» (9 dic). No se paginó: «Atender», los filtros y los contadores necesitan todas. En cambio el repositorio (single) las guarda en memoria: la primera vez lee todas; «Actualizar» trae solo las creadas después de la más nueva que ya tiene (`createdAt >`, mínimo 1 lectura); activar, renovar o suspender se aplica en la lista sin releer; cada 6 h se leen todas otra vez (renombres o barberías cerradas). Sin reglas nuevas (test de reglas de la consulta, 293/293); Maestro 11/11.

### Limitaciones por usar solo Spark (decisiones conscientes)
- Sin Cloud Functions no hay **push del servidor** → recordatorios con notificaciones **locales** (WorkManager) y avisos en vivo con listeners mientras la app está abierta.
- Sin Storage no hay **fotos subidas** → logos e íconos van en la app.
- Sin servidor no hay **pagos con MercadoPago** → pago en el local. Se retoma si se pasa a Blaze.
- Los roles van en `users/{uid}`, no en custom claims (esos necesitan Admin SDK).

## Deuda técnica pendiente del diagnóstico
- [x] Convention plugins en `build-logic/` (`barberia.android.library`, `.android.compose`, `.jvm.library`).
- [x] CI (GitHub Actions): tests, build debug + QA y reglas en emulador.
- [x] Verificación del grafo de Koin (`KoinGraphTest`), comprobada quitando un registro a propósito.
- [x] Build release con R8 probado en ejecución mediante el build type `qa`.
- [x] AR4. `core:session` (Kotlin puro): `SessionUser`, `StaffRole`, `UserSession`, `ObserveSessionUserUseCase` y `RefreshSessionUseCase`. Auth la implementa (`AuthUserSession`) y `app` la conecta. Catálogo, tienda, agenda, proveedor y citas ya no dependen de `feature:auth:domain`.
- [x] ktlint en CI (Q3). detekt espera versión estable para Kotlin 2.4 (revisado 14 dic: solo 2.0.0-alpha.8).
- [x] Tests instrumentados de los gateways reales contra el emulador (Q1).

## Versiones (revisión 2026-12-08 con `python3 scripts/versions.py`, Q6)

| Librería | Usada | Última | ¿n/n-1? |
|---|---|---|---|
| Gradle | 9.9.1 | 9.9.1 | n |
| AGP | 9.5.3 | 9.5.3 | n |
| Kotlin | 2.4.21 | 2.5.0 | n-1 |
| Compose BOM | 2026.12.00 (Material3 1.5) | 2026.12.00 | n |
| Firebase BOM | 35.2.0 | 35.2.0 | n |
| Google Services (plugin) | 4.6.0 | 4.6.0 | n |
| firebase-tools (CLI) | 15.36.0 | 15.36.0 | n |
| actions/checkout · setup-java · setup-node · setup-gradle · upload-artifact | v7 · v6 · v7 · v6 · v7 | iguales | n |
| reactivecircus/android-emulator-runner | v2 (2.38.0) | 2.38.0 | n |
| Coroutines | 1.11.0 | 1.11.0 | n |
| Serialization | 1.13.0 | 1.13.0 | n |
| Koin | 4.2.2 | 4.2.2 | n |
| Lifecycle | 2.11.1 | 2.11.1 | n |
| Navigation | 2.10.2 | 2.10.2 | n |
| DataStore | 1.3.0 | 1.3.0 | n |
| Activity Compose | 1.13.0 | 1.13.0 | n |
| Core KTX | 1.19.1 | 1.19.1 | n |
| OkHttp | 5.5.1 | 5.5.1 | n |
| Turbine | 1.2.1 | 1.2.1 | n |
| Robolectric | 4.18.1 | 4.18.1 | n |
| Maestro (CLI, pruebas de punta a punta) | 2.13.0 | 2.13.0 | n |
| JUnit | 4.13.2 | 4.13.2 | n |
| kotlinter (ktlint 1.8) | 5.7.1 | 5.7.1 | n |
| configure-pages · upload-pages-artifact · deploy-pages | v6 · v5 · v5 | iguales | n |
| ZXing core (generar QR) | 3.5.4 | 3.5.4 | n |
| Google Code Scanner | 16.1.0 | 16.1.0 | n |
| androidx.credentials (+ play-services-auth) | 1.6.0 | 1.6.0 | n |
| Google Identity (googleid) | 1.2.1 | 1.2.1 | n |

Cómo revisarlas: `python3 scripts/versions.py` (Q6) lee `maven-metadata.xml` de Google Maven, Maven Central y el portal de plugins, ignora alpha/beta/rc y compara por línea mayor.menor; sale con 1 si algo está por debajo de n-1 (hoy ninguna). Gradle, firebase-tools y las acciones de GitHub se revisan a mano.
