# Mis gastos — MVP Android

Aplicación nativa Android en Java para registrar gastos personales, administrar un presupuesto semanal, fotografiar tickets, y sincronizar gastos/presupuestos por cuenta de Firebase.

## Funcionalidades

- Registro e inicio de sesión con Firebase Authentication (correo y contraseña).
- CRUD local de gastos: agregar, listar, editar (toca un gasto) y eliminar (mantén pulsado).
- Categoría inicial «General» y presupuesto semanal.
- Base de datos SQLite con Room: `Expense`, `Category` y `Budget` relacionados mediante claves foráneas. Incluye una tabla interna de borrados pendientes para mantener eliminaciones al sincronizar.
- Sincronización manual con Cloud Firestore, aislada por UID autenticado; propaga también los borrados y presupuestos.
- Cámara del dispositivo para capturar un ticket. La imagen se cifra antes de conservarse.
- Revisión diaria en segundo plano con WorkManager y notificación al alcanzar el 80 % del presupuesto semanal.
- Cifrado AES-256-GCM de importes, descripciones, rutas y fotografías; clave del dispositivo en Android Keystore.
- Formato de moneda `es-MX`; estados visibles de carga y error.

## Requisitos

- Android Studio reciente, Android SDK 35 y JDK 17.
- Un proyecto Firebase con **Authentication > Email/Password** y Cloud Firestore habilitados.
- Un emulador o dispositivo Android 8.0 o posterior (API 26+); cámara para capturar tickets.

## Configuración e instalación

1. Abre en Android Studio la carpeta `gastos-personales-android` y acepta la sincronización de Gradle.
2. En Firebase Console, registra una aplicación Android con el ID `com.example.gastos`, habilita correo/contraseña y crea una base Firestore.
3. Copia `local.properties.example` como `local.properties` en la raíz y completa la ruta del SDK, la API key, el App ID, el Project ID y el Sender ID de Firebase. No subas `local.properties` ni `google-services.json`.
4. Publica las reglas de [firestore.rules](./firestore.rules) en Firebase Console. Impiden leer o modificar documentos de otras cuentas.
5. Ejecuta la aplicación desde Android Studio. Crea una cuenta; la sincronización está disponible con conexión a Internet. Para compilar desde terminal se requiere Gradle 8.7 y JDK 17: `gradle :app:assembleDebug`.

Sin los valores de Firebase configurados, la aplicación se compila, pero el inicio de sesión/sincronización no estarán habilitados. Los datos locales quedan asociados a la clave Android Keystore del dispositivo; borrar los datos de la app o cambiar de dispositivo sin sincronizar antes puede impedir recuperarlos.

## Stack y dependencias

- Java 17 y Android SDK.
- AndroidX Room 2.6.1 (SQLite/ORM), Firebase Auth y Firestore (servicios web), WorkManager 2.9.1 (notificaciones programadas), AndroidX AppCompat/Activity y AndroidX Core (permisos/FileProvider).
- No se guardan tokens en preferencias propias: Firebase SDK administra credenciales y renovación de sesión.

## Seguridad y alcance

La base de datos local guarda los campos monetarios/descriptivos cifrados con AES-GCM; Android Keystore protege la clave. Los tickets se cifran antes de persistirlos en el almacenamiento privado de la aplicación. Android backup está desactivado para evitar respaldar datos cuya clave es propia del dispositivo. La comunicación con Firebase usa el transporte TLS del SDK; los datos sincronizados son legibles por el servicio y quedan sujetos al cifrado y controles del proveedor, **no** son cifrado de extremo a extremo. Las reglas Firestore restringen el acceso al propietario autenticado.

La captura de tickets es local; no se suben imágenes ni se implementó OCR. El MVP usa una única categoría inicial. Las notificaciones se revisan diariamente (WorkManager no garantiza ejecución a una hora exacta) y requieren permiso en Android 13+.

## Control de versiones y publicación

El proyecto incluye el historial Git local con `main`, `develop`, `feature/login`, `feature/camera-sync`, `hotfix/ignore-local-env` y `hotfix/email-input-type`. `feature/login` se integró localmente a `develop` con una auto-revisión documentada en [docs/revision-feature-login.md](./docs/revision-feature-login.md). Los commits describen cambios reales del MVP.

No hay un remoto GitHub configurado ni se publicó un repositorio/PR en una cuenta externa desde este entorno. Para entregar públicamente, crea un repositorio vacío en tu cuenta y configura su URL como `origin`; publica `main`, `develop` y las ramas de trabajo. Después abre el PR `feature/login` → `develop` y adjunta la revisión existente. No compartas tokens ni credenciales.

## Documentación

- [Reporte técnico (fuente)](./docs/reporte-tecnico.md)
- [Reporte técnico HTML](./docs/reporte-tecnico.html)
- [Auto-revisión de feature/login](./docs/revision-feature-login.md)
- [Reporte técnico PDF](./docs/reporte-tecnico.pdf)
