# Recordatorios

Aplicación Android para gestionar tareas y recordatorios personales. El objetivo del proyecto es tener una app sencilla que permita apuntar tareas, programar avisos y recibir notificaciones incluso cuando el móvil está bloqueado.

Funciona completamente sin conexión a Internet y no necesita cuentas, servidores externos ni servicios de pago.

## Funcionalidades

### Tareas

- Añadir, editar, completar y eliminar tareas sin fecha ni avisos.
- Recuperar tareas completadas o borrarlas todas a la vez.
- Reordenar manteniendo pulsada una tarea y arrastrándola.
- Deslizar a la izquierda para eliminar, con opción de deshacer.

### Recordatorios

- Crear, editar y eliminar recordatorios.
- Programar recordatorios únicos o recurrentes.
- Repeticiones diarias, semanales, mensuales, anuales y días personalizados.
- Activar y desactivar recordatorios.
- Recibir notificaciones con la aplicación cerrada.
- Posponer avisos durante 5, 10 o 30 minutos.
- Marcar recordatorios como completados desde la notificación.
- Recuperar los recordatorios después de reiniciar el dispositivo.
- Almacenamiento local de los datos.

## Tecnologías utilizadas

| Tecnología | Uso |
|---|---|
| Kotlin | Lenguaje principal |
| Jetpack Compose | Interfaz gráfica |
| Material 3 | Diseño de la aplicación |
| Room | Base de datos local |
| AlarmManager | Programación de alarmas |
| ViewModel | Gestión del estado |
| Navigation Compose | Navegación entre pantallas |
| Gradle | Compilación y dependencias |
| JUnit | Pruebas unitarias e instrumentadas |

La aplicación utiliza una arquitectura MVVM y es compatible con Android 8.0 o superior.

## Instalación

Para instalar la aplicación no es necesario tener Android Studio.

El APK no se incluye en el repositorio. Se genera con `.\gradlew.bat assembleRelease` y queda en:

`app/build/outputs/apk/release/app-release.apk`

1. Copiar el APK al teléfono mediante USB, Google Drive o cualquier otro método de transferencia de archivos.
2. Abrir el archivo desde el gestor de archivos del móvil.
3. Permitir la instalación de aplicaciones de origen desconocido si Android lo solicita.
4. Instalar y abrir la aplicación.
5. Conceder los permisos necesarios desde el apartado **Ajustes y ayuda**.

Una vez instalada, se puede eliminar el archivo APK del teléfono.

### Actualizar la aplicación

Para actualizarla basta con generar un nuevo APK e instalarlo sobre la versión anterior.

Es importante conservar la misma clave de firma (`app/debug.keystore`) para poder actualizar la aplicación sin perder los datos almacenados. No hay que desinstalar la versión anterior, y cada versión nueva debe aumentar `versionCode` en `app/build.gradle.kts`.

La versión 2.0 añade la tabla de tareas mediante una migración de Room que conserva los recordatorios de la 1.0.

## Configuración de permisos

Para que las notificaciones funcionen correctamente en segundo plano, es recomendable revisar los permisos del dispositivo.

La aplicación dispone de un apartado de **Ajustes y ayuda** desde el que se puede consultar el estado de los permisos y acceder a su configuración.

### Xiaomi, Poco y HyperOS

En estos dispositivos es especialmente importante configurar los siguientes ajustes:

| Ajuste | Configuración |
|---|---|
| Notificaciones | Permitidas |
| Notificaciones flotantes | Activadas |
| Notificaciones en pantalla de bloqueo | Activadas |
| Sonido | Activado |
| Ahorro de batería | Sin restricciones |
| Inicio automático | Activado |
| Alarmas exactas | Permitidas |
| Mostrar en pantalla de bloqueo | Permitido |

Para configurar estos permisos:

- **Notificaciones:** Ajustes → Notificaciones → Notificaciones de aplicaciones → Recordatorios.
- **Batería:** Ajustes → Aplicaciones → Administrar aplicaciones → Recordatorios → Ahorro de batería → Sin restricciones.
- **Inicio automático:** Ajustes → Aplicaciones → Permisos → Inicio automático en segundo plano.
- **Alarmas exactas:** Ajustes → Aplicaciones → Permisos especiales → Alarmas y recordatorios.
- **Pantalla de bloqueo:** Información de la aplicación → Otros permisos → Mostrar en pantalla de bloqueo.

También se puede bloquear la aplicación mediante el candado de la pantalla de aplicaciones recientes para evitar que se cierre al limpiar la memoria.

Los nombres de los ajustes pueden variar dependiendo de la versión de Android o HyperOS.

## Ejecutar el proyecto en local

### Requisitos

- JDK 17.
- Android SDK 35.
- Android Studio (recomendado).
- Gradle Wrapper, incluido en el proyecto.

### Desde Android Studio

1. Clonar o descargar el repositorio.
2. Abrir la carpeta del proyecto con Android Studio.
3. Esperar a que Gradle descargue las dependencias.
4. Seleccionar un emulador o conectar un dispositivo Android.
5. Ejecutar la aplicación.

Para utilizar un dispositivo físico desde Android Studio es necesario activar la depuración USB.

### Desde la terminal

Si no se utiliza Android Studio, configurar las variables de entorno con las rutas correspondientes a la instalación de Java y Android SDK.

Ejemplo en PowerShell:

```powershell
$env:JAVA_HOME = "C:\ruta\al\jdk17"
$env:ANDROID_HOME = "C:\ruta\al\Android\Sdk"
```

También puede ser necesario configurar la ruta del SDK en el archivo `local.properties`.

Generar el APK:

```powershell
.\gradlew.bat assembleRelease   # optimizado
.\gradlew.bat assembleDebug     # depuración
```

Ejecutar las pruebas unitarias:

```powershell
.\gradlew.bat testDebugUnitTest
```

Ejecutar las pruebas instrumentadas en un emulador (`connectedAndroidTest` desinstala la aplicación al terminar; así se conservan sus datos):

```powershell
.\gradlew.bat assembleDebug assembleDebugAndroidTest
adb install -r app\build\outputs\apk\debug\app-debug.apk
adb install -r -t app\build\outputs\apk\androidTest\debug\app-debug-androidTest.apk
adb shell am instrument -w es.personal.recordatorios.test/androidx.test.runner.AndroidJUnitRunner
```

Comprobar posibles problemas en el código:

```powershell
.\gradlew.bat lintDebug
```

Instalar la aplicación en un dispositivo conectado mediante USB:

```powershell
.\gradlew.bat installDebug
```

## Estructura del proyecto

```text
es.personal.recordatorios/
├── domain/
├── data/
├── scheduling/
│   └── receivers/
├── system/
└── ui/
    ├── home/
    ├── tasks/
    ├── list/
    ├── edit/
    ├── settings/
    ├── snooze/
    ├── components/
    ├── format/
    └── theme/
```

- `domain`: validación de recordatorios y cálculo de las próximas repeticiones.
- `data`: entidades, repositorios y acceso a la base de datos Room.
- `scheduling`: programación de alarmas y gestión de notificaciones.
- `receivers`: recepción de alarmas, acciones de notificaciones y eventos del sistema.
- `system`: comprobación de permisos y acceso a los ajustes de Android.
- `ui`: pantallas y componentes de la interfaz.

## Cómo funciona

Cuando se crea un recordatorio, la aplicación guarda sus datos en Room y programa una alarma mediante `AlarmManager`.

Al llegar la hora programada, se muestra una notificación desde la que se puede completar o posponer el recordatorio.

Si el recordatorio es recurrente, se calcula automáticamente la siguiente fecha y se programa una nueva alarma.

La aplicación también tiene en cuenta situaciones como:

- Cambios de hora y zona horaria.
- Meses con diferente número de días.
- Años bisiestos.
- Reinicios del dispositivo.
- Recordatorios vencidos mientras el teléfono estaba apagado.
- Prevención de notificaciones duplicadas.

Los recordatorios se organizan en tres apartados: próximos, desactivados y completados.

## Pruebas

Resultados de las pruebas realizadas durante el desarrollo:

| Prueba | Resultado |
|---|---|
| Cálculo de repeticiones | 37 pruebas superadas |
| Validación de recordatorios | 7 pruebas superadas |
| Gestión de recordatorios y alarmas | 20 pruebas superadas |
| Nombres de tareas | 3 pruebas superadas |
| Migración, datos y pantalla de tareas (emulador) | 18 pruebas superadas |
| Actualización de la 1.0 a la 2.0 (emulador) | Correcta |
| Compilación del APK | Correcta |
| Análisis estático (Lint) | 0 errores |

En total, se han superado 67 pruebas unitarias y 18 instrumentadas.

Queda pendiente completar las pruebas de funcionamiento en dispositivos físicos.

### Comprobación manual

Para comprobar que la aplicación funciona correctamente:

1. Revisar los permisos desde Ajustes y ayuda.
2. Crear un recordatorio de prueba.
3. Bloquear el teléfono y esperar a recibir la notificación.
4. Comprobar las opciones de completar y posponer.
5. Crear otro recordatorio y reiniciar el dispositivo antes de que suene.
6. Comprobar que los avisos llegan con la aplicación cerrada y sin conexión a Internet.

## Limitaciones

- Forzar la detención de la aplicación cancela las alarmas hasta que se vuelve a abrir.
- El ahorro de batería extremo puede retrasar las notificaciones.
- El modo No molestar puede silenciar los avisos.
- En dispositivos Xiaomi y Poco es recomendable activar el inicio automático.
- Android puede retrasar algunas alarmas cuando el dispositivo está en reposo profundo.
- Si se pierden varias repeticiones mientras el teléfono está apagado, se genera un único aviso atrasado por recordatorio.
- El APK está optimizado, pero se firma con la clave de depuración del proyecto, por lo que no está preparado para Google Play.

## Información del proyecto

- Versión: 2.0.
- Android mínimo: 8.0 (API 26).
- Android SDK de compilación: 35.
- Paquete: `es.personal.recordatorios`.

## Autor

Desarrollado por como proyecto personal para aprender desarrollo de aplicaciones Android con Kotlin
[GitHub](https://github.com/RaulValAlc) · [Portfolio](https://raulvalalc.netlify.app/) · [LinkedIn](https://www.linkedin.com/in/rvaleroalc)
