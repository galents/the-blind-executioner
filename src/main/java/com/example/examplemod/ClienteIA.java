package com.example.examplemod;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.server.MinecraftServer;
import org.apache.logging.log4j.LogManager;

import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

public final class ClienteIA {
    private static final ThreadPoolExecutor IO = new ThreadPoolExecutor(2, 2, 0, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(32), tarea -> daemon(tarea, "blindexecutioner-api"));
    private static final ScheduledExecutorService RELOJ =
            Executors.newSingleThreadScheduledExecutor(tarea -> daemon(tarea, "blindexecutioner-plazo"));

    private static Thread daemon(Runnable tarea, String nombre) {
        Thread hilo = new Thread(tarea, nombre);
        hilo.setDaemon(true);
        return hilo;
    }

    static void solicitar(String ruta, JsonObject entrada, MinecraftServer servidor, Consumer<JsonObject> aplicar) {
        CompletableFuture<JsonObject> respuesta = new CompletableFuture<>();
        ScheduledFuture<?> plazo = RELOJ.schedule(() -> respuesta.complete(null), 300, TimeUnit.MILLISECONDS);
        byte[] cuerpo = entrada.toString().getBytes(StandardCharsets.UTF_8);
        respuesta.thenAccept(valor -> {
            plazo.cancel(false);
            if (servidor != null) servidor.execute(() -> aplicar.accept(valor));
        });
        try {
            IO.execute(() -> {
                if (respuesta.isDone()) return;
                HttpURLConnection conexion = null;
                try {
                    conexion = (HttpURLConnection) new URL("http://127.0.0.1:8000" + ruta).openConnection();
                    conexion.setConnectTimeout(150);
                    conexion.setReadTimeout(150);
                    conexion.setRequestMethod("POST");
                    conexion.setRequestProperty("Content-Type", "application/json");
                    conexion.setDoOutput(true);
                    conexion.setFixedLengthStreamingMode(cuerpo.length);
                    try (OutputStream salida = conexion.getOutputStream()) {
                        salida.write(cuerpo);
                    }
                    try (InputStreamReader lectura = new InputStreamReader(
                            conexion.getInputStream(), StandardCharsets.UTF_8)) {
                        respuesta.complete(new JsonParser().parse(lectura).getAsJsonObject());
                    }
                } catch (Exception e) {
                    respuesta.complete(null);
                } finally {
                    if (conexion != null) conexion.disconnect();
                }
            });
        } catch (RejectedExecutionException e) {
            respuesta.complete(null);
        }
    }

    public static void registrar(String mensaje) {
        LogManager.getLogger().info(mensaje);
        JsonObject datos = new JsonObject();
        datos.addProperty("mensaje", mensaje);
        solicitar("/decision", datos, null, valor -> {});
    }

    public static void reflejarAccion(PlayerEntity jugador, String origen) {
        if (!(jugador instanceof ServerPlayerEntity)) return;
        JsonObject entrada = entradaJuicio(Pecados.getSangre(jugador), Pecados.getCodicia(jugador),
                Pecados.getCobardia(jugador), !jugador.level.isDay(),
                !jugador.level.canSeeSky(jugador.blockPosition()), Pecados.getReincidencias(jugador), false);
        entrada.addProperty("origen", origen);
        solicitar("/juzgar", entrada, null, respuesta -> {});
    }

    private static JsonObject entradaJuicio(int sangre, int codicia, int cobardia,
                                            boolean noche, boolean cueva, int reincidencias, boolean obstruccion) {
        JsonObject entrada = new JsonObject();
        entrada.addProperty("sangre", sangre);
        entrada.addProperty("codicia", codicia);
        entrada.addProperty("cobardia", cobardia);
        entrada.addProperty("es_noche", noche ? 1 : 0);
        entrada.addProperty("en_cueva", cueva ? 1 : 0);
        entrada.addProperty("reincidencias", reincidencias);
        entrada.addProperty("obstruccion", obstruccion ? 1 : 0);
        return entrada;
    }

    public static void solicitarJuicioAsync(PlayerEntity player, int sangre, int codicia, int cobardia,
                                             boolean noche, boolean cueva, int reincidencias, boolean obstruccion) {
        if (!(player instanceof ServerPlayerEntity) || player.getServer() == null) return;
        ServerPlayerEntity jugador = (ServerPlayerEntity) player;
        MinecraftServer servidor = jugador.getServer();
        int solicitud = jugador.getPersistentData().getInt("be_solicitud_ia") + 1;
        jugador.getPersistentData().putInt("be_solicitud_ia", solicitud);
        JsonObject entrada = entradaJuicio(sangre, codicia, cobardia, noche, cueva, reincidencias, obstruccion);
        solicitar("/juzgar", entrada, servidor, resultado -> {
            if (servidor.getPlayerList().getPlayer(jugador.getUUID()) != jugador || !jugador.isAlive()
                    || jugador.level.dimension().equals(DimensionArena.ARENA_KEY)
                    || jugador.getPersistentData().getInt("be_solicitud_ia") != solicitud) return;
            String sentencia;
            String origen;
            try {
                if (resultado == null) throw new IllegalStateException("API sin respuesta");
                JsonArray p = resultado.getAsJsonArray("probabilidades");
                if (p.size() != 11) throw new IllegalStateException("Softmax incompatible");
                String perfil = jugador.getPersistentData().getString("be_perfil_ia");
                double dureza = 0;
                double[] familias = new double[3];
                for (int i = 1; i <= 9; i++) {
                    double peso = p.get(i).getAsDouble();
                    dureza += ((i - 1) % 3 + 1) * peso;
                    familias[(i - 1) / 3] += peso;
                }
                dureza += 3 * p.get(10).getAsDouble();
                if ("temerario".equals(perfil)) dureza += 0.25;
                if ("sigiloso".equals(perfil)) dureza -= 0.25;
                if ("codicioso".equals(perfil)) familias[1] *= 1.15;
                int nivel = Math.max(1, Math.min(3, (int) Math.round(dureza)));
                int familia = familias[0] >= familias[1] && familias[0] >= familias[2]
                        ? 0 : familias[1] >= familias[2] ? 1 : 2;
                String[][] titulos = {{"Marca del Carnicero", "Juicio de Sangre", "Sentencia de Sangre"},
                        {"Peaje", "Juicio de Codicia", "Embargo"}, {"Susto", "Juicio de Valor", "Duelo"}};
                sentencia = obstruccion || p.get(10).getAsDouble() >= 0.5 ? "N3 - Ejecucion"
                        : p.get(0).getAsDouble() >= 0.5 ? "Sin cargos" : "N" + nivel + " - " + titulos[familia][nivel - 1];
                origen = "IA (dureza esperada=" + String.format(java.util.Locale.ROOT, "%.2f", dureza)
                        + ", perfil=" + (perfil.isEmpty() ? "sin historial" : perfil) + ")";
            } catch (RuntimeException e) {
                sentencia = ArbolDecision.elegirSentencia(sangre, codicia, cobardia, obstruccion);
                origen = "Modo respaldo: ArbolDecision";
            }
            registrar(origen + " decidio " + sentencia + " para " + jugador.getName().getString());
            if (!sentencia.startsWith("Sin cargos")) {
                Pecados.sumarReincidencia(jugador);
                Verdugo.invocar(jugador, sentencia);
            }
        });
    }
}
