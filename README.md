# Masap

Suite de plugins para WhatsApp, sin root y sin anuncios. Es una app Android que lee
las notificaciones de WhatsApp y ofrece funciones extra que se activan o desactivan
una por una.

## Estado actual

- **Núcleo de plugins**: registro de plugins, activar/desactivar, reparto de
  notificaciones y configuración por plugin. Un fallo en un plugin no afecta a
  los demás.
- **Plugin "Mensajes borrados"**: guarda cada mensaje que llega por notificación.
  Cuando WhatsApp avisa con "Se eliminó este mensaje" (o su versión en inglés u
  otros idiomas), busca el original guardado, lo marca como borrado y muestra un
  aviso. La pestaña "Borrados" muestra la lista.
- **Plugin "Guardador de estados"**: el usuario elige la carpeta oculta
  `.Statuses` de WhatsApp con el selector de carpetas de Android. Al volver a
  Masap, copia a la galería (`Pictures/Masap Estados` y `Movies/Masap Estados`)
  los estados nuevos que haya en esa carpeta.
- **Plugin "Historial de editados"**: compara cada mensaje que llega con el
  guardado para el mismo chat, remitente y hora. Si el texto cambió, guarda el
  texto anterior y el nuevo, y muestra un aviso. La pestaña "Editados" muestra
  el historial. Es experimental: depende de que WhatsApp conserve la hora del
  mensaje al editarlo.
- **Plugin "Bloqueo con PIN"**: pide un PIN de 4 a 6 dígitos al abrir Masap.
  El PIN se guarda como hash (SHA-256), no en texto plano. Al salir de la app
  se vuelve a bloquear.

Mínimo de Android: 10 (API 29).

## Fase 2: módulo LSPosed (con root)

Masap tiene un segundo módulo aparte, `xposed/`, que se instala como módulo de
LSPosed y trabaja dentro de WhatsApp. No es parte de la app sin root. Ofrece:

- **Ver una vez sin límite**: el mensaje de ver una vez se puede abrir más de
  una vez; WhatsApp no lo marca como visto.
- **Ocultar "escribiendo..." y "grabando..."**: no se envía el aviso de que
  estás escribiendo ni grabando audio.
- **Ocultar última vez y "en línea"**: no se envía tu cambio de presencia.
- **Ocultar ticks azules**: no se envía la confirmación de lectura. Los ticks
  grises de entrega no se tocan en esta versión.
- **Conservar estados borrados**: si alguien borra su estado, sigue visible en
  tu teléfono.

Los ganchos usan DexKit para encontrar métodos internos de WhatsApp por sus
textos, porque los nombres cambian en cada versión. Si WhatsApp cambia esos
textos, el gancho falla y se registra en el log de LSPosed con el prefijo
`Masap:`.

### Actualizar cuando cambie WhatsApp

Todos los textos y nombres que buscan los ganchos están en un solo archivo:
`xposed/src/main/java/com/masap/xposed/HookTargets.kt`. Cada gancho prueba los
valores de su lista en orden y usa el primero que encuentra algo, así que para
arreglar un gancho roto basta con añadir el texto nuevo al principio de la lista
correspondiente, sin tocar el código del gancho.

Pasos:

1. Abre WhatsApp con la versión nueva, revisa el log de LSPosed con el prefijo
   `Masap:` y mira qué gancho falló.
2. Busca en el APK de WhatsApp el texto nuevo (por ejemplo con jadx) y añádelo a
   la lista del archivo `HookTargets.kt`.
3. Sube `versionCode` y `versionName` en `xposed/build.gradle.kts`.
4. Compila (`./gradlew :xposed:assembleDebug`) e instala el APK nuevo.

La app "Masap Fase 2" abre una pantalla con interruptores (todos activados por
omisión). Al cambiar uno, fuerza la detención de WhatsApp y ábrelo de nuevo.

### Compilar el módulo

```bash
./gradlew :xposed:assembleDebug
```

El APK queda en `xposed/build/outputs/apk/debug/xposed-debug.apk`.

### Qué se necesita para probarlo

1. Un teléfono con **root** y **LSPosed** instalado y activo (Zygisk o Riru).
2. Instalar `app-debug.apk` (Masap) y `xposed-debug.apk` (Masap Fase 2).
3. En LSPosed, activar el módulo "Masap Fase 2" y marcar el alcance
   **WhatsApp** (`com.whatsapp`) y/o **WhatsApp Business** (`com.whatsapp.w4b`).
4. Forzar la detención de WhatsApp y abrirlo de nuevo.
5. Probar con un segundo teléfono o cuenta:
   - Enviar una foto o video de "ver una vez" y abrirlo dos veces.
   - Escribir y ver desde el otro teléfono si aparece "escribiendo...".
   - Revisar si el otro teléfono ve tu "última vez" u "en línea".
   - Leer un mensaje y ver si los ticks azules no aparecen en el otro teléfono.
   - Publicar un estado desde la otra cuenta, borrarlo y ver si sigue visible.
6. Revisar el log de LSPosed con el prefijo `Masap:` para ver qué ganchos se
   instalaron y cuáles fallaron.

Este módulo **no se probó en un dispositivo real** (no hay root ni LSPosed en el
entorno de compilación). Depende de los textos internos de WhatsApp, así que
puede romperse con actualizaciones. Usa una cuenta secundaria para las pruebas
por el riesgo de bloqueo.

## Cómo funciona

- No es un WhatsApp modificado. No se instala aparte ni toca la app oficial.
- Usa el permiso de acceso a notificaciones de Android
  (`NotificationListenerService`) y escucha las notificaciones de `com.whatsapp`
  y `com.whatsapp.w4b`.
- Solo guarda lo que llega **después** de activar el permiso. No hay historial
  anterior.
- Necesita que WhatsApp muestre la vista previa del mensaje en la notificación.
- La app sin root no puede capturar mensajes "ver una vez" ni cambiar la
  privacidad. Eso lo hace el módulo de la fase 2 (con root y LSPosed).
- El guardador de estados solo ve los estados que WhatsApp ya guardó en
  `.Statuses` (es decir, los que ya viste). Al cambiar de carpeta se reinicia la
  lista de archivos copiados, pero no se borra lo que ya está en la galería.

## Estructura

```
app/src/main/java/com/masap/app/
├── MasapApp.kt                  Registro de plugins y canales de notificación
├── core/
│   ├── MasapPlugin.kt           Contrato de plugin y modelos de evento
│   ├── PluginContext.kt         Recursos compartidos con los plugins
│   └── PluginManager.kt         Núcleo: registro, estado activo y reparto
├── data/
│   └── MasapDatabase.kt         SQLite local (mensajes capturados)
├── plugins/
│   ├── deleted/
│   │   └── DeletedMessagesPlugin.kt
│   ├── edited/
│   │   └── EditedMessagesPlugin.kt
│   ├── pin/
│   │   └── PinLockPlugin.kt
│   └── status/
│       └── StatusSaverPlugin.kt
├── service/
│   └── MasapNotificationListener.kt
└── ui/
    ├── MainActivity.kt
    ├── PluginsTab.kt
    ├── DeletedTab.kt
    ├── EditedTab.kt
    ├── Format.kt
    ├── PinDialogs.kt
    └── theme/Theme.kt

xposed/src/main/java/com/masap/xposed/
├── MasapXposed.kt               Entrada LSPosed: carga la configuración y los ganchos
├── DexFinder.kt                 Búsqueda de clases/métodos de WhatsApp con DexKit
├── HookTargets.kt               Textos de búsqueda de los ganchos (fáciles de actualizar)
├── ModulePrefs.kt               Nombres de preferencias y claves
├── SettingsActivity.kt          Pantalla de interruptores del módulo
└── hooks/
    ├── ViewOnceHook.kt          Ver una vez sin límite
    ├── TypingHook.kt            Ocultar escribiendo/grabando
    ├── LastSeenHook.kt          Ocultar última vez/en línea
    ├── TicksHook.kt             Ocultar ticks azules
    └── StatusAntiRevokeHook.kt  Conservar estados borrados
```

## Añadir un plugin

1. Crea una clase que implemente `MasapPlugin` en `plugins/<nombre>/`.
2. Haz algo en `onNotification(event, context)` o en `onForeground(context)`.
3. Si necesita configuración, devuélvela en `setup(context)` usando `PluginSetup`.
4. Regístrala en `MasapApp.onCreate()` con `PluginManager.getInstance(this).register(...)`.

## Compilar

Requisitos: JDK 17 y Android SDK (API 35, build-tools 35.0.0).

```bash
./gradlew assembleDebug
```

El APK queda en `app/build/outputs/apk/debug/app-debug.apk`.
