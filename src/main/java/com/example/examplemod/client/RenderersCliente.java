package com.example.examplemod.client;

import com.example.examplemod.ModEntities;
import com.example.examplemod.client.model.buho;
import com.example.examplemod.client.model.cuervo;
import com.example.examplemod.client.model.verdugo;
import com.example.examplemod.entity.BuhoEntity;
import com.example.examplemod.entity.CuervoEntity;
import com.example.examplemod.entity.VerdugoEntity;
import com.example.examplemod.network.DatosHudCliente;
import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.systems.RenderSystem;

import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.SimpleSound;
import net.minecraft.client.gui.AbstractGui;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.vector.Matrix4f;
import net.minecraft.util.IReorderingProcessor;
import net.minecraft.util.text.StringTextComponent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

import org.lwjgl.opengl.GL11;

@Mod.EventBusSubscriber(modid = "blindexecutioner", bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class RenderersCliente {

    private static final ResourceLocation TEX_VERDUGO =
            new ResourceLocation("blindexecutioner", "textures/entity/verdugo.png");
    private static final ResourceLocation TEX_CUERVO =
            new ResourceLocation("blindexecutioner", "textures/entity/cuervo.png");
    private static final ResourceLocation TEX_BUHO =
            new ResourceLocation("blindexecutioner", "textures/entity/buho.png");

    @SubscribeEvent
    public static void alIniciarCliente(FMLClientSetupEvent event) {
        RenderingRegistry.registerEntityRenderingHandler(ModEntities.VERDUGO.get(),
                mgr -> new MobRenderer<VerdugoEntity, verdugo>(
                        mgr, new verdugo(), 0.48F) {
                    @Override
                    protected boolean shouldShowName(VerdugoEntity entity) {
                        return false;
                    }

                    @Override
                    public ResourceLocation getTextureLocation(VerdugoEntity entity) {
                        return TEX_VERDUGO;
                    }
                });

        RenderingRegistry.registerEntityRenderingHandler(ModEntities.CUERVO.get(),
                mgr -> new MobRenderer<CuervoEntity, cuervo>(
                        mgr, new cuervo(), 0.3F) {
                    @Override
                    public ResourceLocation getTextureLocation(CuervoEntity entity) {
                        return TEX_CUERVO;
                    }
                });

        RenderingRegistry.registerEntityRenderingHandler(ModEntities.BUHO.get(),
                mgr -> new MobRenderer<BuhoEntity, buho<BuhoEntity>>(
                        mgr, new buho<>(), 0.4F) {
                    @Override
                    public ResourceLocation getTextureLocation(BuhoEntity entity) {
                        return TEX_BUHO;
                    }
                });
    }

    // HUD DIEGETICO (suscrito al bus FORGE para RenderGameOverlayEvent)
    @Mod.EventBusSubscriber(modid = "blindexecutioner", bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
    public static class HudDiegetico {

        // 0 = tranquilo, 1 = el Verdugo esta encima. Se suaviza para que no salte.
        private static float miedo = 0.0F;

        private static double faseLatido;
        private static double tiempoLatidoAnterior = Double.NaN;

        // Sustituye los indicadores de supervivencia y oculta la barra de objetos en la arena.
        @SubscribeEvent
        public static void onRenderOverlayPre(RenderGameOverlayEvent.Pre event) {
            if (!DatosHudCliente.isEnArena()) return;

            switch (event.getType()) {
                case HOTBAR:
                case EXPERIENCE:
                case JUMPBAR:
                case HEALTH:
                case FOOD:
                    event.setCanceled(true);
                    break;
                default:
                    break;
            }
        }

        @SubscribeEvent
        public static void onRenderOverlay(RenderGameOverlayEvent.Post event) {
            if (event.getType() != RenderGameOverlayEvent.ElementType.ALL) return;

            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.options.hideGui) {
                reiniciarLatido();
                return;
            }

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
            if (enArena && DatosHudCliente.getRiesgoIA() >= 0) {
                objetivo = MathHelper.clamp(objetivo * 0.75F + DatosHudCliente.getRiesgoIA() * 0.25F, 0.0F, 1.0F);
            }
            miedo += (objetivo - miedo) * 0.04F;

            if (!enArena) reiniciarLatido();

            boolean testigoActivo = DatosHudCliente.isTestigoActivo();
            float progresoTestigo = DatosHudCliente.getProgresoTestigo();
            if (testigoActivo) {
                float aparicion = MathHelper.clamp((1.0F - progresoTestigo) * 14.0F, 0.0F, 1.0F);
                float urgencia = 1.0F - progresoTestigo;
                renderVinetaTestigo(ms, w, h, (int) ((54 + 38 * urgencia) * aparicion));
            }

            // 2) ARENA: latido (sonido), corazon, tunel, ruido, tiempo y susurro
            if (enArena) {
                sonidoLatido(mc, mc.player.tickCount + (double) event.getPartialTicks(),
                        55.0F + miedo * 110.0F);
                renderCorazon(ms, w, h);
                renderVisionTunel(ms, w, h);
                renderRuido(ms, mc, w / 2, h - 40, t);
                if (mc.gameMode != null && mc.gameMode.canHurtPlayer()) {
                    renderSupervivencia(ms, mc, w, h);
                }
                renderTiempo(ms, mc, w / 2, 10, t);
                renderSusurro(ms, mc, w / 2, h / 2 + 50, t);
            }

            // 3) PECADOS (aparecen al cambiar y se desvanecen)
            renderPecados(ms, mc, 12, h / 2 - 24);
            renderAviso(ms, mc, w, h, event.getPartialTicks());
            if (testigoActivo) {
                renderTestigo(ms, mc, w / 2, enArena ? 39 : 19, t, progresoTestigo);
            }
        }

        private static void renderSupervivencia(MatrixStack ms, Minecraft mc, int w, int h) {
            int centro = w / 2;
            int ancho = Math.min(68, Math.max(24, centro - 53));
            int separacion = w >= 192 ? 47 : 34;
            int y = h - 28;
            int vida = MathHelper.ceil(mc.player.getHealth());
            int absorcion = MathHelper.ceil(mc.player.getAbsorptionAmount());
            String etiquetaVida = "vida " + vida + (absorcion > 0 ? " +" + absorcion : "");
            int hambre = mc.player.getFoodData().getFoodLevel();

            renderMedidor(ms, mc, centro - separacion - ancho, y, ancho, etiquetaVida,
                    mc.player.getHealth() / Math.max(1.0F, mc.player.getMaxHealth()), 0xBC6265);
            renderMedidor(ms, mc, centro + separacion, y, ancho, "hambre " + hambre,
                    hambre / 20.0F, 0xC0A06A);
        }

        private static void renderMedidor(MatrixStack ms, Minecraft mc, int x, int y, int ancho,
                                          String texto, float fraccion, int color) {
            mc.font.drawShadow(ms, texto, x + (ancho - mc.font.width(texto)) / 2.0F, y, 0xE8D9D2C5);
            int barraY = y + 11;
            AbstractGui.fill(ms, x, barraY, x + ancho, barraY + 3, 0xA63C363A);
            int lleno = Math.round(ancho * MathHelper.clamp(fraccion, 0.0F, 1.0F));
            if (lleno > 0) {
                AbstractGui.fill(ms, x, barraY, x + lleno, barraY + 3, 0xF0000000 | color);
            }
        }

        private static void renderAviso(MatrixStack ms, Minecraft mc, int w, int h, float parcial) {
            int alpha = (int) (255 * DatosHudCliente.getOpacidadAviso(parcial));
            if (alpha < 8) return;

            String titulo = DatosHudCliente.getTituloAviso().toUpperCase(java.util.Locale.ROOT);
            String detalle = DatosHudCliente.getDetalleAviso().toUpperCase(java.util.Locale.ROOT);
            int y = h / 3;
            float escalaTitulo = 1.25F;
            ms.pushPose();
            ms.scale(escalaTitulo, escalaTitulo, 1.0F);
            int finTitulo = dibujarTextoAviso(ms, mc, titulo, (int) (w / escalaTitulo),
                    (int) (y / escalaTitulo), (alpha << 24) | 0xE7DED0);
            ms.popPose();
            dibujarTextoAviso(ms, mc, detalle, w, (int) (finTitulo * escalaTitulo) + 2,
                    (alpha << 24) | 0xA7463E);

            String instruccion = DatosHudCliente.getInstruccionAviso();
            if (!instruccion.isEmpty()) {
                dibujarTextoAviso(ms, mc, instruccion, w, h * 57 / 100, (alpha << 24) | 0xB8B2A6);
            }
        }

        private static int dibujarTextoAviso(MatrixStack ms, Minecraft mc, String texto, int w, int y, int color) {
            for (IReorderingProcessor linea : mc.font.split(new StringTextComponent(texto), Math.max(1, w - 24))) {
                mc.font.drawShadow(ms, linea, (w - mc.font.width(linea)) / 2.0F, y, color);
                y += mc.font.lineHeight + 2;
            }
            return y;
        }

        private static void reiniciarLatido() {
            faseLatido = 0.0;
            tiempoLatidoAnterior = Double.NaN;
        }

        private static void sonidoLatido(Minecraft mc, double t, float bpm) {
            double delta = t - tiempoLatidoAnterior;
            tiempoLatidoAnterior = t;

            // Descarta el intervalo inicial y los saltos del reloj o del renderizado.
            if (!(delta > 0.0 && delta <= 5.0)) return;

            double anterior = faseLatido;
            double siguiente = anterior + delta * bpm / 1200.0;
            faseLatido = siguiente - Math.floor(siguiente);

            if (Math.floor(siguiente - 0.06) > Math.floor(anterior - 0.06)) {
                reproducirGolpe(mc, 0.50F);
            }
            if (Math.floor(siguiente - 0.30) > Math.floor(anterior - 0.30)) {
                reproducirGolpe(mc, 0.42F);
            }
        }

        private static void reproducirGolpe(Minecraft mc, float tonoBase) {
            float volumen = 1.2F + miedo * 1.8F;
            float tono = tonoBase - miedo * 0.08F;
            mc.getSoundManager().play(
                    SimpleSound.forUI(SoundEvents.NOTE_BLOCK_BASEDRUM, tono, volumen));
            mc.getSoundManager().play(
                    SimpleSound.forUI(SoundEvents.NOTE_BLOCK_BASEDRUM, tono * 0.8F, volumen));
        }

        private static float latido() {
            double lub = Math.exp(-Math.pow((faseLatido - 0.06) / 0.045, 2));
            double dub = 0.65 * Math.exp(-Math.pow((faseLatido - 0.30) / 0.05, 2));
            return (float) Math.max(lub, dub);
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
        private static void renderCorazon(MatrixStack ms, int w, int h) {
            float pulso = latido();
            float fuerza = 0.25F + miedo * 0.75F;
            float a = MathHelper.clamp((70.0F + 150.0F * fuerza) * (0.65F + 0.35F * pulso), 0.0F, 235.0F);
            int rojo = (int) (60.0F * miedo * (0.5F + 0.5F * pulso));
            vineta(ms, w, h, (int) a, rojo);
        }

        // Dos barras negras que se cierran: vision de tunel
        private static void renderVisionTunel(MatrixStack ms, int w, int h) {
            float k = miedo * miedo;
            if (k < 0.02F) return;
            float pulso = latido();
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

        private static void renderVinetaTestigo(MatrixStack ms, int w, int h, int alpha) {
            if (alpha <= 0) return;

            // Interpola la opacidad entre anillos para dejar el centro despejado.
            final int sectores = 48;
            final int anillos = 8;
            final float inicio = 0.48F;
            Matrix4f matriz = ms.last().pose();
            Tessellator tessellator = Tessellator.getInstance();
            BufferBuilder buffer = tessellator.getBuilder();

            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableTexture();
            RenderSystem.disableAlphaTest();
            RenderSystem.shadeModel(GL11.GL_SMOOTH);
            buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
            for (int i = 0; i < sectores; i++) {
                double angulo = i * (2.0D * Math.PI / sectores);
                double siguiente = (i + 1) * (2.0D * Math.PI / sectores);
                float x0 = (float) Math.cos(angulo);
                float y0 = (float) Math.sin(angulo);
                float x1 = (float) Math.cos(siguiente);
                float y1 = (float) Math.sin(siguiente);
                float borde0 = Math.max(Math.abs(x0), Math.abs(y0));
                float borde1 = Math.max(Math.abs(x1), Math.abs(y1));
                for (int anillo = 0; anillo < anillos; anillo++) {
                    float f0 = (float) anillo / anillos;
                    float f1 = (float) (anillo + 1) / anillos;
                    float radio0 = MathHelper.lerp(f0, inicio, 1.0F);
                    float radio1 = MathHelper.lerp(f1, inicio, 1.0F);
                    int opacidad0 = Math.round(alpha * f0 * f0);
                    int opacidad1 = Math.round(alpha * f1 * f1);
                    verticeVineta(buffer, matriz, w, h, x0 * radio0 / borde0, y0 * radio0 / borde0, opacidad0);
                    verticeVineta(buffer, matriz, w, h, x1 * radio0 / borde1, y1 * radio0 / borde1, opacidad0);
                    verticeVineta(buffer, matriz, w, h, x1 * radio1 / borde1, y1 * radio1 / borde1, opacidad1);
                    verticeVineta(buffer, matriz, w, h, x0 * radio1 / borde0, y0 * radio1 / borde0, opacidad1);
                }
            }
            tessellator.end();
            RenderSystem.shadeModel(GL11.GL_FLAT);
            RenderSystem.enableAlphaTest();
            RenderSystem.enableTexture();
            RenderSystem.disableBlend();
        }

        private static void verticeVineta(BufferBuilder buffer, Matrix4f matriz, int w, int h,
                                         float x, float y, int alpha) {
            buffer.vertex(matriz, (x + 1.0F) * w / 2.0F, (y + 1.0F) * h / 2.0F, 0.0F)
                    .color(20, 9, 17, alpha).endVertex();
        }

        private static void renderTestigo(MatrixStack ms, Minecraft mc, int cx, int cy, float t, float progreso) {
            for (int dy = -8; dy <= 8; dy++) {
                int ancho = 19 - Math.abs(dy) * 2;
                AbstractGui.fill(ms, cx - ancho, cy + dy, cx + ancho + 1, cy + dy + 1, 0xE41A1319);
                if (Math.abs(dy) < 7) {
                    AbstractGui.fill(ms, cx - ancho + 3, cy + dy, cx + ancho - 2, cy + dy + 1, 0xFFD9CEC0);
                }
            }

            int mirada = cx + Math.round(MathHelper.sin(t * 0.16F) * 3.0F);
            int iris = Math.round(4.0F + (1.0F - progreso) * 2.0F);
            AbstractGui.fill(ms, mirada - iris, cy - 4, mirada + iris + 1, cy + 5, 0xFF8D3E47);
            AbstractGui.fill(ms, mirada - iris + 2, cy - 5, mirada + iris - 1, cy + 6, 0xFF8D3E47);
            AbstractGui.fill(ms, mirada - 1, cy - 4, mirada + 2, cy + 5, 0xFF22161E);

            String texto = "el cuervo te ha visto";
            mc.font.drawShadow(ms, texto, cx - mc.font.width(texto) / 2.0F, cy + 13, 0xFFE7DED0);
            int x = cx - 26;
            int y = cy + 25;
            AbstractGui.fill(ms, x, y, x + 52, y + 1, 0xB0342830);
            int relleno = Math.round(52 * progreso);
            if (relleno > 0) {
                int color = progreso < 0.35F ? 0xFFC16E70 : 0xFFB8B2A6;
                AbstractGui.fill(ms, x, y, x + relleno, y + 1, color);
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