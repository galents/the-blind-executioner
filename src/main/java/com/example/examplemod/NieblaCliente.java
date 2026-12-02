package com.example.examplemod;

import com.example.examplemod.network.DatosHudCliente;

import net.minecraft.client.Minecraft;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = "blindexecutioner", value = Dist.CLIENT)
public class NieblaCliente {

    private static final ResourceLocation ARENA_ID = new ResourceLocation("blindexecutioner", "arena");
    // 0.14F deja ver siluetas hasta ~15 bloques y cierra la vista por completo después
    public static final float DENSIDAD_NIEBLA = 0.14F;

    private static boolean enArena() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && mc.player.level.dimension().location().equals(ARENA_ID);
    }

    @SubscribeEvent
    public static void alCalcularDensidadNiebla(EntityViewRenderEvent.FogDensity event) {
        if (enArena()) {
            float distancia = DatosHudCliente.getDistanciaVerdugo();
            float cercania = distancia < 0.0F ? 0.0F : MathHelper.clamp(1.0F - distancia / 12.0F, 0.0F, 1.0F);
            event.setDensity(DENSIDAD_NIEBLA + cercania * 0.035F);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void alColorearNiebla(EntityViewRenderEvent.FogColors event) {
        if (enArena()) {
            event.setRed(0.08F);
            event.setGreen(0.07F);
            event.setBlue(0.11F);
        }
    }
}