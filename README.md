# Recordatorios

Aplicación Android nativa y personal para crear recordatorios con notificaciones puntuales.
Funciona sin conexión: no usa servidores, cuentas, Firebase, publicidad ni servicios de pago.

- **APK de depuración:** `app\build\outputs\apk\debug\app-debug.apk`
  (ruta completa: `C:\Users\RAUL\Desktop\Proyectos\App Notificaciones\app\build\outputs\apk\debug\app-debug.apk`)
- Paquete: `es.personal.recordatorios` · versión 1.0 · Android 8.0 (API 26) o superior · compilada contra Android 15 (API 35).

---

## 1. Instalar el APK en el teléfono

1. Copia `app-debug.apk` al teléfono (por USB, Google Drive, Telegram, etc.).
2. Ábrelo desde el gestor de archivos. HyperOS pedirá permitir **instalar apps de origen desconocido**
   para esa aplicación (gestor de archivos o navegador): acéptalo.
3. Si aparece el aviso de seguridad de Xiaomi («app no verificada»), pulsa **Instalar de todos modos**.
4. Abre **Recordatorios**, concede el permiso de notificaciones y entra en **Ajustes y ayuda**
   (icono de engranaje) para revisar los permisos (ver sección 4).
5. Pulsa **Crear recordatorio de prueba**, bloquea el teléfono y comprueba que el aviso llega a los 1-2 minutos.

Alternativa por USB (con la depuración USB activada en Opciones de desarrollador):

```powershell
C:\Users\RAUL\Android\Sdk\platform-tools\adb.exe install -r "app\build\outputs\apk\debug\app-debug.apk"
```

> **Actualizaciones:** el APK se firma con la clave `app/debug.keystore` incluida en el proyecto. Mientras
> se conserve ese archivo, las nuevas versiones se instalan encima sin perder los recordatorios.
> Si se pierde, habría que desinstalar la app (y se perderían los datos).

---

## 2. Compilar el proyecto

### Herramientas (ya instaladas en este equipo, en modo portátil, sin permisos de administrador)

| Herramienta | Ubicación |
|---|---|
| JDK 17 (Eclipse Temurin 17.0.21) | `C:\Users\RAUL\Android\jdk17` |
| Android SDK (platform 35, build-tools 35.0.0, platform-tools) | `C:\Users\RAUL\Android\Sdk` |
| Gradle 8.11.1 | se descarga automáticamente con el wrapper (`gradlew.bat`) |

En otro equipo: instala Android Studio (incluye JDK y SDK) y abre la carpeta del proyecto, o instala
un JDK 17 y las *command-line tools* del SDK y ajusta `local.properties` (`sdk.dir=...`).

### Comandos (PowerShell, desde la carpeta del proyecto)

```powershell
$env:JAVA_HOME = "C:\Users\RAUL\Android\jdk17"
$env:ANDROID_HOME = "C:\Users\RAUL\Android\Sdk"

.\gradlew.bat testDebugUnitTest   # pruebas unitarias
.\gradlew.bat assembleDebug       # genera app\build\outputs\apk\debug\app-debug.apk
.\gradlew.bat lintDebug           # análisis estático (informe en app\build\reports)
```

### Tecnologías y versiones

Kotlin 2.1.0 · Jetpack Compose (BOM 2024.12.01, Material 3 1.3.1) · Room 2.6.1 (KSP) ·
Lifecycle/ViewModel 2.8.7 · Navigation Compose 2.8.5 · AGP 8.7.3 · Gradle 8.11.1 (Kotlin DSL y
catálogo de versiones en `gradle/libs.versions.toml`). Son versiones estables y compatibles entre sí;
existen versiones más recientes, pero no se han actualizado para no introducir riesgos sin necesidad.

---

## 3. Arquitectura

MVVM sencillo con inyección de dependencias manual (`AppContainer`). La interfaz, la persistencia y la
programación de alarmas están en paquetes separados:

```
es.personal.recordatorios
├── RecordatoriosApp, AppContainer, MainActivity
├── domain/        Lógica pura, sin Android (100 % probada con tests unitarios)
│   ├── RepeatType, ReminderSchedule
│   ├── NextOccurrenceCalculator   ← cálculo de la próxima ejecución
│   └── ReminderValidator
├── data/          Persistencia (Room)
│   ├── Reminder (entidad), Converters, ReminderDao, AppDatabase
│   └── ReminderRepository (implementa ReminderStore)
├── scheduling/    Alarmas y notificaciones
│   ├── ReminderManager            ← coordina BD + alarmas + notificaciones
│   ├── AndroidAlarmScheduler      ← AlarmManager (implementa AlarmScheduling)
│   ├── ReminderNotifier           ← canal y notificaciones (implementa ReminderNotifications)
│   └── receivers/  ReminderAlarmReceiver, NotificationActionReceiver, SystemEventsReceiver
├── system/        PermissionChecker, SystemSettings (accesos a ajustes, incluidos los de Xiaomi)
└── ui/            Compose: list/, edit/, settings/, snooze/, components/, theme/, format/
```

### Flujo de un recordatorio

1. **Guardar** (pantalla de edición → `ReminderManager.save`): valida, calcula la próxima ocurrencia,
   la guarda en Room y programa una alarma exacta con `setExactAndAllowWhileIdle`.
2. **La alarma salta** → `ReminderAlarmReceiver` (usa `goAsync()`) → `ReminderManager.handleAlarm`:
   muestra la notificación y, si el recordatorio se repite, calcula la siguiente ocurrencia y programa
   **una nueva alarma exacta** (no se usan alarmas repetitivas inexactas).
3. **Acciones de la notificación:** *Hecho*, *Posponer 5 min* y *Posponer…* (diálogo con 5, 10 o
   30 minutos; Android solo admite 3 botones por notificación). Pulsar la notificación abre el recordatorio.
4. **Reinicio / cambio de hora / cambio de zona / actualización de la app / cambio del permiso de alarmas
   exactas** → `SystemEventsReceiver` → `ReminderManager.rescheduleAll`. También se ejecuta al abrir la
   app, para recuperar alarmas que el sistema haya borrado.

### Decisiones importantes para la fiabilidad

- **Hora local de pared.** La próxima ocurrencia se guarda como `LocalDateTime` (sin zona) y se convierte
  a instante solo al programar la alarma. Un recordatorio de las 08:00 sigue sonando a las 08:00 tras
  cambiar de zona horaria o de horario de verano.
- **Horario de verano.** Si la hora no existe (p. ej. 02:30 el día que se adelanta el reloj) suena una
  hora después (03:30); si existe dos veces (día que se retrasa), suena solo la primera vez.
- **Meses de distinta longitud.** Cada ocurrencia mensual/anual se calcula desde la fecha de inicio:
  el día 31 suena el 28/29 de febrero, el 30 de abril y vuelve al 31 en marzo. El 29 de febrero anual
  suena el 28 en años no bisiestos.
- **Sin duplicados.** Cada alarma lleva una clave con la ocurrencia concreta; el receptor la compara con
  la base de datos y descarta alarmas obsoletas o repetidas. Además, hay un único identificador de
  notificación por recordatorio y todas las operaciones se serializan con un `Mutex`.
- **Avisos vencidos** (teléfono apagado, app detenida, cambio de hora): se muestra **un único aviso
  atrasado por recordatorio** («Aviso atrasado · programado para …») y se programa la siguiente
  ocurrencia futura, sin repetir todos los avisos perdidos. Un recordatorio único vencido pasa a *Completado*.
- **Permisos de alarmas exactas.** Android 12: `SCHEDULE_EXACT_ALARM`. Android 13+: `USE_EXACT_ALARM`
  (pensado para apps de recordatorios y concedido automáticamente). Si aun así no hay permiso, se usa una
  alarma inexacta y la app lo advierte.

### Estados en la pantalla principal

- **Próximos:** activos, ordenados por su próxima ejecución (incluye los pospuestos, con su etiqueta).
- **Desactivados:** ordenados por la ejecución que tendrían si se activaran.
- **Completados:** recordatorios únicos que ya avisaron. Para reutilizarlos, edítalos con una fecha nueva.

---

## 4. Configurar HyperOS (Poco X6 5G)

HyperOS restringe mucho las apps en segundo plano. La pantalla **Ajustes y ayuda** de la app muestra el
estado de cada permiso y abre directamente cada ajuste. Los nombres pueden variar ligeramente según la versión.

1. **Notificaciones:** Ajustes → Notificaciones y Centro de control → Notificaciones de apps →
   Recordatorios → activa *Mostrar notificaciones*, *Notificaciones flotantes*, *Pantalla de bloqueo* y el sonido.
2. **Ahorro de batería:** Ajustes → Aplicaciones → Administrar aplicaciones → Recordatorios →
   Ahorro de batería → **Sin restricciones**.
3. **Inicio automático:** en esa misma pantalla, activa **Inicio automático**. Sin él, HyperOS no entrega
   el aviso de arranque y los recordatorios no se reprograman tras reiniciar hasta que abras la app.
4. **Alarmas exactas:** Ajustes → Aplicaciones → Permisos especiales → Alarmas y recordatorios →
   Recordatorios → Permitir (en Android 13+ suele estar ya concedido).
5. **Optimización de batería de Android:** desde la app, botón *Configurar* → *Permitir*.
6. **Pantalla de bloqueo:** Recordatorios → Otros permisos → *Mostrar en pantalla de bloqueo*, para poder
   usar *Posponer…* sin desbloquear.
7. **Opcional:** en la vista de apps recientes, mantén pulsada la tarjeta de Recordatorios y pulsa el
   candado para que no se cierre al limpiar la memoria.
8. Evita el **Ahorro de batería extremo** y no uses **Forzar detención** con esta app.

La app no intenta saltarse ninguna restricción: solo comprueba permisos y abre las pantallas de ajustes
para que el usuario decida.

---

## 5. Pruebas realizadas

**Ejecutadas de verdad en este equipo:**

- `testDebugUnitTest`: **64 pruebas unitarias, 0 fallos** (JVM, sin dispositivo):
  - `NextOccurrenceCalculatorTest` (37): una vez (futuro, pasado, minuto actual), diario (cambio de día,
    de año, medianoche, 29 de febrero), semanal, días personalizados (L-X-V, un solo día, inicio futuro,
    sin días), mensual (31 → 28/29 de febrero, → 30 de abril, vuelta al 31, años después), anual
    (29 de febrero en años no bisiestos y bisiestos), horario de verano (hueco y solapamiento en
    Europe/Madrid, 23 h reales entre dos avisos de las 08:00) y cambio de zona horaria.
  - `ReminderValidatorTest` (7): título vacío, fecha pasada, minuto actual, días vacíos, errores múltiples.
  - `ReminderManagerTest` (20, con dobles en memoria): programación, alarma recibida dos veces (un solo
    aviso), alarma obsoleta tras editar, único que se completa, desactivado/eliminado ignorados, alarma
    con retraso, posponer y «Hecho», activar/desactivar, reinicio, avisos vencidos sin repetición, cambio
    de zona horaria y aviso de alarmas inexactas.
- `assembleDebug`: compilación correcta y APK generado y firmado (verificado con `apksigner` y `aapt2`).
- `lintDebug`: 0 errores. Las advertencias restantes solo indican que existen versiones más nuevas de
  algunas dependencias.

**No realizadas:** la app **no se ha ejecutado en un dispositivo ni en un emulador** (no había ningún
teléfono conectado y no se instaló un emulador). No se ha comprobado aún en el Poco X6 5G la interfaz, la
entrega de notificaciones con la pantalla bloqueada ni el comportamiento tras reiniciar. Usa el botón
*Crear recordatorio de prueba* para comprobarlo.

### Prueba manual recomendada en el teléfono

1. Revisa todos los permisos en *Ajustes y ayuda*.
2. Crea un recordatorio de prueba, bloquea el teléfono y espera el aviso.
3. Prueba *Hecho*, *Posponer 5 min* y *Posponer…* (10 o 30 minutos).
4. Crea un recordatorio para dentro de 10 minutos, reinicia el teléfono y comprueba que llega.
5. Cierra la app desde recientes (sin forzar la detención) y comprueba que los avisos siguen llegando.

---

## 6. Limitaciones conocidas

- **Forzar detención:** Android cancela todas las alarmas de la app y no le permite volver a ejecutarse
  hasta que el usuario la abra. Los recordatorios se reprograman (y se muestran los vencidos) al abrirla.
- **Inicio automático de Xiaomi:** si está desactivado, el sistema no avisa a la app al reiniciar; las
  alarmas se recuperan al abrir la app. Android no permite comprobar este ajuste desde la app.
- **Reposo profundo (Doze):** Android limita la frecuencia de alarmas de una misma app; si varios
  recordatorios coinciden en el mismo minuto con el teléfono en reposo, alguno podría llegar con algo de retraso.
- **No molestar** y **Ahorro de batería extremo** pueden silenciar o retrasar los avisos.
- Varias repeticiones perdidas con el teléfono apagado generan un único aviso atrasado por recordatorio.
- El selector de fecha usa el idioma del sistema para los nombres de meses y días.
- El APK es de depuración (sin minificar, ~10 MB). Funciona igual, pero no está optimizado para publicarse.
