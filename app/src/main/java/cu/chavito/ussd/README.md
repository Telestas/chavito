# Respuestas observadas de autenticación en Metropolitano

Las respuestas se observaron en pruebas en un teléfono con PAGOxMOVIL. No indican que otros estados, bancos o dispositivos respondan igual. No registrar el PIN ni la solicitud USSD completa.

| Situación | Respuesta USSD observada | SMS de PAGOxMOVIL observado | Interpretación |
| --- | --- | --- | --- |
| La sesión ya estaba autenticada | «Usted ya se encuentra autenticado en el sistema.» | Sin confirmación de un SMS asociado a esta prueba. | La respuesta USSD informa que ya existe una sesión autenticada. |
| Autenticación solicitada después de desconectarse | «Su solicitud esta siendo procesada, espere un sms con los datos solicitados y detalles de la transaccion realizada.» | En una captura anterior se observó: «Usted se ha autenticado en la plataforma de pagos moviles, en el Banco Metropolitano, puede comenzar a utilizar nuestros servicios de pagos a traves del movil». No se ha verificado que corresponda al mismo intento que esta respuesta USSD. | USSD confirma que se procesa la solicitud, no el resultado final. El SMS observado informa de autenticación exitosa. |
| PIN incorrecto | No se capturó una respuesta USSD asociada de forma verificable. | El usuario informó: «Banco Metropolitano: Clave incorrecta Error de autenticacion, intente nuevamente. Si persiste el problema, contacte con su proveedor de servicios.» | El SMS informa de un fallo de autenticación. No se conoce la respuesta USSD de ese intento. |

La respuesta USSD de solicitud en procesamiento no permite distinguir por sí sola una autenticación nueva exitosa de un fallo posterior. Para prescindir de los SMS hace falta identificar otra respuesta USSD que confirme el resultado, o una operación posterior cuyo resultado permita verificar la sesión. No se ha comprobado que exista tal respuesta para todos los casos.

Una posible comprobación es repetir la autenticación una vez después de recibir la respuesta de procesamiento: ya se observó que, con una sesión activa, puede responder que el usuario está autenticado. Falta verificar si esto funciona de forma consistente tras una autenticación nueva y qué ocurre cuando la primera solicitud falla. No repetir automáticamente con una credencial incorrecta, ya que podría consumir intentos de autenticación; una respuesta de procesamiento o la ausencia de respuesta sigue dejando el resultado sin confirmar.
