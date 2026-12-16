# Barber-aApp — guía para IA y desarrolladores

App Android nativa (Kotlin + Compose) para barberías, con Firebase en plan **Spark** (costo cero).

## Empieza aquí
1. **[docs/APP_MAP.md](docs/APP_MAP.md)** — mapa generado del código: módulos, navegación, pantallas,
   ViewModels, intents, casos de uso, repositorios, datos de Firestore, recorridos de prueba y
   "dónde le muevo". Versión máquina: [docs/app-map.json](docs/app-map.json).
2. [docs/PLAN.md](docs/PLAN.md) — fases, huecos (abiertos y cerrados) y versiones. Resumen de lo que falta: [docs/PENDIENTES.md](docs/PENDIENTES.md).
   Pendientes priorizados (P0–P3): [docs/DEUDA_TECNICA.md](docs/DEUDA_TECNICA.md).
   **Para retomar:** [docs/ESTRATEGIA.md](docs/ESTRATEGIA.md) (olas, siguiente punto y bitácora).
   Orden de los bloques 10–15 (licencias, panel del CEO, rediseño, cortes, KMP): [docs/HOJA_DE_RUTA.md](docs/HOJA_DE_RUTA.md).
3. [ARCHITECTURE.md](ARCHITECTURE.md) — reglas de capas, MVI y SOLID.
4. [docs/FIREBASE.md](docs/FIREBASE.md) — emuladores, puertos, reglas y build QA.
5. [docs/RELEASE.md](docs/RELEASE.md) — firma, páginas de privacidad/borrado y formulario de Play. Orden para publicar: [docs/PUBLICAR_PASO_A_PASO.md](docs/PUBLICAR_PASO_A_PASO.md).

## Reglas del proyecto
- **TDD**: primero el test que falla, luego el código. Ningún caso de uso, reducer, ViewModel o regla de
  Firestore entra sin test.
- **Buscar huecos** antes y después de cada fase; anotarlos en `docs/PLAN.md` (abiertos `[ ]`, cerrados `[x]`).
- **Solo Spark**: nada de Cloud Functions, Storage ni SMS. Pensar cada lectura de Firestore (un documento
  por catálogo, sin `list` abiertos, caché local).
- **Librerías en versión n o n-1** (última estable o la anterior). Tabla en `docs/PLAN.md`.
- `domain` es Kotlin puro; `presentation` no conoce `data`; `app` es el único que conecta todo (Koin).
- Textos en `strings.xml`; el ViewModel guarda tipos de dominio, no textos.
- Un toque = una acción (TAP-1): los botones se importan de `com.barberia.core.designsystem.tap`, no de `material3`; un intent que sí se repite seguido (+/−, día siguiente) implementa `RepeatableIntent`.

## Comandos
```bash
./gradlew test                          # tests JVM de todos los módulos (+ grafo de Koin)
./gradlew lintKotlin                    # estilo ktlint (CI); ./gradlew formatKotlin lo corrige
./gradlew :app:assembleDebug            # debug contra emuladores
./gradlew :app:assembleQa               # igual que release (R8) pero contra emuladores
(cd firebase && npm test)               # reglas de Firestore en el emulador
(cd firebase && npm run emulators)      # Auth 9199 · Firestore 8085 · UI 4005
python3 scripts/app_map.py              # regenerar el mapa (el CI falla si está desactualizado)
python3 scripts/versions.py             # revisar la regla n/n-1 de las librerías (Q6)
scripts/test-emulator.sh ver todos      # 3 emuladores CON ventana: cliente, dueño y barbero (adb privado 5038)
scripts/test-emulator.sh start          # igual pero sin ventana (tests)
scripts/android-tests.sh                # tests instrumentados (SDK real + reglas) en ese emulador; requiere Firebase
scripts/e2e.sh                          # pruebas de punta a punta (Maestro, e2e/flows) en el emulador cliente; requiere Firebase
scripts/capturas-play.sh                # BR-5-b: capturas de Play con datos de demostración → ../diseno/play/negro-oro/capturas
scripts/lecturas.sh                     # ESC-1: lecturas de Firestore por recorrido de Maestro → build/lecturas.md
scripts/test-emulator.sh stop
adb -P 5038 -s emulator-5700 shell am start -n com.barberiashop.app.debug/com.barberia.app.ComponentGalleryActivity   # componentes en los 6 temas (solo debug)
./gradlew :app:assembleQa -PfirebaseEmulatorHost=localhost   # QA para teléfono físico (con adb reverse 9199 y 8085)
```

## Al cambiar algo
- Nueva pantalla, ruta, ViewModel, caso de uso, módulo o regla → `python3 scripts/app_map.py`.
- Cambia `design/haircuts/haircut_catalog.json`, `design/beards/beard_catalog.json` o sus íconos → `python3 scripts/haircuts.py` (regenera `Haircuts.kt` y `HaircutIcons.kt`). Si renombras un corte, deja el nombre anterior en su `"aliases"` (las citas guardan el nombre; el script no genera sin él).
- Nuevo módulo → usa los plugins `barberia.jvm.library` / `barberia.android.library` / `barberia.android.compose`.
- Nueva dependencia en Koin → `KoinGraphTest` debe seguir en verde.
- Enum usado como argumento de navegación → regla `-keep` en `app/proguard-rules.pro` y probar con `assembleQa`.

## Entorno local (Mac de Carlos)
- Todo lo de la barbería vive en `CarlosProjects/Barberia/`: `app/` (este repo), `backend-kotlin/` y `backend-python/`
  (prototipos de backend, sin uso en Spark), `diseno/` (MVP, mapa de flujos, `iconos/` exportados y `play/TheRoom-PlayStore`)
  y `respaldos/` (zips viejos). La llave de firma sigue en `~/keys/` (nunca en iCloud ni en el repo).
- Puertos 9099 y 8080 los usa otro proyecto: no cambiar los de `firebase.json`.
- Los emuladores Android `Rinde_*` son de otro proyecto. Para probar esta app usa uno propio
  (`Medium_Phone_API_36.0` = cliente, `Barberia_Dueno`, `Barberia_Barbero`; hasta 3 a la vez) y enciéndelos SIEMPRE con
  `scripts/test-emulator.sh ver todos`: con ventana (Carlos quiere verlos) y en un adb privado (5038; seriales
  `emulator-5700` cliente, `-5702` dueño, `-5704` barbero). Con ese adb: `adb -P 5038 -s emulator-5700 …`.
  No uses `connectedAndroidTest` (instala en todos los dispositivos): usa `scripts/android-tests.sh`.
