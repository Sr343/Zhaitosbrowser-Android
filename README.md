# Zhaitos Browser Mobile · 0.1.0-alpha01

Proyecto Android independiente. No reemplaza ni modifica Zhaitos 147 para Windows ni la página de recuperación. Usa el archivo original `zhaid.jpg` como icono y en la interfaz.

## Alcance de esta alfa

- Kotlin y Jetpack Compose, interfaz oscura con barra inferior.
- GeckoView 162.0.20261214154921, un runtime por proceso y una sesión por pestaña.
- Búsqueda en DuckDuckGo, atrás, adelante, recarga y progreso de carga.
- Hasta 12 pestañas; las privadas no se incluyen en el historial ni en la restauración que guarda la app. Las normales se restauran por URL, no con su pila de navegación. La restauración abre las pestañas restantes al seleccionarlas.
- Favoritos e historial locales con borrado individual, hasta 300 entradas por lista. No hay sincronización ni almacenamiento de contraseñas.
- Android 9+ como mínimo configurado, ARM64 para teléfonos y x86_64 para emulador. No se ha comprobado en dispositivos.

## Obtener la APK de prueba

Usa un repositorio separado para Android. Sube el contenido de `Zhaitos-Mobile/` a la raíz del repositorio, incluidos `.github/workflows/android.yml`, `app/` y los archivos Gradle. Si GitHub no deja subir `.github`, crea el archivo `.github/workflows/android.yml` en la web y pega el contenido del ZIP. En Actions, ejecuta **Compilar Zhaitos Android**. Si termina correctamente, descarga el artefacto **Zhaitos-Mobile-APK-debug**, descomprímelo e instala `app-debug.apk` en un equipo de prueba. El flujo no publica releases ni usa secretos.

Local: JDK 17, Android SDK 36, Build Tools 35.0.0 y Gradle 8.13. No se incluye Gradle Wrapper. Abre esta carpeta en Android Studio con esa distribución de Gradle o ejecuta `gradle :app:assembleDebug :app:lintDebug` desde la raíz.

## Verificación y criterios de avance

Aquí se ejecutaron 12 pruebas JVM del intérprete de direcciones (`bash tests/check.sh`). No se compiló la aplicación Android ni se ejecutó GeckoView en un teléfono. Antes de distribuirla, ejecutar CI y probar:

1. Abrir dos sitios HTTPS, hacer una búsqueda, ir atrás/adelante y recargar.
2. Abrir 12 pestañas, comprobar el límite, cambiar y cerrar pestañas; reiniciar y verificar restauración por URL.
3. Visitar una URL de prueba en una pestaña privada y confirmar que no aparezca en historial ni en pestañas restauradas. Verificar cookies y separación de sesiones en un dispositivo real.
4. Guardar y quitar un favorito; reiniciar y confirmar persistencia. Revisar teclado, rotación y ancho de pantalla pequeño.

## Siguientes integraciones del proyecto completo

| Bloque | Trabajo pendiente | Criterio de aceptación |
|---|---|---|
| Descargas y permisos | Usar la respuesta de Gecko y el almacenamiento de Android; no repetir peticiones con credenciales fuera del motor | Guardar, cancelar y abrir un archivo de prueba; denegar cámara y micrófono sin romper la navegación |
| Rust y bloqueo | Incorporar el código fuente validado de Windows 147, compilar `.so` ARM64/x86_64 con NDK, y validar el puente JNI; evaluar una WebExtension integrada para interceptar solicitudes y aplicar CSS | Pruebas de equivalencia con reglas reales, sin afirmar que el delegado de navegación bloquea todos los recursos |
| Supabase | Validar esquema y políticas RLS en entorno de prueba; empezar por favoritos y resolver conflictos y borrados antes de activar escrituras | Crear, editar y borrar un favorito entre Windows y Android sin duplicados ni pérdida de datos |
| Privacidad y publicación | Android Keystore para claves, revisar dependencias y permisos, pruebas en dispositivos y firma de APK | Instalación y actualización sin pérdida de datos; no usar la APK debug como release estable |

Referencias técnicas: documentación de GeckoView (Firefox Source Docs) y Android Gradle Plugin 8.13 (Android Developers). No se incluyó la DLL de Windows ni se reconstruyó el núcleo Rust desde versiones antiguas.
