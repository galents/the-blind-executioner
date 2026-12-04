# The Blind Executioner

**Minecraft Java 1.16.5** · **Forge 36.2.34** · **JDK 8**

Mod para Minecraft Java Edition 1.16.5 con Forge. Si un cuervo presencia uno de tus pecados y logra escapar, puede desencadenar un juicio. El Verdugo es ciego y te busca por el ruido que haces.

[Cómo funciona](#cómo-funciona) · [Ejecutar y compilar](#ejecutar-y-compilar) · [API de IA opcional](#api-de-ia-opcional) · [Comandos de prueba](#comandos-de-prueba)

## Cómo funciona

- **Pecados.** El mod registra puntos de sangre, codicia y cobardía.
- **Testigos.** Cuando un cuervo detecta una infracción, tienes cinco segundos para detenerlo antes de que escape y dé aviso.
- **Juicio.** La sentencia depende de los cargos y puede tener tres niveles de gravedad. Si la API local no responde, el mod recurre al árbol de decisión integrado.
- **Verdugo y arena.** Los juicios pueden llevarte a una arena propia. Caminar o saltar puede delatarte. Agacharte reduce el ruido de movimiento. El HUD te muestra tus cargos y tu nivel de ruido.
- **Entidades.** El cuervo, el búho y el Verdugo tienen modelos y texturas propios. Los archivos editables están en [modelos_blockbench](modelos_blockbench/).

## Ejecutar y compilar

Necesitas un **JDK 8**. El proyecto incluye el wrapper de Gradle y usa **Forge 36.2.34** para **Minecraft 1.16.5**.

### Windows

Desde la raíz del repo, en PowerShell:

```powershell
.\gradlew.bat runClient
.\gradlew.bat build
```

### Linux o macOS

```bash
./gradlew runClient
./gradlew build
```

`runClient` abre Minecraft con el mod cargado. `build` genera el JAR en `build/libs/`. Para instalarlo en una instancia de Minecraft 1.16.5 con Forge, copia el JAR a su carpeta `mods/`. Si usas Eclipse, puedes generar las configuraciones de ejecución con la tarea `genEclipseRuns`.

## API de IA opcional

La API de [ia/](ia/) se ejecuta con Python e interviene en el cálculo de las sentencias y en el comportamiento del Verdugo en la arena. Puedes iniciar el mod sin este servicio.

Para probar la integración, abre otra terminal en la raíz del repo y ejecuta estos comandos.

```text
cd ia
python -m pip install -r requirements.txt
python main.py
```

El mod se conecta a `http://127.0.0.1:8000` desde el equipo que ejecuta el servidor de Minecraft. En una partida individual, es el mismo equipo donde juegas.

## Comandos de prueba

| Comando | Acción |
| --- | --- |
| `/juicio info` | Muestra tus puntos de sangre, codicia y cobardía. |
| `/juicio sentencia` | Consulta la sentencia que elegiría el árbol de decisión local. |
| `/juicio reiniciar` | Reinicia tus cargos. |
| `/raven` | Invoca un cuervo. |
| `/owl` | Invoca un búho. Requiere nivel de permiso 2. |
| `/executioner` | Invoca al Verdugo para probar el encuentro. |

[Licencia](LICENSE.txt) · [Créditos](CREDITS.txt)
