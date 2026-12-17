# Distribución de Chavito

La aplicación se compila al publicar una etiqueta como `v0.1.0` en este repositorio. El workflow ejecuta `assembleRelease`, pruebas y lint; firma el APK, crea una release de prueba y actualiza la página pública en `Telestas/chavito-descargas`. La página pública contiene el APK y el sitio, no el código fuente. Las releases del repositorio privado requieren acceso a GitHub.

El repositorio privado necesita estos secretos de Actions:

- `ANDROID_KEYSTORE_BASE64`: archivo del llavero codificado en base64.
- `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS` y `ANDROID_KEY_PASSWORD`: credenciales de firma.
- `PAGES_DEPLOY_KEY`: clave privada de despliegue con permiso de escritura únicamente en `Telestas/chavito-descargas`.

No publicar ni compartir estas credenciales. La misma clave de firma debe conservarse para todas las actualizaciones: cambiarla impediría actualizar la app instalada y podría obligar a desinstalarla, con pérdida de datos locales. Mantener una copia de seguridad segura del llavero y sus credenciales fuera del repositorio.

La primera etiqueta solo debe crearse tras configurar los secretos y verificar la firma. El número de versión Android se toma del número de ejecución de Actions y el nombre, de la etiqueta. El despliegue publica el APK en la página pública: no incluir datos reales en los archivos de distribución.
