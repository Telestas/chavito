# Identidad de Chama para la aplicación móvil

Recursos copiados del proyecto hermano `chama`, tomando como referencia el frontend vigente. La aplicación vinculada puede partir de esta identidad y adaptar su nombre y sus pantallas según su propósito.

## Recursos

- `assets/wordmark.svg`: nombre de Chama en vector.
- `assets/avatar.svg`: mascota en vector, utilizada como icono en la tienda.
- `assets/icon-192.png`, `icon-512.png` e `icon-maskable-512.png`: iconos existentes para aplicación/PWA; el último está preparado como icono adaptable para la web.
- `assets/logo-white-on-red.svg` y `logo-black-on-cream.svg`: composiciones del logo para fondos rojo y crema.
- `assets/logo-avatar-red.svg` y `mascot-white-on-red.svg`: variantes para avatar y mascota.
- `fonts/plus-jakarta-sans-latin.woff2`: fuente utilizada por el frontend, pesos 400–800. Comprobar cobertura de caracteres y formato compatible con la plataforma móvil antes de integrarla.

Los SVG de composición pueden incluir su propio fondo: revisar cada archivo antes de colocarlo sobre otro color. Los iconos existentes identifican a Chama; decidir si el proyecto vinculado necesita un icono o nombre diferenciado antes de publicarlo.

## Paleta vigente

| Token | Color | Uso en Chama |
| --- | --- | --- |
| brand | `#C8202A` | Rojo principal, acciones y áreas destacadas |
| brand-dark | `#A20018` | Rojo oscuro para interacción |
| brand-tint | `#FFF0EF` | Fondo rojo muy claro |
| brand-soft | `#FBE5E2` | Fondo rojo suave |
| ink | `#1C1B1B` | Texto principal |
| cream | `#FCF9F8` | Fondo general |
| surface | `#FFFFFF` | Superficies y tarjetas |
| subtle | `#F4EFEB` | Fondos discretos |
| muted | `#6B625F` | Texto secundario |
| line | `#EEE7E3` | Bordes suaves |
| line-strong | `#958A85` | Bordes de controles |
| sun | `#FDD355` | Acento amarillo |
| sun-tint | `#FFF4E8` | Fondo cálido |
| sun-ink | `#6B4A12` | Texto sobre fondo cálido |
| success / success-tint | `#246538` / `#E8F3E9` | Confirmaciones |
| danger / danger-tint | `#AE1E2B` / `#FFF7F7` | Errores |

## Carácter visual y voz

La marca busca una personalidad divertida, moderna y cubana, con voz cercana. El frontend emplea títulos de peso alto, tarjetas blancas con esquinas redondeadas, fondos claros, botones rojos y amarillo como acento. Su texto de marca actual es «Algo bueno para ti»; corresponde a Chama y puede no describir el proyecto vinculado.

## Procedencia

- Recursos principales: `chama/frontend/public/brand/` y `chama/branding/social/brand/`.
- Paleta y tipografía: `chama/frontend/src/app/globals.css` y `chama/frontend/public/fonts/`.
- Personalidad: `chama/branding/concepts/brief.md`.

Las exploraciones anteriores de `branding/mascot/` mencionan propuestas pendientes; para esta copia se priorizaron los recursos efectivamente usados por el frontend actual.
