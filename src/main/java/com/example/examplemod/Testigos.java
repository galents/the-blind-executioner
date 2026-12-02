package com.example.examplemod;

import java.util.List;

import com.example.examplemod.entity.CuervoEntity;
import com.example.examplemod.network.PaqueteAvisoHud;
import com.example.examplemod.network.RedMod;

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

    private static boolean invocarEnPosicion(PlayerEntity p, double x, double y, double z) {
        CuervoEntity cuervo = ModEntities.CUERVO.get().create(p.level);
        if (cuervo == null) return false;

        cuervo.moveTo(x, y, z, 0, 0);
        cuervo.setCustomName(new StringTextComponent("Pale Raven"));
        cuervo.getPersistentData().putBoolean(TAG, true);
        return p.level.addFreshEntity(cuervo);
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
                int nivel = ArbolDecision.nivelAmenaza(Pecados.getSangre(p), Pecados.getCodicia(p),
                        Pecados.getCobardia(p), Pecados.getReincidencias(p));
                d.putInt("be_nivel_vuelo", nivel);
                String vuelo = nivel >= 3 ? "ascenso evasivo" : nivel == 2 ? "espiral amplia" : "ascenso lento";
                ClienteIA.reflejarAccion(p, "Cuervo: " + vuelo);
                ClienteIA.registrar("ArbolDecision: Pale Raven inicia " + vuelo + " por amenaza N" + nivel);
                d.putString("be_cat", categoria);
                d.putInt("be_pts", puntos);
                d.putUUID("be_dueno", p.getUUID());
                cuervo.setTarget(null);
                cuervo.getNavigation().stop();
                cuervo.setNoGravity(true);
                cuervo.setGlowing(true);
                SincronizadorHud.sincronizar(p);

                p.level.playSound(null, cuervo.getX(), cuervo.getY(), cuervo.getZ(),
                        SoundEvents.PARROT_AMBIENT, SoundCategory.NEUTRAL, 1.2F, 0.5F);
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
        int nivel = Math.max(1, d.getInt("be_nivel_vuelo"));
        double subida = (0.03D + 0.04D * progreso) * (1.0D + (nivel - 1) * 0.45D);   // 0.03 -> 0.07 por tick (unos 5 bloques en total)
        double amplitud = nivel >= 3 ? 0.16D : nivel == 2 ? 0.10D : 0.03D;
        double vx = Math.cos(t * 0.2D) * amplitud;
        double vz = Math.sin(t * 0.2D) * amplitud;
        e.setDeltaMovement(vx, subida, vz);
        e.yRot = (float) Math.toDegrees(Math.atan2(vz, vx)) - 90.0F;
        e.yBodyRot = e.yRot;
        e.yHeadRot = e.yRot;

      // Pulso sonoro cada segundo (t % 20 == 0) con tono ascendente de 0.8F a 1.6F
        if (t % 20 == 0) {
            float pitch = 0.8F + ((float) progreso * 0.8F);
            e.level.playSound(null, e.getX(), e.getY(), e.getZ(),
                    SoundEvents.NOTE_BLOCK_HAT, SoundCategory.HOSTILE, 1.3F, pitch);
            e.level.playSound(null, e.getX(), e.getY(), e.getZ(),
                    SoundEvents.PARROT_AMBIENT, SoundCategory.HOSTILE, 0.9F, pitch);
        }

        if (t >= TICKS_ESCAPE) {
            d.putBoolean("be_delatando", false);
            PlayerEntity dueno = e.level.getPlayerByUUID(d.getUUID("be_dueno"));
            if (dueno != null) {
                SincronizadorHud.sincronizar(dueno);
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
                SincronizadorHud.sincronizar(dueno);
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
                    if (dueno instanceof ServerPlayerEntity) {
                        RedMod.enviarAJugador((ServerPlayerEntity) dueno,
                                new PaqueteAvisoHud("Obstrucci\u00f3n de la justicia", "Otro cuervo fue testigo"));
                    }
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
                } else {
                    Pecados.ajustar(dueno, d.getString("be_cat"), -d.getInt("be_pts"));
                    ClienteIA.reflejarAccion(dueno, "Cuervo silenciado: cargo retirado");
                    if (dueno instanceof ServerPlayerEntity) {
                        RedMod.enviarAJugador((ServerPlayerEntity) dueno,
                                new PaqueteAvisoHud("Testigo silenciado", "Crimen impune"));
                    }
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

                        boolean aparecio = invocarEnPosicion(asesino, sx, sy, sz);
                        if (aparecio && asesino instanceof ServerPlayerEntity) {
                            RedMod.enviarAJugador((ServerPlayerEntity) asesino,
                                    new PaqueteAvisoHud("Pale Raven", "El olor de tu pecado lo atrajo"));
                        }
                    }
                }
            }
        }
    }
}