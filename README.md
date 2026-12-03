![OnePlusDesk Cover](docs/oneplusdesk-cover.jpg)

# OnePlusDesk

Aplicación de modo escritorio estilo Samsung DeX para **OnePlus 15 (OxygenOS / ColorOS 17 · Android 15–17)** conectado a monitores externos por USB-C a HDMI (DisplayPort Alt Mode), construida **100% con APIs públicas oficiales del SDK de Android (Nivel 1: sin root, sin Shizuku, sin ADB)**.

## Stack técnico
- **Lenguaje:** Kotlin
- **UI:** Jetpack Compose + Material 3 (tema oscuro con acento rojo OnePlus `#EB0028`)
- **Build:** Gradle Kotlin DSL + Version Catalog (`minSdk = 31`, `targetSdk = 35`, `compileSdk = 35`)
- **Persistencia:** Jetpack DataStore Preferences
- **Arquitectura:** MVVM (`data`, `display`, `service`, `ui/phone`, `ui/desktop`, `viewmodel`)

## Funcionalidades principales
- Detección multi-monitor en tiempo real (`DisplayManager`) con diagnóstico de flags (`NativeDesktop`, `3rdPartyApps`, `Presentation`, `0x808b`).
- Proyección en segundo plano sobre uno o varios monitores externos (`DesktopOverlayService` + `DisplayOverlayWindow`) manteniendo el teléfono libre.
- Captura oficial de mouse USB y teclado físico (`View.requestPointerCapture`) + trackpad táctil integrado con cursor virtual multi-monitor.
- Motor de ventanas flotantes movibles/redimensionables con apps integradas (Navegador Web HTTPS, Bloc de Notas, Calculadora y Archivos) como respaldo cuando ColorOS bloquea `launchDisplayId`.
- Barra de tareas de `52dp` con Menú Inicio buscable por teclado, apps fijadas, notificaciones en tiempo real (`NotificationListenerService`), volumen multimedia, red, batería y reloj.

## Compilación y pruebas
```bash
./gradlew testDebugUnitTest assembleDebug
```
