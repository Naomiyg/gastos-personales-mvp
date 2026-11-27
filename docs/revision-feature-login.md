# Auto-revisión — feature/login → develop

**Alcance:** flujo de autenticación con correo/contraseña de Firebase Authentication y pantalla principal que conecta la sesión con el CRUD local, presupuesto, cámara y sincronización.

## Revisión

| Comprobación | Resultado |
|---|---|
| Valida formato del correo y contraseña de al menos seis caracteres antes de llamar al SDK | Conforme |
| Permite registro e inicio de sesión; el SDK administra la sesión y renovación de credenciales | Conforme |
| No almacena ni registra contraseñas o tokens en preferencias propias | Conforme |
| No incluye credenciales del proyecto; Firebase se configura en `local.properties`, excluido por Git | Conforme |
| Informa errores de autenticación al usuario y mantiene visible el estado de carga | Conforme |
| Ejecuta lecturas/escrituras Room en un executor y valida importes/descripciones antes de guardar | Conforme |
| Espera la confirmación de las escrituras de Firestore antes de indicar sincronización completa | Conforme |
| Cifra el ticket capturado antes de conservarlo y no lo sube a Firestore | Conforme |
| Firestore restringe lectura/escritura al UID autenticado | Conforme, al publicar `firestore.rules` |

## Observaciones y límites conocidos

- El proyecto Firebase del usuario aún debe configurarse y sus reglas deben desplegarse antes de probar servicios remotos.
- La API key de Firebase identifica el proyecto, no sustituye las reglas de autorización. Deben configurarse también restricciones apropiadas en Firebase Console.
- No se simula una aprobación independiente: esta es una auto-revisión documentada, no una revisión de GitHub.

**Decisión:** apto para integrar tras configurar Firebase y probar registro, inicio/cierre de sesión, CRUD, captura, sincronización y reglas con una cuenta de prueba.
