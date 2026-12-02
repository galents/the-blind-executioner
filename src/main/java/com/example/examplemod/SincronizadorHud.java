package com.example.examplemod;

import java.util.List;

import com.example.examplemod.entity.VerdugoEntity;
import com.example.examplemod.client.PaqueteSincronizarHud;
import com.example.examplemod.network.RedMod;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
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

        if (enArena) {
            List<VerdugoEntity> verdugos = sp.level.getEntitiesOfClass(
                    VerdugoEntity.class, sp.getBoundingBox().inflate(128));
            for (VerdugoEntity v : verdugos) {
                if (v.getPersistentData().getBoolean(Verdugo.TAG)) {
                    int transcurridos = v.getPersistentData().getInt("be_vticks");
                    ticksRestantes = Math.max(0, Verdugo.DURACION - transcurridos);
                    distanciaVerdugo = v.distanceTo(sp);
                    break;
                }
            }
        }

        int nivelRuido = sp.isCrouching() ? 0 : (!sp.isOnGround() ? 2 : 1);

        PaqueteSincronizarHud paquete = new PaqueteSincronizarHud(
                Pecados.getSangre(sp),
                Pecados.getCodicia(sp),
                Pecados.getCobardia(sp),
                Pecados.getReincidencias(sp),
                enArena,
                ticksRestantes,
                nivelRuido,
                distanciaVerdugo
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