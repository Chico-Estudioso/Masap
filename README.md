# Masap

Suite de plugins para WhatsApp, sin root y sin anuncios. Es una app Android que lee
las notificaciones de WhatsApp y ofrece funciones extra que se activan o desactivan
una por una.

## Estado actual (v0.1)

- **Núcleo de plugins**: registro de plugins, activar/desactivar y reparto de
  notificaciones. Un fallo en un plugin no afecta a los demás.
- **Plugin "Mensajes borrados"**: guarda cada mensaje que llega por notificación.
  Cuando WhatsApp avisa con "Se eliminó este mensaje" (o su versión en inglés u
  otros idiomas), busca el original guardado, lo marca como borrado y muestra un
  aviso. La pestaña "Borrados" muestra la lista.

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
│   └── deleted/
│       └── DeletedMessagesPlugin.kt
├── service/
│   └── MasapNotificationListener.kt
└── ui/
    ├── MainActivity.kt
    ├── PluginsTab.kt
    ├── DeletedTab.kt
    └── theme/Theme.kt
```

## Añadir un plugin

1. Crea una clase que implemente `MasapPlugin` en `plugins/<nombre>/`.
2. Haz algo en `onNotification(event, context)`.
3. Regístrala en `MasapApp.onCreate()` con `PluginManager.getInstance(this).register(...)`.

## Compilar

Requisitos: JDK 17 y Android SDK (API 35, build-tools 35.0.0).

```bash
./gradlew assembleDebug
```

El APK queda en `app/build/outputs/apk/debug/app-debug.apk`.
