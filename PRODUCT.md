# Product

<!-- impeccable:product-schema 1 -->

## Platform

android

## Product Purpose

Chavito organiza tarjetas bancarias y está destinada a consultar saldos mediante Transfermóvil. La primera versión guarda alias, banco y número de tarjeta en el dispositivo.

## Capabilities and Constraints

La app es local, sin permiso de internet ni analítica. Las tarjetas se guardan cifradas con Room y SQLCipher. La consulta USSD, el parser y el bloqueo aún no están implementados. Mostrar los números enmascarados fuera del formulario de edición y no inventar códigos o saldos.

## Brand Commitments

Proyecto vinculado a Chama; assets y paleta en `branding/chama/`. El usuario proporcionó referencias de apps financieras oscuras con tarjetas apiladas y superficies gráficas.

## Evidence on Hand

`COMMAND.md` describe la hoja de ruta y restricciones; la interfaz actual vive en `app/src/main/java/cu/chavito/ui/`.
