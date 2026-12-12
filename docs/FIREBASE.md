# Firebase — cómo se usa en este proyecto

## Plan Spark (costo cero)
Solo usamos productos que el plan gratuito permite. Ver la tabla y las limitaciones en [PLAN.md](PLAN.md).

## Desarrollo local: siempre con emuladores
El build **debug** usa el proyecto `demo-barberia`, que no existe en la nube: todo va al Emulator Suite y no gasta cuota.

```bash
cd firebase && npm install && npm run emulators
```
(usa `firebase-tools` 15.36.0 del proyecto, no el global)

| Servicio | Puerto | Nota |
|---|---|---|
| Auth | 9199 | 9099 lo usa otro proyecto en esta Mac |
| Firestore | 8085 | 8080 está ocupado |
| UI del emulador | 4005 | http://127.0.0.1:4005 |

La app en el emulador de Android llega a la Mac por `10.0.2.2` (ver `FIREBASE_EMULATOR_HOST` en `app/build.gradle.kts`).

## Probar las reglas de seguridad
```bash
cd firebase && npm install && npm test
```
Levanta el emulador de Firestore, corre `firebase/test/*.test.js` y lo apaga.
Si ya tienes los emuladores corriendo, usa `node --test --test-concurrency=1 firebase/test/*.test.js` desde la raíz.
Los tests usan el proyecto `demo-rules`: no borran los datos de la app (`demo-barberia`).

## Tests instrumentados (Q1)

Repositorios y gateways reales (transacciones, batches, fechas, consultas de grupo) contra Emulator Suite con
las reglas reales. Viven en `src/androidTest` de `feature/*/data` y usan `core:firebase-testing`
(`FirebaseEmulator`: limpia el emulador, crea cuentas, verifica correos y siembra datos como administrador).

```bash
(cd firebase && npm run emulators)   # en otra terminal
scripts/test-emulator.sh ver todos  # 3 teléfonos con ventana: cliente 5700, dueño 5702, barbero 5704 (adb privado 5038)
scripts/test-emulator.sh start       # sin ventana (lo usan los tests)
scripts/android-tests.sh             # instala y corre en emulator-5700 (ANDROID_SERIAL / ADB_SERVER_PORT para otro)
scripts/test-emulator.sh stop
```

Los emuladores usan la GPU de la Mac (`-gpu host`), 4 núcleos y arranque rápido (guardan su estado al apagarse).
Con SwiftShader (lo de antes) la pantalla se dibujaba con el CPU: iban lentos y perdían teclas con `adb input`
(EMU-1). Para volver a lo de antes: `EMU_GPU=swiftshader_indirect EMU_CORES=2 EMU_SNAPSHOT=0 scripts/test-emulator.sh ver …`.

En el CI los corre el job `instrumented` (emulador API 34 + `firebase emulators:exec`, unos 5 min).

## Pruebas de punta a punta (Q2, Maestro)

La app QA completa contra Emulator Suite, tocando la pantalla como una persona. Los flujos están en
`e2e/flows` (YAML legible) y corren en orden: el dueño elige estilos → cobra la cita de hoy (y la deshace) →
el cliente ve su visita y los estilos y reserva → el dueño agenda a un cliente sin app y ve las dos citas →
el cliente cancela → el barbero entra con la invitación del dueño. `e2e/seed.mjs` **borra** el emulador de
Firebase y siembra dueño, cliente, barbero, barbería, catálogo, una cita de hoy que ya empezó y el código `ABC234`.
No correrlas entre las 00:00 y las 00:15: a esa hora no cabe la cita de hoy.

```bash
brew install mobile-dev-inc/tap/maestro   # una vez
(cd firebase && npm run emulators)        # en otra terminal
scripts/test-emulator.sh ver cliente
scripts/e2e.sh                            # SKIP_BUILD=1 para no recompilar la app QA
```

Capturas y reporte: `build/e2e/` y `build/e2e-report.xml`. Maestro no ve el adb privado (5038): el script le
conecta al adb normal solo ese emulador (`127.0.0.1:5701`) y lo desconecta al terminar. En el CI lo corre el job `e2e`.

## Build QA
`./gradlew :app:assembleQa` genera el mismo APK que release (con R8) pero apuntando al emulador.
Así se prueban los problemas de R8 antes de publicar.

## Producción (cuando exista el proyecto real)
1. Crear el proyecto en la consola de Firebase (plan Spark) y una app Android `com.barberiashop.app`.
2. Crear `firebase.properties` en la raíz (está en `.gitignore`):
   ```properties
   projectId=tu-proyecto
   appId=1:1234567890:android:abcdef
   apiKey=AIza...
   webClientId=1234567890-xxxx.apps.googleusercontent.com
   ```
   `webClientId` (N6): en Authentication → Método de acceso → **Google** → activar; el "ID de cliente web" aparece ahí.
   Registra también las huellas **SHA-1** de la llave de debug y de la de subida en la app Android (Configuración del proyecto).
3. Publicar reglas e índices: `firebase/node_modules/.bin/firebase deploy --only firestore --project prod --account <cuenta del proyecto>` (alias `prod` = `barberiashop-5c9da` en `.firebaserc`; la cuenta entra una vez con `firebase login:add`). Repetirlo cada vez que cambien las reglas o los índices.
4. **App Check (V3):** en la consola → App Check → registrar la app Android con Play Integrity (huella SHA-256 de la firma de release).
   Dejarlo unos días en **modo monitor** para ver que las peticiones legítimas llegan con token; luego **Enforce** para Firestore.
   El código ya instala Play Integrity en release (`app/src/release/.../AppCheckSetup.kt`); debug y QA no, porque usan el emulador.
5. **Crashlytics (CR-1):** el mapa de R8 se sube solo al compilar release (`uploadCrashlyticsMappingFileRelease`), con un
   `mapping_file_id` distinto en cada build. Necesita `app/src/release/google-services.json` (fuera de git, como
   `firebase.properties`), que también da a release `google_app_id`, `project_id` y `google_api_key`. Bajarlo una vez:
   ```bash
   firebase/node_modules/.bin/firebase apps:sdkconfig ANDROID "$(grep '^appId=' firebase.properties | cut -d= -f2)" \
     --project prod --account <cuenta del proyecto> -o app/src/release/google-services.json
   ```
   Debug y QA no lo usan (emulador). Sin ese archivo, release compila pero sin la configuración de Firebase: no publicar así.
6. **Correos de Authentication:** plantillas en español (Latinoamérica); el nombre público del proyecto («The Room») es el `%APP_NAME%` de los correos y de la pantalla de Google.

## Reglas para no gastar cuota
- Leer catálogos y configuración como **un documento** por barbería, no una colección.
- Escuchar en vivo solo lo de hoy y con `limit`.
- Evitar `get()`/`exists()` en reglas: cada uno cuenta como lectura. Por eso `tenants/{id}` usa el uid del dueño.
- Lo que la app lee de la caché local no se cobra (caché persistente de 50 MB configurada en `core/firebase`).

### Costo de marcar una cita (F7-11)
Atendida o no llegó, con cliente con cuenta (lo más caro), contado desde las reglas:

| Qué | Lecturas | Escrituras |
|---|---|---|
| Transacción: leer la ficha del cliente | 1 | — |
| Reglas: perfil de quien marca (`myProfile`, solo barbero; el dueño entra por `isSelf`) | 0–1 | — |
| Reglas: `getAfter` de la ficha y de la cita (cada documento se cobra una vez por petición) | 2 | — |
| Batch: cita + ficha + resumen del mes (VT-1) | — | 3 |
| **Total** | **3–4** | **3** |

Cita sin cuenta (N1): sin ficha, ~2 lecturas y 2 escrituras. Un no-show que penaliza suma 1 consulta de sus
citas futuras y 2 escrituras por cada una que cancela. Con el límite de Spark (50 000 lecturas al día) alcanza
para más de 10 000 citas marcadas al día. Vigilar en la consola → Firestore → Uso.

## Probar a mano con datos que se conservan

```bash
firebase/node_modules/.bin/firebase emulators:start --only auth,firestore --project demo-barberia \
  --import=.firebase/datos-prueba --export-on-exit=.firebase/datos-prueba
scripts/test-emulator.sh ver   # emulador con ventana (sigue fuera de Android Studio)
```

`.firebase/` no se versiona. Cuentas de prueba locales: `dueno@test.com` (dueño, "Barberia Gold") y `cliente@test.com`,
las dos con la contraseña `prueba123` (solo existen en el emulador). El correo de verificación no sale: se marca con
el enlace de `http://localhost:9199/emulator/v1/projects/demo-barberia/oobCodes`.

**Google contra el emulador (N6):** en debug y QA el botón "Continuar con Google" no abre Google: manda un token de
prueba (`gina.google@test.com`, "Gina Google") que el emulador de Auth acepta. Así se prueba todo el flujo (completar
registro, entrar, borrar la cuenta) sin cuenta real. En release se usa Credential Manager con `webClientId`.

## Licencias (bloque 10)

Cada barbería tiene `tenants/{id}.license = { status, plan, expiresAt }`:
- Al registrarse: `TRIAL`/`TRIAL`, vence en 15 días (las reglas no aceptan más).
- Pagada: `ACTIVE` con plan `BASIC` (3 barberos) o `PRO` (5); `expiresAt` en un año, o `null` si es de por vida.
- Suspendida: `REVOKED`. Vencida o suspendida: el cliente no puede reservar; nada se borra.

Solo un **proveedor** cambia la licencia: una cuenta con documento `vendors/{uid}` (vacío basta), que se crea
**solo desde la consola de Firebase** (o el Admin del emulador). Cada cambio deja un registro en
`tenants/{id}/licenseHistory` (`by`, `at`, `term`, `amount` opcional en pesos y `note`).

En el emulador, dar licencia a una barbería sin pasar por las reglas (por ejemplo, las creadas antes del bloque 10):

```bash
curl -s -X PATCH -H "Authorization: Bearer owner" -H "Content-Type: application/json" \
  "http://localhost:8085/v1/projects/demo-barberia/databases/(default)/documents/tenants/ID?updateMask.fieldPaths=license" \
  -d '{"fields":{"license":{"mapValue":{"fields":{"status":{"stringValue":"ACTIVE"},"plan":{"stringValue":"BASIC"},"expiresAt":{"nullValue":null}}}}}}'
```

## Probar en un teléfono físico (USB)
El build QA busca el Emulator Suite en `10.0.2.2` (la Mac vista desde el emulador de Android). En un teléfono:
```bash
adb -s <serial> reverse tcp:9199 tcp:9199 && adb -s <serial> reverse tcp:8085 tcp:8085
./gradlew :app:assembleQa -PfirebaseEmulatorHost=localhost
adb -s <serial> install -r app/build/outputs/apk/qa/app-qa.apk
```
La app QA (`com.barberiashop.app.qa`) convive con la de producción sin tocar sus datos. `localhost` ya está permitido
en `network_security_config` de qa/debug.


## Costo de las reglas (MOV-1-c)

`cd firebase && npm run cost` (con el emulador encendido) mide las 5 escrituras más pesadas y compara con `rules-cost.json`. Falla si alguna crece más de 15%. Si el cambio lo vale, se guarda la base nueva con `node rules-cost.mjs --base`.
