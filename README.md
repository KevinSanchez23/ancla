# Ancla

Bloqueador de apps para Android, libre y sin internet. Si intentas abrir una app bloqueada, Ancla te
muestra una pantalla de bloqueo.

- **Sesiones:** bloquea las apps que elijas durante el tiempo que quieras.
- **Horarios:** bloquea automáticamente a ciertas horas y días, ya sea solo las apps elegidas o todas
  excepto las que permitas.

Teléfono, Ajustes, la pantalla de inicio y los teclados nunca se bloquean.

## Privacidad

Ancla usa el Servicio de Accesibilidad solo para saber qué app se abre. No puede leer el contenido de
la pantalla y no tiene permiso de internet. Todo se guarda en el teléfono.

## Compilar

Necesitas Android Studio con el SDK de Android 17 (API 37). Desde la terminal hace falta Java 17 o superior.

```
./gradlew testDebugUnitTest assembleDebug
```

El APK queda en `app/build/outputs/apk/debug/`. Funciona en Android 10 o superior.

## Licencia

[GPL-3.0](LICENSE)
