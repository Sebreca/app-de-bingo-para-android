# app-de-bingo-para-android

**Mi Bingo**: app de Android para organizar partidas de bingo de 75 bolas. Funciona sin internet.

- Tómbola digital animada con sonido y voz, o tablero para marcar las bolas de una tómbola física.
- Cartones al azar con código, vista previa y descarga en JPG a la galería.
- Aviso automático del ganador y su código: 4 esquinas, L, X, horizontal, vertical y cartón lleno.

## Compilar

Requiere JDK 17 o superior y el SDK de Android 35 (o Android Studio).

```
./gradlew assembleDebug        # APK de prueba
./gradlew testDebugUnitTest    # pruebas
```

Para un APK release firmado, crea `keystore.properties` en la raíz (git lo ignora) con
`storeFile`, `storePassword`, `keyAlias` y `keyPassword`. Usa siempre la misma clave: Android no
permite actualizar una app instalada con otra distinta.
