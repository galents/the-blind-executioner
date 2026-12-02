package com.example.examplemod;

import java.util.List;

import com.example.examplemod.entity.CuervoEntity;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.merchant.villager.AbstractVillagerEntity;
import net.minecraft.entity.passive.AnimalEntity;
import net.minecraft.entity.passive.GolemEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.Util;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.world.gen.Heightmap;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = "blindexecutioner")
public class Testigos {

    public static final String TAG = "be_testigo";
    public static final int TICKS_ESCAPE = 100; // 5 segundos

    // Invoca un cuervo cerca del jugador
    public static void invocar(ServerPlayerEntity p) {
        invocarEnPosicion(p, p.getX() + 3, p.getY() + 1, p.getZ());
    }

    private static void invocarEnPosicion(PlayerEntity p, double x, double y, double z) {
        CuervoEntity cuervo = ModEntities.CUERVO.get().create(p.level);
        if (cuervo == null) return;

        cuervo.moveTo(x, y, z, 0, 0);
        cuervo.setCustomName(new StringTextComponent("Cuervo Palido"));
        cuervo.getPersistentData().putBoolean(TAG, true);
        p.level.addFreshEntity(cuervo);
    }

    // Se llama cuando el jugador peca: busca un cuervo que lo vea
    public static void reportar(PlayerEntity p, String categoria, int puntos) {
        List<CuervoEntity> cuervos = p.level.getEntitiesOfClass(
                CuervoEntity.class, p.getBoundingBox().inflate(16));

        for (CuervoEntity cuervo : cuervos) {
            CompoundNBT d = cuervo.getPersistentData();
            if (!d.getBoolean(TAG) || d.getBoolean("be_delatando")) continue;

            if (cuervo.canSee(p)) {
                d.putBoolean("be_delatando", true);
                d.putInt("be_ticks", 0);
                d.putString("be_cat", categoria);
                d.putInt("be_pts", puntos);
                d.putUUID("be_dueno", p.getUUID());
                cuervo.getNavigation().stop();
                cuervo.setNoGravity(true);
                cuervo.setGlowing(true);

                p.level.playSound(null, cuervo.getX(), cuervo.getY(), cuervo.getZ(),
                        SoundEvents.PARROT_AMBIENT, SoundCategory.NEUTRAL, 1.2F, 0.5F);
                p.sendMessage(new StringTextComponent(
                        "Un cuervo te vio! Matalo en 5 segundos"), Util.NIL_UUID);
                return;
            }
        }
    }

    // Cada tick: si el cuervo esta delatando, sube en espiral; al llegar a 5 s escapa
    @SubscribeEvent
    public static void alActualizar(LivingEvent.LivingUpdateEvent event) {
        LivingEntity e = event.getEntityLiving();
        if (e.level.isClientSide() || !e.isAlive()) return;

        CompoundNBT d = e.getPersistentData();
        if (!d.getBoolean(TAG) || !d.getBoolean("be_delatando")) return;

        int t = d.getInt("be_ticks") + 1;
        d.putInt("be_ticks", t);

         // Sube despacio al inicio y acelera conforme se acaba el tiempo
        double progreso = (double) t / (double) TICKS_ESCAPE;
        double subida = 0.03D + 0.04D * progreso;   // 0.03 -> 0.07 por tick (unos 5 bloques en total)
        double vx = Math.cos(t * 0.2D) * 0.03D;
        double vz = Math.sin(t * 0.2D) * 0.03D;
        e.setDeltaMovement(vx, subida, vz);

      // Pulso sonoro cada segundo (t % 20 == 0) con tono ascendente de 0.8F a 1.6F
        if (t % 20 == 0) {
            float pitch = 0.8F + ((float) progreso * 0.8F);
            e.level.playSound(null, e.getX(), e.getY(), e.getZ(),
                    SoundEvents.NOTE_BLOCK_HAT, SoundCategory.HOSTILE, 1.3F, pitch);
            e.level.playSound(null, e.getX(), e.getY(), e.getZ(),
                    SoundEvents.PARROT_AMBIENT, SoundCategory.HOSTILE, 0.9F, pitch);
        }

        if (t >= TICKS_ESCAPE) {
            PlayerEntity dueno = e.level.getPlayerByUUID(d.getUUID("be_dueno"));
            if (dueno != null) {
                int sangre = Pecados.getSangre(dueno);
                int codicia = Pecados.getCodicia(dueno);
                int cobardia = Pecados.getCobardia(dueno);
                int reincidencias = Pecados.getReincidencias(dueno);
                boolean esNoche = !dueno.level.isDay();
                boolean enCueva = !dueno.level.canSeeSky(dueno.blockPosition());

                // 1. Consulta a la red neuronal en Python (asincrono)
                ClienteIA.solicitarJuicioAsync(
                        dueno, sangre, codicia, cobardia,
                        esNoche, enCueva, reincidencias, false
                );

                // 2. Fallback / regla local para invocar al Verdugo al instante
                String s = ArbolDecision.elegirSentencia(
                        sangre, codicia, cobardia, false);
                dueno.sendMessage(new StringTextComponent(
                        "El cuervo escapo. Sentencia: " + s), Util.NIL_UUID);
                if (!s.startsWith("Sin cargos")) {
                    Pecados.sumarReincidencia(dueno);
                    Verdugo.invocar(dueno, s);
                }
            }
            if (e instanceof CuervoEntity) {
                ((CuervoEntity) e).reproducirEfectoHuida();
            }
            e.remove();
        }
    }

    // 1) Si matan al cuervo mientras delata: se anula el cargo, salvo si otro cuervo lo ve
    // 2) Si matan un animal pasivo o aldeano: probabilidad de que aparezca un cuervo testigo
    @SubscribeEvent
    public static void alMorir(LivingDeathEvent event) {
        LivingEntity e = event.getEntityLiving();
        if (e.level.isClientSide()) return;

        // Caso A: muere un cuervo testigo que estaba delatando
        CompoundNBT d = e.getPersistentData();
        if (d.getBoolean(TAG) && d.getBoolean("be_delatando")) {
            d.putBoolean("be_delatando", false);
            e.setGlowing(false);

            PlayerEntity dueno = e.level.getPlayerByUUID(d.getUUID("be_dueno"));
            if (dueno != null) {
                List<CuervoEntity> otrosCuervos = e.level.getEntitiesOfClass(
                        CuervoEntity.class, e.getBoundingBox().inflate(16));
                boolean obstruccion = false;
                for (CuervoEntity otro : otrosCuervos) {
                    if (otro != e && otro.isAlive() && otro.getPersistentData().getBoolean(TAG) && otro.canSee(dueno)) {
                        obstruccion = true;
                        break;
                    }
                }

                if (obstruccion) {
                    dueno.level.playSound(null, dueno.getX(), dueno.getY(), dueno.getZ(),
                            SoundEvents.ELDER_GUARDIAN_CURSE, SoundCategory.HOSTILE, 0.9F, 0.6F);
                    dueno.sendMessage(new StringTextComponent(
                            "§4Otro cuervo presencio el asesinato! Obstruccion de justicia."), Util.NIL_UUID);
                    ClienteIA.solicitarJuicioAsync(
                            dueno,
                            Pecados.getSangre(dueno),
                            Pecados.getCodicia(dueno),
                            Pecados.getCobardia(dueno),
                            !dueno.level.isDay(),
                            !dueno.level.canSeeSky(dueno.blockPosition()),
                            Pecados.getReincidencias(dueno),
                            true
                    );
                    String sObstruccion = ArbolDecision.elegirSentencia(
                            Pecados.getSangre(dueno),
                            Pecados.getCodicia(dueno),
                            Pecados.getCobardia(dueno),
                            true
                    );
                    Pecados.sumarReincidencia(dueno);
                    Verdugo.invocar(dueno, sObstruccion);
                } else {
                    Pecados.ajustar(dueno, d.getString("be_cat"), -d.getInt("be_pts"));
                    dueno.sendMessage(new StringTextComponent(
                            "Testigo silenciado. Crimen impune."), Util.NIL_UUID);
                }
            }
            return;
        }

        // Caso B: aparicion natural de un cuervo al matar mobs pasivos o aldeanos
        if (event.getSource().getEntity() instanceof PlayerEntity && !(e instanceof CuervoEntity)) {
            boolean esAldeano = e instanceof AbstractVillagerEntity;
            boolean esPasivo = (e instanceof AnimalEntity) || (e instanceof GolemEntity);

            if (esAldeano || esPasivo) {
                PlayerEntity asesino = (PlayerEntity) event.getSource().getEntity();
                float probabilidad = esAldeano ? 1.0F : 0.45F;

                if (asesino.getRandom().nextFloat() < probabilidad) {
                    List<CuervoEntity> cercanos = asesino.level.getEntitiesOfClass(
                            CuervoEntity.class, asesino.getBoundingBox().inflate(24));
                    if (cercanos.size() < 2) {
                        double angulo = asesino.getRandom().nextDouble() * Math.PI * 2.0D;
                        double dist = 6.0D + asesino.getRandom().nextDouble() * 4.0D;
                        double sx = asesino.getX() + Math.cos(angulo) * dist;
                        double sz = asesino.getZ() + Math.sin(angulo) * dist;
                        double sy = asesino.getY() + 1.0D;

                        if (asesino.level.canSeeSky(asesino.blockPosition())) {
                            BlockPos posSuperficie = asesino.level.getHeightmapPos(
                                    Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, new BlockPos(sx, sy, sz));
                            sy = posSuperficie.getY() + 0.5D;
                        }

                        invocarEnPosicion(asesino, sx, sy, sz);
                        asesino.sendMessage(new StringTextComponent(
                                "§8Un Cuervo Palido ha acudido al olor de tu pecado..."), Util.NIL_UUID);
                    }
                }
            }
        }
    }
}