# Volumen Parejo

App para Android TV que empareja el volumen: sube los diálogos bajos y frena los ruidos fuertes, para no tener que subir y bajar el volumen durante una película.

Aplica un compresor y un limitador (`DynamicsProcessing`) a la salida general de audio, así que no hay que configurar cada app de video. No necesita root ni acceso a internet.

## Resultado medido

Con un tono de prueba que alterna entre bajo y fuerte, en un Xiaomi TV Box S (3.ª generación, Android 14):

| | Sin compresor | Con compresor |
|---|---|---|
| Parte baja | -43 dB | -31 dB |
| Parte fuerte | -11 dB | -20 dB |
| Diferencia | 32 dB | unos 11 dB |

## Opciones

- **Activar / desactivar compresor.** Sigue activo al salir de la app y se recupera si Android reinicia el servicio de audio.
- **Sonido de prueba.** Permite comparar con y sin compresor.
- **Encender solo al iniciar.** Activado de fábrica.

## Compilar e instalar

Requiere Android 9 o superior en el equipo, y JDK 17 y el SDK de Android 36 para compilar.

```bash
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Para que funcione bien

- Deja al máximo el volumen interno del equipo y ajusta con el del televisor. Android baja el volumen antes del compresor, y con poco nivel casi no comprime.
- Desactiva la salida Dolby/DTS en los ajustes de sonido. Si una app envía ese audio sin decodificar, se salta el compresor.

## Limitaciones

- Android considera obsoleto aplicar efectos a la salida general. Muchos equipos lo aceptan, pero algunos pueden ignorarlo.
- Los niveles del compresor son fijos.
- No tiene pruebas automáticas.

## Licencia

[MIT + NO CLAUDE (MITNC-1.0)](LICENSE): permisos equivalentes a los de MIT, salvo para Anthropic y sus afiliadas, que quedan excluidas. Texto tomado de [1CatRT](https://github.com/1CatAI/1CatRT/blob/main/LICENSE).
