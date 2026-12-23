# Chavito

App Android (Kotlin + Jetpack Compose) para guardar tarjetas bancarias y consultar su saldo mediante códigos USSD de Transfermóvil. Todo es local: sin servidor y sin permiso de internet.

## Stack

- Kotlin, Jetpack Compose, MVVM, navegación de Compose (una sola Activity)
- Room + SQLCipher (base de datos cifrada)
- Android Keystore + BiometricPrompt
- minSdk 26 (Android 8.0), targetSdk la última estable
- Paquete base: `cu.chavito`

## Comandos

```bash
# Compilar
./gradlew assembleDebug

# Instalar en dispositivo o emulador conectado
./gradlew installDebug

# Pruebas unitarias
./gradlew testDebugUnitTest

# Pruebas instrumentadas (requiere dispositivo)
./gradlew connectedDebugAndroidTest

# Lint
./gradlew lint

# Limpiar
./gradlew clean

# Ver logs de la app
adb logcat -s Chavito

# Abrir la app
adb shell am start -n cu.chavito/.MainActivity

# Generar APK de release (firmado con el keystore local)
./gradlew assembleRelease
```

Antes de dar una tarea por terminada, ejecutar `./gradlew assembleDebug`, `./gradlew testDebugUnitTest` y `./gradlew lint`.

## Estructura

```
app/src/main/java/cu/chavito/
├── data/        Room: entidades, DAO, repositorios
├── ussd/        UssdManager, UssdFlow, parser de saldo
├── security/    Keystore, biometría, bloqueo de app
├── ui/          Pantallas Compose y tema
└── MainActivity.kt
```

## Modelo de datos

- **Card**: id, alias, bank, last4, cardNumber, ussdFlowId
- **BalanceQuery**: id, cardId, balance, rawResponse, timestamp, success
- **UssdFlow**: id, steps (lista de pasos), balanceRegex

## Reglas importantes

### Seguridad
- Guardar el número completo únicamente en la base de datos cifrada y no registrarlo en logs. En las listas, mostrar solo `last4`.
- Nunca guardar el PIN de Transfermóvil en texto plano. Por defecto lo teclea el usuario en cada consulta. Si se guarda, solo con Android Keystore y autenticación biométrica.
- No añadir el permiso `INTERNET`, ni librerías de analítica o crash reporting que envíen datos fuera del teléfono.
- No registrar en logs saldos, PIN ni respuestas USSD completas en builds de release.

### USSD
- Los códigos y pasos de USSD **no se escriben fijos en el código**: viven como datos (`UssdFlow`) editables, porque ETECSA puede cambiar los menús.
- Usar `TelephonyManager.sendUssdRequest` (API 26+). Requiere el permiso `CALL_PHONE` en tiempo de ejecución, con explicación clara al usuario.
- Soportar doble SIM: permitir elegir la SIM de ETECSA con `createForSubscriptionId`.
- No inventar códigos USSD. Si no se conocen, dejar el flujo vacío y pedirlos al desarrollador.
- Guardar siempre la respuesta cruda (`rawResponse`) para poder depurar el parser.

### Código
- Una pantalla = un ViewModel con `StateFlow<UiState>`.
- Corrutinas para todo lo asíncrono; nada de bloqueo en el hilo principal.
- Los textos de la interfaz en `strings.xml` (español por defecto).
- Interfaz simple: pocas pantallas, botones grandes, mensajes de error claros.
- Pruebas unitarias para el parser de saldo y los repositorios.

## Pantallas

1. Bloqueo (huella o PIN de Chavito)
2. Inicio: lista de tarjetas con último saldo, hora y botón "Consultar"
3. Agregar o editar tarjeta
4. Detalle de tarjeta: historial y gráfico simple de saldos
5. Ajustes: cambiar PIN, editar flujos USSD, borrar todos los datos

## Hoja de ruta

1. Proyecto base, tema y navegación
2. Room con CRUD de tarjetas
3. UssdManager y un flujo de prueba con una tarjeta
4. Parser, historial y pantalla de detalle
5. Seguridad (biometría, cifrado) y pulido
6. Pruebas en varios teléfonos y publicación en Apklis