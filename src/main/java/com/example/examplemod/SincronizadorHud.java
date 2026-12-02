package com.example.examplemod;

import java.util.List;

import com.example.examplemod.entity.CuervoEntity;
import com.example.examplemod.entity.VerdugoEntity;
import com.example.examplemod.client.PaqueteSincronizarHud;
import com.example.examplemod.network.RedMod;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.nbt.CompoundNBT;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = "blindexecutioner")
public class SincronizadorHud {

    public static void sincronizar(PlayerEntity player) {
        if (!(player instanceof ServerPlayerEntity)) return;
        ServerPlayerEntity sp = (ServerPlayerEntity) player;

        boolean enArena = sp.level.dimension().equals(DimensionArena.ARENA_KEY);
        int ticksRestantes = 0;
        float distanciaVerdugo = -1.0F;
        float riesgoIA = -1.0F;

        if (enArena) {
            List<VerdugoEntity> verdugos = sp.level.getEntitiesOfClass(
                    VerdugoEntity.class, sp.getBoundingBox().inflate(128));
            for (VerdugoEntity v : verdugos) {
                if (Verdugo.esDe(v, sp)) {
                    ticksRestantes = Verdugo.ticksRestantes(v);
                    distanciaVerdugo = v.distanceTo(sp);
                    if (v.getPersistentData().contains("be_p_supervivencia")) {
                        riesgoIA = 1 - (float) v.getPersistentData().getDouble("be_p_supervivencia");
                    }
                    break;
                }
            }
        }

        int nivelRuido = sp.isCrouching() ? 0 : (!sp.isOnGround() ? 2 : 1);

        int ticksTestigo = 0;
        for (CuervoEntity cuervo : sp.level.getEntitiesOfClass(
                CuervoEntity.class, sp.getBoundingBox().inflate(32), CuervoEntity::isAlive)) {
            CompoundNBT datos = cuervo.getPersistentData();
            if (datos.getBoolean("be_delatando") && datos.hasUUID("be_dueno")
                    && sp.getUUID().equals(datos.getUUID("be_dueno"))) {
                int restantes = Testigos.TICKS_ESCAPE - datos.getInt("be_ticks");
                if (restantes > 0 && (ticksTestigo == 0 || restantes < ticksTestigo)) {
                    ticksTestigo = restantes;
                }
            }
        }

        PaqueteSincronizarHud paquete = new PaqueteSincronizarHud(
                Pecados.getSangre(sp),
                Pecados.getCodicia(sp),
                Pecados.getCobardia(sp),
                Pecados.getReincidencias(sp),
                enArena,
                ticksRestantes,
                nivelRuido,
                distanciaVerdugo, riesgoIA, ticksTestigo
        );

        RedMod.enviarAJugador(sp, paquete);
    }

    @SubscribeEvent
    public static void alTickJugador(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (!(event.player instanceof ServerPlayerEntity)) return;

        ServerPlayerEntity sp = (ServerPlayerEntity) event.player;
        boolean enArena = sp.level.dimension().equals(DimensionArena.ARENA_KEY);

        // En arena sincroniza cada 5 ticks (4 veces/seg); fuera de arena cada 20 ticks (1 vez/seg)
        int intervalo = enArena ? 5 : 20;
        if (sp.tickCount % intervalo == 0) {
            sincronizar(sp);
        }
    }

    @SubscribeEvent
    public static void alEntrar(PlayerEvent.PlayerLoggedInEvent event) {
        sincronizar(event.getPlayer());
    }

    @SubscribeEvent
    public static void alCambiarDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        sincronizar(event.getPlayer());
    }

    @SubscribeEvent
    public static void alReaparecer(PlayerEvent.PlayerRespawnEvent event) {
        sincronizar(event.getPlayer());
    }
}