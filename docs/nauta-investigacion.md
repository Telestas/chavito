# Recarga Nauta: revisión de Transfermóvil 1.260416

Revisión estática del APK local; no se ha ejecutado ninguna recarga ni verificado el comportamiento de la red. Las clases indicadas son nombres ofuscados de esta versión y pueden cambiar.

## Datos de la solicitud

En `PqTzgaEYF6.enviarUSSD`, la recarga ordinaria construye los campos, en este orden: usuario Nauta, tipo de cuenta, importe, moneda de tarjeta, móvil de confirmación, cuenta de origen y un valor final `1`. La operación usa el servicio `59` y pasa por `FBsQzP3Zfj.actionCallUSSDBack`. El importe se convierte desde un `float` a texto, por lo que puede contener un punto decimal.

La pantalla contempla una ruta distinta para USSD parcial; este análisis no demuestra que ambas rutas sean intercambiables. El código también contempla Nauta Hogar, cuyo flujo no se ha comprobado aquí.

## Campos de texto

La rutina `rDEl7rW1aN.code` separa los campos numéricos de los no numéricos. Pasa los primeros al codificador numérico y los segundos a `kR22DOzTiB.getCodes`; después vuelve a intercalar los resultados en el orden original. La última rutina convierte cada carácter mediante el diccionario `EKB7Plln4L`. Esto también afecta a un importe que incluya punto decimal: no se puede tratar toda la solicitud como campos enteros con el codificador actual de Chavito.

El diccionario contiene 87 caracteres, incluidos letras, dígitos, punto, guion bajo y arroba. Se añadió `NautaTextEncoding` y se compararon sus 87 entradas con el diccionario extraído de la APK. Dos mensajes completos con datos ficticios se codificaron con la APK instalada en el teléfono y coincidieron con Chavito: incluyen ambos tipos de cuenta, importe decimal, ausencia o presencia de móvil y una cuenta de 16 dígitos. Se conservaron como pruebas unitarias. Esto no verifica la aceptación por el banco ni todos los casos posibles.

## Cuenta de origen

`Agg55uYctq` inicializa `cuentaOrigen` con `0000`. En `validateSelectionAccounts`, según la opción elegida, puede mantener la selección por moneda, usar `miCuentaSeleccion` o tomar una cuenta escrita por el usuario y quitarle los guiones. En la selección de una cuenta registrada, el evento de la lista obtiene `MCBank.getCuenta()` y lo guarda en `miCuentaSeleccion`; esa selección asigna cero a `monedaTarjeta`. El código de formato de la pantalla opera sobre 16 caracteres. Falta confirmar cómo interpreta el banco la cuenta enviada y la compatibilidad con las tarjetas registradas en Chavito.

En Chavito, `Card` guarda un número completo opcional y los últimos cuatro dígitos. Elegir una tarjeta en la interfaz no demuestra por sí solo que esa cuenta vaya a ser debitada: la implementación debe determinar el identificador requerido, validar que esté disponible y enviar explícitamente la opción correcta. No debe inferirse a partir del alias ni de los últimos cuatro dígitos.

## Pendientes antes de habilitar el envío

- Verificar la correspondencia entre las opciones visibles y los valores de tipo de cuenta y moneda, y el formato de los campos opcionales.
- Comparar la codificación completa con la APK mediante ejemplos locales sin datos reales, incluidos usuario con dígitos e importe decimal.
- Comprobar la selección de cuenta de Metropolitano y el flujo con más de una cuenta.
- Verificar respuesta y confirmación bancaria en un dispositivo y una línea reales, sin reintentos automáticos ante resultado incierto.
