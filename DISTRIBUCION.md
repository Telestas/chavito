# Distribución de Chavito

Al publicar una etiqueta como `v0.1.0`, el workflow compila la aplicación, ejecuta las pruebas y lint, firma el APK y publica una release de prueba. También despliega la página de descarga y el APK en GitHub Pages desde este mismo repositorio.

El repositorio necesita estos secretos de Actions:

- `ANDROID_KEYSTORE_BASE64`: archivo del llavero codificado en base64.
- `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS` y `ANDROID_KEY_PASSWORD`: credenciales de firma.

No publicar ni compartir estas credenciales. La misma clave de firma debe conservarse para todas las actualizaciones: cambiarla impediría actualizar la app instalada y podría obligar a desinstalarla, con pérdida de datos locales. Mantener una copia de seguridad segura del llavero y sus credenciales fuera del repositorio.

Para publicar una versión, crea y sube una etiqueta válida: `git tag v0.1.0` y `git push origin v0.1.0`. El número de versión Android se toma del número de ejecución de Actions y el nombre, de la etiqueta. La página y el APK son públicos.
