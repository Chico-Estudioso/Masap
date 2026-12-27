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

## Cómo funciona

- No es un WhatsApp modificado. No se instala aparte ni toca la app oficial.
- Usa el permiso de acceso a notificaciones de Android
  (`NotificationListenerService`) y escucha las notificaciones de `com.whatsapp`
  y `com.whatsapp.w4b`.
- Solo guarda lo que llega **después** de activar el permiso. No hay historial
  anterior.
- Necesita que WhatsApp muestre la vista previa del mensaje en la notificación.
- No puede capturar mensajes "ver una vez". Eso necesitará la fase 2 (módulo con
  root).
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
