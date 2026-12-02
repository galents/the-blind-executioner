package com.example.examplemod.client;

import java.util.Collections;

import org.lwjgl.opengl.GL11;

import com.example.examplemod.ModEntities;
import com.example.examplemod.entity.BuhoEntity;
import com.example.examplemod.entity.CuervoEntity;
import com.example.examplemod.entity.VerdugoEntity;
import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.systems.RenderSystem;


import com.example.examplemod.network.DatosHudCliente;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.AbstractGui;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.model.BipedModel;
import net.minecraft.client.renderer.entity.model.SegmentedModel;
import net.minecraft.client.renderer.model.ModelRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.vector.Matrix4f;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = "blindexecutioner", bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class RenderersCliente {

    private static final ResourceLocation TEX_VERDUGO_TEMP = new ResourceLocation("minecraft", "textures/entity/skeleton/wither_skeleton.png");
    private static final ResourceLocation TEX_CUERVO_TEMP = new ResourceLocation("minecraft", "textures/entity/parrot/parrot_grey.png");
    private static final ResourceLocation TEX_BUHO_TEMP = new ResourceLocation("minecraft", "textures/entity/parrot/parrot_blue.png");

    @SubscribeEvent
    public static void alIniciarCliente(FMLClientSetupEvent event) {
        // Placeholder bípedo hasta que integren VerdugoModel.java + verdugo.png
        RenderingRegistry.registerEntityRenderingHandler(ModEntities.VERDUGO.get(),
                mgr -> new MobRenderer<VerdugoEntity, BipedModel<VerdugoEntity>>(mgr, new BipedModel<>(0.0F), 0.7F) {
                    @Override
                    public ResourceLocation getTextureLocation(VerdugoEntity entity) {
                        return TEX_VERDUGO_TEMP;
                    }
                });

        // Placeholder hasta que integren CuervoModel.java + cuervo.png
        RenderingRegistry.registerEntityRenderingHandler(ModEntities.CUERVO.get(),
                mgr -> new MobRenderer<CuervoEntity, ModeloCuboPlaceholder<CuervoEntity>>(mgr, new ModeloCuboPlaceholder<>(8, 8, 8), 0.3F) {
                    @Override
                    public ResourceLocation getTextureLocation(CuervoEntity entity) {
                        return TEX_CUERVO_TEMP;
                    }
                });

        // Placeholder hasta que integren BuhoModel.java + buho.png
        RenderingRegistry.registerEntityRenderingHandler(ModEntities.BUHO.get(),
                mgr -> new MobRenderer<BuhoEntity, ModeloCuboPlaceholder<BuhoEntity>>(mgr, new ModeloCuboPlaceholder<>(10, 12, 10), 0.4F) {
                    @Override
                    public ResourceLocation getTextureLocation(BuhoEntity entity) {
                        return TEX_BUHO_TEMP;
                    }
                });
    }

    private static class ModeloCuboPlaceholder<T extends Entity> extends SegmentedModel<T> {
        private final ModelRenderer cuerpo;

        public ModeloCuboPlaceholder(int w, int h, int d) {
            this.texWidth = 32;
            this.texHeight = 32;
            this.cuerpo = new ModelRenderer(this, 0, 0);
            this.cuerpo.addBox(-w / 2.0F, 24.0F - h, -d / 2.0F, w, h, d);
        }

        @Override
        public Iterable<ModelRenderer> parts() {
            return Collections.singletonList(cuerpo);
        }

        @Override
        public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        }
    }

    // HUD DIEGETICO (suscrito al bus FORGE para RenderGameOverlayEvent)
       // HUD DIEGETICO (suscrito al bus FORGE para RenderGameOverlayEvent)
    @Mod.EventBusSubscriber(modid = "blindexecutioner", bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
    public static class HudDiegetico {

        // 0 = tranquilo, 1 = el Verdugo esta encima. Se suaviza para que no salte.
        private static float miedo = 0.0F;

        @SubscribeEvent
        public static void onRenderOverlay(RenderGameOverlayEvent.Post event) {
            if (event.getType() != RenderGameOverlayEvent.ElementType.ALL) return;

            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.options.hideGui) return;

            MatrixStack ms = event.getMatrixStack();
            int w = event.getWindow().getGuiScaledWidth();
            int h = event.getWindow().getGuiScaledHeight();
            float t = mc.player.tickCount + event.getPartialTicks();

            // Calcula el miedo objetivo segun la distancia al Verdugo
            boolean enArena = DatosHudCliente.isEnArena();
            float dist = DatosHudCliente.getDistanciaVerdugo();
            float objetivo = 0.0F;
            if (enArena) {
                objetivo = 0.18F; // la arena ya inquieta por si sola
                if (dist >= 0.0F) {
                    float cerca = MathHelper.clamp(1.0F - (dist - 3.0F) / 27.0F, 0.0F, 1.0F);
                    objetivo = Math.max(objetivo, cerca);
                }
            }
            miedo += (objetivo - miedo) * 0.04F;

            // 1) TESTIGO: viñeta oscura + ojo
            if (DatosHudCliente.isTestigoActivo()) {
                float progreso = DatosHudCliente.getProgresoTestigo();
                float urgencia = 1.0F - progreso;
                float pulso = 0.85F + 0.15F * MathHelper.sin(t * (0.25F + urgencia * 0.35F));
                vineta(ms, w, h, (int) ((115 + urgencia * 75) * pulso), 0);
                renderOjoTestigo(ms, w / 2, 18, t, progreso);
            }

            // 2) ARENA: corazon, tunel, ruido, tiempo y susurro
            if (enArena) {
                renderCorazon(ms, w, h, t);
                renderVisionTunel(ms, w, h, t);
                renderRuido(ms, mc, w / 2, h - 40, t);
                renderTiempo(ms, mc, w / 2, 10, t);
                renderSusurro(ms, mc, w / 2, h / 2 + 50, t);
            }

            // 3) PECADOS (aparecen al cambiar y se desvanecen)
            renderPecados(ms, mc, 12, h / 2 - 24);
        }

        // Curva de un latido: dos golpes seguidos (lub-dub). Devuelve 0..1
        private static float latido(float t, float bpm) {
            float periodo = 1200.0F / bpm;
            float fase = (t % periodo) / periodo;
            float lub = (float) Math.exp(-Math.pow((fase - 0.06F) / 0.045F, 2));
            float dub = 0.65F * (float) Math.exp(-Math.pow((fase - 0.30F) / 0.05F, 2));
            return Math.max(lub, dub);
        }

        // Marco oscuro en los bordes, mas fuerte hacia afuera
        private static void vineta(MatrixStack ms, int w, int h, int maxAlpha, int rojo) {
            int capas = 12;
            int paso = Math.max(3, Math.min(w, h) / 40);
            for (int i = 0; i < capas; i++) {
                float factor = 1.0F - (float) i / (float) capas;
                int alpha = (int) (maxAlpha * factor * factor);
                if (alpha <= 2) continue;
                int color = (alpha << 24) | (rojo << 16);
                int o = i * paso;
                AbstractGui.fill(ms, o, o, w - o, o + paso, color);
                AbstractGui.fill(ms, o, h - o - paso, w - o, h - o, color);
                AbstractGui.fill(ms, o, o + paso, o + paso, h - o - paso, color);
                AbstractGui.fill(ms, w - o - paso, o + paso, w - o, h - o - paso, color);
            }
        }

        // Los bordes laten con un tono rojo oscuro. Mas miedo = mas rapido y mas fuerte
        private static void renderCorazon(MatrixStack ms, int w, int h, float t) {
            float bpm = 55.0F + miedo * 110.0F;
            float pulso = latido(t, bpm);
            float fuerza = 0.25F + miedo * 0.75F;
            float a = MathHelper.clamp((70.0F + 150.0F * fuerza) * (0.65F + 0.35F * pulso), 0.0F, 235.0F);
            int rojo = (int) (60.0F * miedo * (0.5F + 0.5F * pulso));
            vineta(ms, w, h, (int) a, rojo);
        }

        // Dos barras negras que se cierran: vision de tunel
        private static void renderVisionTunel(MatrixStack ms, int w, int h, float t) {
            float k = miedo * miedo;
            if (k < 0.02F) return;
            float pulso = latido(t, 55.0F + miedo * 110.0F);
            int barra = (int) (h * 0.16F * k * (0.85F + 0.15F * pulso));
            AbstractGui.fill(ms, 0, 0, w, barra, 0xE6000000);
            AbstractGui.fill(ms, 0, h - barra, w, h, 0xE6000000);
        }

        // Barras finas: casi planas en silencio, nerviosas con ruido
        private static void renderRuido(MatrixStack ms, Minecraft mc, int cx, int cy, float t) {
            int nivel = DatosHudCliente.getNivelRuido();
            int barras = 15;
            int ancho = 2;
            int sep = 3;
            int total = barras * (ancho + sep) - sep;
            int x0 = cx - total / 2;

            int rgb;
            float amp;
            String txt;
            if (nivel <= 0) {
                rgb = 0x8A9BAA; amp = 0.0F; txt = "silencio";
            } else if (nivel == 1) {
                rgb = 0xD9B873; amp = 4.0F; txt = "pasos";
            } else {
                rgb = 0xE02D2D; amp = 11.0F; txt = "ruido";
            }

            int a = (nivel <= 0) ? 110 : 220;
            for (int i = 0; i < barras; i++) {
                float env = MathHelper.sin((float) i / (float) (barras - 1) * (float) Math.PI);
                float onda = Math.abs(MathHelper.sin(i * 0.9F - t * (nivel >= 2 ? 0.9F : 0.4F)));
                int alto = 1 + (int) (amp * env * onda);
                int x = x0 + i * (ancho + sep);
                AbstractGui.fill(ms, x, cy - alto, x + ancho, cy + alto + 1, (a << 24) | rgb);
            }

            int at = (nivel <= 0) ? 110 : 200;
            mc.font.drawShadow(ms, txt, cx - mc.font.width(txt) / 2.0F, cy + 16, (at << 24) | rgb);
        }

        // Segundos que faltan: pales, y rojos temblando al final
        private static void renderTiempo(MatrixStack ms, Minecraft mc, int cx, int y, float t) {
            if (DatosHudCliente.getTicksRestantes() <= 0) return;
            int s = DatosHudCliente.getSegundosRestantes();
            String txt = String.valueOf(s);
            boolean critico = s <= 10;
            float temblor = critico ? MathHelper.sin(t * 2.3F) * 1.2F : 0.0F;
            int rgb = critico ? 0xE02D2D : 0xB8B2A6;
            mc.font.drawShadow(ms, txt, cx - mc.font.width(txt) / 2.0F + temblor, y, (0xCC << 24) | rgb);
        }

        // Frases cortas que aparecen cuando el miedo es alto
        private static void renderSusurro(MatrixStack ms, Minecraft mc, int cx, int y, float t) {
            int nivel = DatosHudCliente.getNivelRuido();
            String txt = null;
            int rgb = 0xA01820;

            if (nivel >= 2 && miedo > 0.35F) {
                txt = "te oye";
            } else if (nivel <= 0 && miedo > 0.6F) {
                txt = "no te muevas";
                rgb = 0x8A9BAA;
            }
            if (txt == null) return;

            int a = 110 + (int) (80.0F * Math.abs(MathHelper.sin(t * 0.7F)));
            float temblor = MathHelper.sin(t * 1.9F) * miedo * 1.5F;
            mc.font.drawShadow(ms, txt, cx - mc.font.width(txt) / 2.0F + temblor, y, (a << 24) | rgb);
        }

        // Ojo del testigo: la pupila se dilata y tiembla al acabarse el tiempo
        private static void renderOjoTestigo(MatrixStack ms, int cx, int cy, float t, float progreso) {
            float urgencia = 1.0F - progreso;
            if (urgencia > 0.65F) {
                cx += (int) (MathHelper.sin(t * 3.1F) * 1.5F);
            }

            AbstractGui.fill(ms, cx - 14, cy - 5, cx + 14, cy + 5, 0xCC0B0B0E);
            AbstractGui.fill(ms, cx - 10, cy - 7, cx + 10, cy + 7, 0xCC0B0B0E);
            AbstractGui.fill(ms, cx - 11, cy - 3, cx + 11, cy + 3, 0xE6DCD6C8);
            AbstractGui.fill(ms, cx - 7, cy - 5, cx + 7, cy + 5, 0xE6DCD6C8);

            int mirada = (int) (MathHelper.sin(t * 0.18F) * 3.0F);
            int pupila = 2 + (int) (urgencia * 3.0F);
            AbstractGui.fill(ms, cx - pupila + mirada, cy - 4, cx + pupila + mirada, cy + 4, 0xFFB81D24);
            AbstractGui.fill(ms, cx - 1 + mirada, cy - 3, cx + 1 + mirada, cy + 3, 0xFF0A0A0C);

            // Barra fina de 5 segundos
            int ancho = 64;
            int bx = cx - ancho / 2;
            int by = cy + 11;
            int relleno = (int) (ancho * progreso);
            if (relleno > 0) {
                int color = (progreso < 0.35F) ? 0xFFE63946 : 0xFFD9D2C5;
                AbstractGui.fill(ms, bx, by, bx + relleno, by + 1, color);
            }
        }

        // Pecados: una marca de color y el numero, sin cajas ni iconos
        private static void renderPecados(MatrixStack ms, Minecraft mc, int x, int y) {
            int dy = 0;
            dy += fila(ms, mc, x, y + dy, DatosHudCliente.getAlphaSangre(), 0xB3202A, "sangre", DatosHudCliente.getSangre());
            dy += fila(ms, mc, x, y + dy, DatosHudCliente.getAlphaCodicia(), 0xD4A93A, "codicia", DatosHudCliente.getCodicia());
            dy += fila(ms, mc, x, y + dy, DatosHudCliente.getAlphaCobardia(), 0x5F7FA3, "cobardia", DatosHudCliente.getCobardia());
        }

        private static int fila(MatrixStack ms, Minecraft mc, int x, int y, float alpha, int rgb, String nombre, int valor) {
            if (alpha <= 0.05F) return 0;
            int a = MathHelper.clamp((int) (alpha * 230.0F), 8, 230);
            int col = (a << 24) | rgb;
            AbstractGui.fill(ms, x, y, x + 2, y + 10, col);
            mc.font.drawShadow(ms, nombre + " " + valor, x + 6, y + 1, col);
            return 14;
        }
    }
}