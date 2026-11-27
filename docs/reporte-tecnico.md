# Reporte técnico — Mis gastos

## 1. Objetivo y stack

MVP de gestión de gastos personales para Android, implementado con Java 17. Room persiste datos en SQLite; Firebase Authentication autentica usuarios y Cloud Firestore sincroniza gastos/presupuestos; Camera intent captura tickets; WorkManager comprueba el límite semanal y genera una notificación local. AndroidX Core proporciona compatibilidad con permisos y acceso seguro a archivos.

## 2. Diagrama de clases

```mermaid
classDiagram
    class MainActivity {
      +onCreate()
      -authenticate(email, password, create)
      -loadExpenses()
      -saveExpense(expense, amount, description)
      -deleteExpense(expense)
      -captureReceipt()
      -syncExpenses(user)
      -showBudgetDialog()
    }
    class AppDatabase {
      +expenseDao()
      +categoryDao()
      +budgetDao()
      +syncDeletionDao()
    }
    class ExpenseDao {
      +getAllWithCategory()
      +insert(expense)
      +update(expense)
      +delete(expense)
    }
    class Expense {
      +id: long
      +syncId: String
      +categoryId: long
      +amountCipher: String
      +descriptionCipher: String
      +occurredAt: long
      +updatedAt: long
    }
    class Category {
      +id: long
      +name: String
    }
    class Budget {
      +id: long
      +categoryId: long
      +weeklyLimitCipher: String
      +updatedAt: long
    }
    class Crypto {
      +encrypt(text)
      +decrypt(ciphertext)
      +encryptReceipt(file)
    }
    class ExpenseSync {
      +sync(uid, database, executor, callback)
    }
    class BudgetNotificationWorker {
      +doWork()
    }
    AppDatabase --> ExpenseDao
    Expense "*" --> "1" Category : categoryId
    Budget "*" --> "1" Category : categoryId
    MainActivity --> AppDatabase
    MainActivity --> Crypto
    MainActivity --> ExpenseSync
    MainActivity --> BudgetNotificationWorker : WorkManager
```

## 3. Modelo de datos

| Entidad | Campos principales | Relaciones / propósito |
|---|---|---|
| `Category` | `id`, `name` | Categoría para clasificar; el MVP precarga «General». |
| `Expense` | `id`, `syncId`, `categoryId`, `amountCipher`, `descriptionCipher`, `receiptPathCipher`, `occurredAt`, `updatedAt` | Muchos gastos pertenecen a una categoría. Importe, descripción y ruta se cifran antes de guardar. `syncId` UUID evita colisiones entre instalaciones. |
| `Budget` | `id`, `categoryId`, `weeklyLimitCipher`, `updatedAt` | Presupuesto semanal asociado a una categoría. |
| `SyncDeletion` | `syncId` | Tombstone local para propagar una eliminación aunque el dispositivo estuviera sin conexión. |

Room crea claves foráneas con borrado restrictivo para evitar dejar gastos o presupuestos huérfanos. CRUD local de gastos completo: insert, lista con categoría, update y delete; las eliminaciones pendientes se transmiten al sincronizar.

## 4. Seguridad y privacidad

1. **Cifrado en reposo:** AES/GCM/NoPadding con IV aleatorio y etiqueta de autenticación. La clave AES se crea y guarda en Android Keystore, no en código, preferencias ni base de datos. Se cifran importes/descripciones/rutas y los bytes del ticket antes de conservarlos.
2. **Credenciales:** Firebase SDK administra el inicio de sesión y los tokens; no se copian tokens a almacenamiento propio. Configuración específica del proyecto se lee desde `local.properties`, excluido por `.gitignore`.
3. **Autorización en nube:** las reglas Firestore permiten acceso únicamente cuando `request.auth.uid` coincide con el propietario de la ruta `users/{userId}`. El transporte del SDK usa TLS. Los valores que se suben a Firestore no tienen cifrado de extremo a extremo y el servicio puede leerlos; aplicar reglas y limitar/restringir la API key es obligatorio.
4. **Backups:** `allowBackup=false`; la clave es propia del dispositivo. Desinstalar la app o cambiar de dispositivo sin completar una sincronización puede hacer irrecuperables los datos locales cifrados.
5. **Validación:** correo electrónico, longitud mínima de contraseña, importe positivo/finito con límite y descripción requerida de máximo 120 caracteres. Los errores de persistencia, autenticación, captura y sincronización se presentan explícitamente.
6. **Archivos y cámara:** FileProvider no exportado, URI con concesión temporal; ticket cifrado en almacenamiento privado de la app. Imágenes no se envían a la nube.

## 5. Estados, notificaciones y límites

La interfaz presenta estados de carga y errores de persistencia/autenticación/sincronización. WorkManager revisa diariamente los gastos de los últimos siete días y notifica al llegar al 80 % del presupuesto; la ejecución es periódica, no exacta. Android 13+ requiere permiso de notificaciones. OCR no está incluido. La sincronización es manual y requiere red; conflictos usan `updatedAt` y los UUID sincronizan entre instalaciones.

## 6. Instalación y verificación

Revisar el `README.md`: Android Studio, SDK 35, JDK 17 y configuración de Firebase son prerrequisitos. La carpeta de trabajo original no incluía Android SDK/Gradle ni una configuración Firebase, por lo que la compilación/ejecución integrada debe verificarse en Android Studio tras configurar dichos requisitos.
