# Gemini VP29 (WebView Ultra-Ligero + Tema Oscuro)

Aplicación Android ultraligera (*WebView wrapper*) diseñada específicamente para usar tu cuenta **Google AI Plus / Pro** (`gemini.google.com`) en el smartwatch **WATCH VP29** (Android 8.0+, `minSdk 26`).

## Características
- **Cuenta web completa (Plus / Pro):** usa tu suscripción e historial real sin depender de API keys.
- **Tema oscuro siempre activado:** fondo `#000000`, barras negras y `color-scheme: dark` por defecto en `gemini.google.com` (no toca `accounts.google.com` para evitar bloqueos de login).
- **Márgenes seguros para el WATCH VP29:** evita que las esquinas redondeadas recorten los botones.
- **Optimizado para Android 8:**
  - Bloqueo de analíticas, `play.google.com/log` y fuentes web pesadas (`fonts.googleapis.com`, `fonts.gstatic.com`).
  - Sin animaciones, transiciones, sombras ni desenfoques en `gemini.google.com`.
  - Limpieza automática de caché ante poca RAM (`onTrimMemory`) y de fotos temporales al iniciar.
- **Cámara giratoria y galería en calidad 100% original** (sin compresión).
- **Micrófono** integrado para dictar preguntas.
- **Botón físico *Return*** configurado para retroceder dentro del chat.

## Cómo descargar el APK
Entra a la pestaña **Actions** en GitHub, abre la última compilación en verde ✅ y descarga **`Gemini-VP29-APK`**.

> *Nota:* La variante 100% nativa con API key se conserva en el historial de Git (commit `0239ee4`).
