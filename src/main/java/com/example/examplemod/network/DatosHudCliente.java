package com.example.examplemod.network;

import com.example.examplemod.Testigos;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = "blindexecutioner", value = Dist.CLIENT)
public class DatosHudCliente {

    private static final int DURACION_AVISO = 80;
    private static String tituloAviso = "";
    private static String detalleAviso = "";
    private static String instruccionAviso = "";
    private static int ticksAviso;
    private static String[] avisoPendiente;

    private static int sangre = 0;
    private static int codicia = 0;
    private static int cobardia = 0;
    private static int reincidencias = 0;
    private static boolean enArena = false;
    private static int ticksRestantes = 0;
    private static int nivelRuido = 0;
    private static float riesgoIA = -1.0F;
    private static float distanciaVerdugo = -1.0F;

    // Temporizadores visuales (en ticks) para los indicadores de pecados
    private static final int DURACION_ICONO = 70; // 3.5 segundos
    private static int timerSangre = 0;
    private static int timerCodicia = 0;
    private static int timerCobardia = 0;

    // Estado del testigo delatando (5 segundos = 100 ticks)
    private static int ticksTestigoRestantes = 0;

    // false hasta recibir el primer paquete del mundo actual
    private static boolean sincronizado = false;

    public static void mostrarAviso(String titulo, String detalle, String instruccion) {
        // Si una sentencia llega justo despu?s de un aviso, deja que ambos se lean.
        if (ticksAviso > 0) {
            avisoPendiente = new String[] {titulo, detalle, instruccion};
            return;
        }
        tituloAviso = titulo;
        detalleAviso = detalle;
        instruccionAviso = instruccion;
        ticksAviso = DURACION_AVISO;
    }

    public static String getTituloAviso() { return tituloAviso; }
    public static String getDetalleAviso() { return detalleAviso; }

    public static String getInstruccionAviso() { return instruccionAviso; }

    public static float getOpacidadAviso(float parcial) {
        float restantes = ticksAviso - parcial;
        return MathHelper.clamp(Math.min((DURACION_AVISO - restantes) / 6.0F,
                restantes / 14.0F), 0.0F, 1.0F);
    }

    private static void reiniciarEstado() {
        tituloAviso = "";
        detalleAviso = "";
        ticksAviso = 0;
        instruccionAviso = "";
        avisoPendiente = null;
        sangre = 0;
        codicia = 0;
        cobardia = 0;
        reincidencias = 0;
        enArena = false;
        ticksRestantes = 0;
        nivelRuido = 0;
        distanciaVerdugo = -1.0F;
        riesgoIA = -1.0F;
        timerSangre = 0;
        timerCodicia = 0;
        timerCobardia = 0;
        ticksTestigoRestantes = 0;
        sincronizado = false;
    }

    public static void actualizar(int nuevoSangre, int nuevoCodicia, int nuevoCobardia, int nuevoReincidencias,
                                  boolean arena, int ticks, int ruido, float distVerdugo, float riesgo, int ticksTestigo) {
        // El primer paquete del mundo fija el estado inicial sin mostrar iconos
        if (sincronizado) {
            if (nuevoSangre > sangre) timerSangre = DURACION_ICONO;
            if (nuevoCodicia > codicia) timerCodicia = DURACION_ICONO;
            if (nuevoCobardia > cobardia) timerCobardia = DURACION_ICONO;
        }
        sincronizado = true;

        sangre = nuevoSangre;
        codicia = nuevoCodicia;
        cobardia = nuevoCobardia;
        reincidencias = nuevoReincidencias;
        enArena = arena;
        ticksRestantes = ticks;
        nivelRuido = ruido;
        distanciaVerdugo = distVerdugo;
        riesgoIA = riesgo;
        ticksTestigoRestantes = ticksTestigo;
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;

        Minecraft mc = Minecraft.getInstance();
        PlayerEntity p = mc.player;
        if (p == null || mc.level == null) {
            reiniciarEstado();
            return;
        }

        if (!mc.isPaused() && ticksAviso > 0) {
            // Acelera un aviso sustituido sin saltarse el fundido.
            ticksAviso -= avisoPendiente != null && ticksAviso > 15 ? 3 : 1;
            if (ticksAviso <= 0 && avisoPendiente != null) {
                String[] aviso = avisoPendiente;
                avisoPendiente = null;
                mostrarAviso(aviso[0], aviso[1], aviso[2]);
            }
        }

        if (timerSangre > 0) timerSangre--;
        if (timerCodicia > 0) timerCodicia--;
        if (timerCobardia > 0) timerCobardia--;

        if (!mc.isPaused() && ticksTestigoRestantes > 0) ticksTestigoRestantes--;
    }

    private static float calcularAlpha(int timer) {
        if (timer <= 0) return 0.0F;
        if (timer > DURACION_ICONO - 8) {
            return (DURACION_ICONO - timer) / 8.0F; // Fade-in rapido
        }
        if (timer < 20) {
            return timer / 20.0F; // Fade-out suave
        }
        return 1.0F;
    }

    public static float getAlphaSangre() { return calcularAlpha(timerSangre); }
    public static float getAlphaCodicia() { return calcularAlpha(timerCodicia); }
    public static float getAlphaCobardia() { return calcularAlpha(timerCobardia); }

    public static boolean isTestigoActivo() { return ticksTestigoRestantes > 0; }
    public static float getProgresoTestigo() {
        return MathHelper.clamp((float) ticksTestigoRestantes / (float) Testigos.TICKS_ESCAPE, 0.0F, 1.0F);
    }

    public static int getSangre() { return sangre; }
    public static int getCodicia() { return codicia; }
    public static int getCobardia() { return cobardia; }
    public static int getReincidencias() { return reincidencias; }
    public static int getNivelRuido() { return nivelRuido; }
    public static boolean isEnArena() { return enArena; }
    public static int getTicksRestantes() { return ticksRestantes; }
    public static int getSegundosRestantes() { return (ticksRestantes + 19) / 20; }
    public static float getRiesgoIA() { return riesgoIA; }
    public static float getDistanciaVerdugo() { return distanciaVerdugo; }
}