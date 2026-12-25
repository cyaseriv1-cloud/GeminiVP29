# Gemini VP29 (Android 8.0+ / Smartwatch)

Aplicación Android ultraligera (*WebView wrapper*) diseñada específicamente para usar **Google Gemini Pro** en el smartwatch **WATCH VP29** (Android 8.0+, `minSdk 26`).

## Características
- **Ultraligera:** sin librerías pesadas ni pestañas de navegador.
- **Sesión persistente:** mantiene iniciada tu cuenta de Google / Gemini Pro.
- **Cámara giratoria y galería:** al tocar *Adjuntar / Cámara* dentro de Gemini, permite tomar fotos directamente con la cámara del reloj o elegir desde galería.
- **Micrófono:** permiso de audio integrado para dictar preguntas.
- **Botón físico *Return*:** navega hacia atrás dentro del chat antes de salir de la app.
- **Compilación automática en la nube:** incluye `.github/workflows/build-apk.yml` para generar el archivo `app-debug.apk` en GitHub Actions sin necesidad de tener Android Studio instalado.

## Cómo descargar el APK desde GitHub
1. Sube este proyecto a tu repositorio de GitHub.
2. Ve a la pestaña **Actions** en GitHub y espera a que termine **Build Gemini VP29 APK**.
3. Descarga el artefacto **Gemini-VP29-APK** (`app-debug.apk`).
4. Instálalo en tu WATCH VP29 (por Bluetooth, cable USB/ADB o navegador).
