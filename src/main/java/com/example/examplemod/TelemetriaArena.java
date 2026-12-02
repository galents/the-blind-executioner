package com.example.examplemod;

import com.example.examplemod.entity.VerdugoEntity;
import com.google.gson.JsonObject;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Direction;
import net.minecraft.util.math.BlockPos;
import org.apache.logging.log4j.LogManager;

import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

public final class TelemetriaArena {
    private static final ThreadPoolExecutor IO = new ThreadPoolExecutor(1, 1, 0, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(128), tarea -> {
                Thread hilo = new Thread(tarea, "blindexecutioner-telemetria");
                hilo.setDaemon(true);
                return hilo;
            });

    private final String ronda = UUID.randomUUID().toString();
    private final String jugador;
    private final String sentenciaAnterior;
    private double x, z, dxAnterior, dzAnterior;
    private final JsonObject acumulado = new JsonObject();
    private int ventanas;
    private int muestras, silencio, agachado, corriendo, cambios, golpe;
    private double ruido, maxRuido, distancia, minima = Double.POSITIVE_INFINITY;
    private double velocidad, velocidadCuadrada, cobertura;

    public TelemetriaArena(PlayerEntity jugador) {
        this.jugador = jugador.getUUID().toString();
        sentenciaAnterior = jugador.getPersistentData().getString("be_sentencia_anterior");
        x = jugador.getX();
        z = jugador.getZ();
    }

    public void medir(PlayerEntity p, VerdugoEntity v, int tick) {
        muestras++;
        int nivel = p.isCrouching() ? 0 : (p.isOnGround() ? 1 : 2);
        silencio += nivel == 0 ? 1 : 0;
        agachado += p.isCrouching() ? 1 : 0;
        corriendo += p.isSprinting() ? 1 : 0;
        ruido += nivel;
        maxRuido = Math.max(maxRuido, nivel);
        double dist = v.distanceTo(p);
        distancia += dist;
        minima = Math.min(minima, dist);

        double dx = p.getX() - x;
        double dz = p.getZ() - z;
        double rapidez = Math.hypot(dx, dz) * 20;
        velocidad += rapidez;
        velocidadCuadrada += rapidez * rapidez;
        if (rapidez >= 0.2) {
            double norma = Math.hypot(dxAnterior, dzAnterior) * Math.hypot(dx, dz);
            if (norma > 0 && dx * dxAnterior + dz * dzAnterior < norma * 0.5) cambios++;
        }
        x = p.getX();
        z = p.getZ();
        dxAnterior = dx;
        dzAnterior = dz;
        BlockPos pies = p.blockPosition();
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            if (p.level.getBlockState(pies.relative(dir)).getMaterial().blocksMotion()) cobertura++;
        }
        if (muestras == 40) {
            JsonObject entrada = ventana(tick);
            ventanas++;
            for (String nombre : new String[]{"ruido_medio", "segundos_silencio", "segundos_corriendo",
                    "desviacion_velocidad", "cobertura_media", "cambios_direccion"}) {
                double media = acumulado.has(nombre) ? acumulado.get(nombre).getAsDouble() : 0;
                acumulado.addProperty(nombre, media + (entrada.get(nombre).getAsDouble() - media) / ventanas);
            }
            entrada.add("acumulado", acumulado);
            ClienteIA.solicitar("/predecir", entrada, p.getServer(), respuesta -> aplicar(p, v, respuesta));
        }
    }

    public void registrarGolpe(int tick) {
        if (golpe == 0) golpe = tick;
    }

    public void terminar(int tick, Boolean sobrevivio) {
        tick = Math.max(1, tick);
        if (muestras > 0) ventana(tick);
        JsonObject evento = evento("resultado", tick);
        evento.addProperty("sobrevivio", sobrevivio);
        evento.addProperty("segundos_primer_golpe", golpe == 0 ? null : golpe / 20.0);
        enviar(evento);
    }

    private JsonObject ventana(int tick) {
        JsonObject evento = evento("ventana", tick);
        evento.addProperty("ruido_medio", ruido / muestras);
        evento.addProperty("ruido_maximo", maxRuido);
        evento.addProperty("segundos_silencio", silencio / 20.0);
        evento.addProperty("segundos_agachado", agachado / 20.0);
        evento.addProperty("segundos_corriendo", corriendo / 20.0);
        evento.addProperty("distancia_minima", minima);
        evento.addProperty("distancia_media", distancia / muestras);
        double media = velocidad / muestras;
        evento.addProperty("desviacion_velocidad",
                Math.sqrt(Math.max(0, velocidadCuadrada / muestras - media * media)));
        evento.addProperty("cobertura_media", cobertura / muestras);
        evento.addProperty("cambios_direccion", cambios);
        evento.addProperty("segundos_desde_sentencia", tick / 20.0);
        evento.addProperty("sentencia_anterior", sentenciaAnterior);
        enviar(evento);
        muestras = silencio = agachado = corriendo = cambios = 0;
        ruido = maxRuido = distancia = cobertura = velocidad = velocidadCuadrada = 0;
        minima = Double.POSITIVE_INFINITY;
        return evento;
    }

    private static void aplicar(PlayerEntity p, VerdugoEntity v, JsonObject respuesta) {
        if (!v.isAlive() || !p.isAlive() || p.level != v.level) return;
        double probabilidad;
        String perfil;
        try {
            probabilidad = respuesta.get("p_supervivencia").getAsDouble();
            perfil = respuesta.get("perfil").getAsString();
            if (!Double.isFinite(probabilidad) || probabilidad < 0 || probabilidad > 1) {
                throw new IllegalArgumentException("Probabilidad invalida");
            }
        } catch (RuntimeException e) {
            if (!v.getPersistentData().getBoolean("be_respaldo")) {
                String aviso = "Modo respaldo: patrulla local por ultimo ruido";
                ClienteIA.registrar(aviso);
                p.sendMessage(new net.minecraft.util.text.StringTextComponent(aviso), net.minecraft.util.Util.NIL_UUID);
            }
            v.getPersistentData().putBoolean("be_respaldo", true);
            v.getPersistentData().remove("be_p_supervivencia");
            return;
        }
        v.getPersistentData().putBoolean("be_respaldo", false);
        v.getPersistentData().putDouble("be_p_supervivencia", probabilidad);
        v.getPersistentData().putString("be_perfil_ia", perfil);
        p.getPersistentData().putString("be_perfil_ia", perfil);
        boolean sigiloso = "sigiloso".equals(perfil);
        String patron = sigiloso ? "barrido lateral al detectar silencio" : "avance frontal";
        int espera = (int) ((1 - probabilidad) * ("sigiloso".equals(perfil) ? 12 : 7));
        v.getPersistentData().putInt("be_espera_ia", espera);
        ClienteIA.registrar(String.format(java.util.Locale.ROOT,
                "IA decidio %s, espera %d ticks y velocidad x%.2f porque p(supervivencia)=%.2f y perfil=%s",
                patron, espera, 0.85 + 0.5 * probabilidad + (sigiloso ? 0 : 0.10), probabilidad, perfil));
    }

    private JsonObject evento(String tipo, int tick) {
        JsonObject evento = new JsonObject();
        evento.addProperty("tipo", tipo);
        evento.addProperty("ronda", ronda);
        evento.addProperty("jugador", jugador);
        evento.addProperty("tick", tick);
        return evento;
    }

    private static void enviar(JsonObject evento) {
        byte[] cuerpo = evento.toString().getBytes(StandardCharsets.UTF_8);
        try {
            IO.execute(() -> {
                HttpURLConnection conexion = null;
                try {
                    conexion = (HttpURLConnection) new URL("http://127.0.0.1:8000/telemetria").openConnection();
                    conexion.setConnectTimeout(150);
                    conexion.setReadTimeout(150);
                    conexion.setRequestMethod("POST");
                    conexion.setRequestProperty("Content-Type", "application/json");
                    conexion.setDoOutput(true);
                    conexion.setFixedLengthStreamingMode(cuerpo.length);
                    try (OutputStream salida = conexion.getOutputStream()) {
                        salida.write(cuerpo);
                    }
                    if (conexion.getResponseCode() != 200) {
                        LogManager.getLogger().warn("La API rechazo un evento de telemetria");
                    }
                } catch (java.io.IOException e) {
                    LogManager.getLogger().warn("Telemetria no disponible: {}", e.toString());
                } finally {
                    if (conexion != null) conexion.disconnect();
                }
            });
        } catch (RejectedExecutionException e) {
            LogManager.getLogger().warn("Cola de telemetria llena");
        }
    }
}
