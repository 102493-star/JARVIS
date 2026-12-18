# JARVIS para Android (prototipo v0.1)

Asistente por voz siempre activo: burbuja flotante, responde a "Jarvis", te llama "señor",
dice la hora y el clima, abre apps y lee tus notificaciones.

## Cómo probarlo
1. Instala **Android Studio** y abre esta carpeta (File > Open > Jarvis). Espera a que sincronice Gradle.
2. Abre `local.properties` (créalo si no existe) y agrega:
       ANTHROPIC_API_KEY=tu_clave
       DEFAULT_CITY=Ciudad de México
   La clave se obtiene en console.anthropic.com.
3. En tu celular: Ajustes > Acerca del teléfono > toca 7 veces "Número de compilación" >
   Opciones de desarrollador > activa "Depuración USB". Conéctalo por cable y pulsa Run ▶.
4. En la app concede los 4 pasos (micrófono, ventana flotante, notificaciones, batería)
   y pulsa ACTIVAR JARVIS.

## Uso
- Di "Jarvis, ¿qué clima hace?", "Jarvis abre Spotify", "Jarvis, ¿qué hora es?",
  "Jarvis, léeme mis mensajes".
- Si dices solo "Jarvis", responde "Dígame, señor" y escucha la orden.
- Toca la burbuja para hablarle sin decir la palabra. Mantenla presionada para apagarlo.
- Colores de la burbuja: azul = esperando, verde = escuchando orden, naranja = pensando/hablando.

## Limitaciones conocidas de este prototipo
- La palabra "Jarvis" se detecta con el reconocedor de Android (reinicia en bucle). Funciona, pero gasta
  más batería y puede sonar un pitido. Siguiente paso: Porcupine u openWakeWord (detección local).
- La clave de API está dentro de la app: SOLO para uso personal. Para publicar, hace falta un servidor intermedio.
- Aún no incluye: correos (Gmail API) ni verificación de tu voz.
- Algunos fabricantes (Xiaomi, Huawei, Samsung) matan servicios en segundo plano: desactiva el ahorro de batería para Jarvis.

## Hoja de ruta
- [x] Voz, LLM, hora, clima, abrir apps, notificaciones, burbuja
- [ ] Wake word local (Porcupine / openWakeWord)
- [ ] Gmail (OAuth)
- [ ] Verificación de voz (solo obedece al dueño)
- [ ] Servidor intermedio + ajustes + Google Play
