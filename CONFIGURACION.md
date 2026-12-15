# Configuración y desarrollo

Esta guía explica cómo preparar Puestito en un entorno local, configurar sus servicios y ejecutar compilaciones y pruebas.

## Requisitos

- Android Studio y Android SDK 37.
- JDK 25; el proyecto fija esta versión para el daemon de Gradle.
- Node.js para las pruebas de reglas de Firestore.
- Firebase CLI para desplegar reglas e índices.

## Obtener el proyecto

```bash
git clone https://github.com/JosliBlue/puestito.git
cd puestito
```

También podés abrir el repositorio directamente desde Android Studio.

## Firebase

1. Crea un proyecto de Firebase y registra una app Android con el identificador `com.josliblue.puestito`.
2. Descarga `google-services.json` y guárdalo en `app/google-services.json`. El archivo está excluido de Git.
3. Habilita Google como proveedor de autenticación y configura Cloud Firestore.
4. Para Google Sign-In en una versión firmada, registra en Firebase la huella SHA-1 del certificado de firma y actualiza `google-services.json`.

La huella SHA-1 se usa para la configuración de Google Sign-In; no reemplaza la firma del APK. No subas keystores ni contraseñas al repositorio.

## Cloudinary

Configura el nombre de la cuenta y el preset de carga en `app/src/main/java/com/josliblue/puestito/data/fotos/CloudinaryConfig.kt`. La app usa un preset sin firma. No incluyas el API Secret ni el API Key en el código.

## Compilar la app

Desde la raíz del proyecto:

```bash
./gradlew assembleDebug
./gradlew testDebugUnitTest
```

En Windows, reemplaza `./gradlew` por `.\gradlew.bat`.

El APK de depuración queda en `app/build/outputs/apk/debug/`.

## Pruebas de reglas de Firestore

Las pruebas usan el emulador local de Firestore:

```bash
cd firebase-tests
npm install
npm test
```

## Desplegar reglas e índices

Selecciona el proyecto de Firebase correspondiente antes de desplegar:

```bash
firebase use <ID_DEL_PROYECTO>
firebase deploy --only firestore
```

El despliegue publica las reglas y los índices configurados en `firebase.json`.

## Preparar una versión release

Antes de distribuir la app:

1. Configura una firma release con tu propio keystore y conserva sus contraseñas fuera del repositorio.
2. Registra en Firebase la huella del certificado usado para firmar si Google Sign-In estará habilitado.
3. Incrementa `versionCode` para cada actualización publicada.
4. Ejecuta las comprobaciones:

```bash
./gradlew assembleRelease
./gradlew lintRelease
```

La configuración actual del proyecto todavía no define una firma release y `lintRelease` informa errores en la implementación de vibración. Resolvé ambos puntos antes de distribuir la app.

## Datos y seguridad

- Las reglas de `firestore.rules` limitan la lectura y escritura al UID autenticado. Las pruebas están en `firebase-tests/reglas.test.js`.
- `google-services.json` se guarda localmente en `app/` y está excluido de Git.
- Conserva el keystore y sus contraseñas fuera del repositorio.
- Cloudinary usa un preset sin firma. Nunca incluyas el API Secret ni el API Key en la aplicación.
