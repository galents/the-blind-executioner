package com.example.examplemod;

import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

import com.example.examplemod.entity.VerdugoEntity;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.particles.ParticleTypes;
import net.minecraft.util.DamageSource;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.Util;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingHealEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = "blindexecutioner")
public class Verdugo {

    public static final String TAG = "be_verdugo";
    public static final int DURACION = 400; // Valor base de respaldo
    private static final Queue<Runnable> TAREAS_FIN_TICK = new ConcurrentLinkedQueue<>();

    @SubscribeEvent
    public static void alFinalizarTickServidor(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Runnable tarea;
        while ((tarea = TAREAS_FIN_TICK.poll()) != null) {
            tarea.run();
        }
    }

    // Bloquea la regeneracion de vida cuando hay un juicio N3 (Ejecucion) activo
    @SubscribeEvent
    public static void alCurarse(LivingHealEvent event) {
        LivingEntity e = event.getEntityLiving();
        if (e.level.isClientSide() || !(e instanceof PlayerEntity)) return;

        if (e.getPersistentData().getBoolean("be_bloqueo_cura")) {
            event.setCanceled(true);
        }
    }

    // Sobrecarga compatible con ComandoVerdugo y reconexion en DimensionArena
    public static void invocar(PlayerEntity p) {
        String sentenciaGuardada = p.getPersistentData().getString("be_sentencia_actual");
        invocar(p, sentenciaGuardada.isEmpty() ? "N1 - Peaje" : sentenciaGuardada);
    }

    public static void invocar(PlayerEntity p, String sentencia) {
        if (!(p instanceof ServerPlayerEntity)) return;
        ServerPlayerEntity sp = (ServerPlayerEntity) p;
        int nivel = parsearNivel(sentencia);
        sp.getPersistentData().putString("be_sentencia_actual", sentencia);

        // Se pospone hasta TickEvent.Phase.END cuando ServerWorld ya termino de actualizar entidades
        TAREAS_FIN_TICK.add(() -> {
            if (!sp.isAlive() || sp.connection == null) return;
            DimensionArena.enviarAArena(sp);

            // Evita invocar dos verdugos para el mismo jugador
            List<VerdugoEntity> cercanos = sp.level.getEntitiesOfClass(
                    VerdugoEntity.class, sp.getBoundingBox().inflate(128));
            for (VerdugoEntity otro : cercanos) {
                if (otro.getPersistentData().getBoolean(TAG)) return;
            }

            VerdugoEntity v = ModEntities.VERDUGO.get().create(sp.level);
            if (v == null) return;

            int duracionTicks = getDuracionPorNivel(nivel);
            String titulo = getNombreNivel(nivel);

            v.moveTo(sp.getX() + 15, sp.getY() + 3, sp.getZ(), 0, 0);
            v.setCustomName(new StringTextComponent("El Verdugo [" + titulo + "]"));
            v.setCustomNameVisible(true);
            v.setNoAi(true);
            v.setNoGravity(true);
            v.setInvulnerable(true);

            CompoundNBT d = v.getPersistentData();
            d.putBoolean(TAG, true);
            d.putInt("be_nivel", nivel);
            d.putInt("be_vduracion", duracionTicks);
            d.putInt("be_vticks", 0);
            d.putInt("be_cd", 0);
            d.putInt("be_ataque_prep", 0);
            d.putInt("be_snd_cd", 0);
            d.putInt("be_onda_cd", 0);
            d.putUUID("be_vdueno", sp.getUUID());
            d.putDouble("be_hx", sp.getX());
            d.putDouble("be_hy", sp.getY() + 1);
            d.putDouble("be_hz", sp.getZ());

            sp.getPersistentData().putBoolean("be_bloqueo_cura", nivel >= 3);
            sp.level.addFreshEntity(v);

            int segundos = duracionTicks / 20;
            String avisoExtra = (nivel >= 3) ? " §4[Curacion bloqueada]" : "";
            sp.sendMessage(new StringTextComponent(
                    "El Verdugo viene (" + titulo + "). Agachate y no hagas ruido por " + segundos + " segundos." + avisoExtra),
                    Util.NIL_UUID);
        });
    }

    @SubscribeEvent
    public static void alActualizar(LivingEvent.LivingUpdateEvent event) {
        LivingEntity e = event.getEntityLiving();
        if (e.level.isClientSide()) return;

        CompoundNBT d = e.getPersistentData();
        if (!d.getBoolean(TAG)) return;

        PlayerEntity owner = e.level.getPlayerByUUID(d.getUUID("be_vdueno"));
        if (owner == null || !owner.isAlive()) {
            if (owner != null) {
                owner.getPersistentData().remove("be_bloqueo_cura");
                owner.getPersistentData().remove("be_sentencia_actual");
                Pecados.reiniciar(owner);
                DimensionArena.limpiarDatosOrigen(owner);
            }
            e.remove();
            return;
        }

        int nivel = Math.max(1, d.getInt("be_nivel"));
        int duracionMax = d.contains("be_vduracion") ? d.getInt("be_vduracion") : getDuracionPorNivel(nivel);
        double velocidad = getVelocidadPorNivel(nivel);
        double radioCaminar = getRadioCaminarPorNivel(nivel);
        double radioSaltar = getRadioSaltarPorNivel(nivel);
        float dano = getDanoPorNivel(nivel);

        int t = d.getInt("be_vticks") + 1;
        d.putInt("be_vticks", t);

        int sndCd = d.getInt("be_snd_cd");
        if (sndCd > 0) d.putInt("be_snd_cd", sndCd - 1);

        int ondaCd = d.getInt("be_onda_cd");
        if (ondaCd > 0) d.putInt("be_onda_cd", ondaCd - 1);

        // 1) OIDO Y ONDAS VISUALES DE RUIDO
        boolean enAire = !owner.isOnGround();
        double radio = owner.isCrouching() ? 0 : (enAire ? radioSaltar : radioCaminar);

        if (radio > 0 && e.distanceTo(owner) <= radio) {
            d.putDouble("be_hx", owner.getX());
            d.putDouble("be_hy", owner.getY() + 1);
            d.putDouble("be_hz", owner.getZ());

            // Anillo de particulas en los pies del jugador indicando el eco detectado
            if (ondaCd <= 0 && e.level instanceof ServerWorld) {
                generarOndaRuido((ServerWorld) e.level, owner, enAire);
                d.putInt("be_onda_cd", 10);
            }

            // Susurro grave cuando detecta ruido (con cooldown de 2s para no saturar)
            if (sndCd <= 0) {
                e.level.playSound(null, owner.getX(), owner.getY(), owner.getZ(),
                        SoundEvents.SOUL_ESCAPE, SoundCategory.HOSTILE, 1.2F, 0.6F);
                d.putInt("be_snd_cd", 40);
            }
        }

        // 2) TELEGRAFIA DEL ATAQUE (0.5s de preparacion antes del golpe)
        int cd = d.getInt("be_cd");
        if (cd > 0) d.putInt("be_cd", cd - 1);

        int prep = d.getInt("be_ataque_prep");
        if (prep > 0) {
            // Se detiene mirando al jugador mientras alza el hacha
            double dxObj = owner.getX() - e.getX();
            double dzObj = owner.getZ() - e.getZ();
            float yawObj = (float) (Math.atan2(dzObj, dxObj) * 180.0 / Math.PI) - 90.0F;
            e.yRot = yawObj;
            e.yBodyRot = yawObj;
            e.yHeadRot = yawObj;

            prep--;
            d.putInt("be_ataque_prep", prep);

            if (prep == 0) {
                e.level.playSound(null, e.getX(), e.getY(), e.getZ(),
                        SoundEvents.PLAYER_ATTACK_STRONG, SoundCategory.HOSTILE, 1.4F, 0.5F);

                if (e.distanceTo(owner) < 3.1) {
                    owner.hurt(DamageSource.mobAttack(e), dano);
                    // Empuje seco acorde al golpe
                    double norm = Math.max(0.1, Math.sqrt(dxObj * dxObj + dzObj * dzObj));
                    owner.push((dxObj / norm) * 0.45, 0.25, (dzObj / norm) * 0.45);
                    owner.hurtMarked = true;
                }
                d.putInt("be_cd", 40);
            }
        } else {
            // 3) MOVIMIENTO: avanza hacia el ultimo punto donde te oyo
            double dx = d.getDouble("be_hx") - e.getX();
            double dy = d.getDouble("be_hy") - e.getY();
            double dz = d.getDouble("be_hz") - e.getZ();
            double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (dist > 1.0) {
                double paso = Math.min(velocidad, dist);
                float yaw = (float) (Math.atan2(dz, dx) * 180.0 / Math.PI) - 90.0F;
                e.moveTo(e.getX() + dx / dist * paso,
                         e.getY() + dy / dist * paso,
                         e.getZ() + dz / dist * paso, yaw, 0);

                // Pasos pesados y cadenas cada 15 ticks
                if (t % 15 == 0) {
                    e.level.playSound(null, e.getX(), e.getY(), e.getZ(),
                            SoundEvents.IRON_GOLEM_STEP, SoundCategory.HOSTILE, 1.5F, 0.5F);
                    e.level.playSound(null, e.getX(), e.getY(), e.getZ(),
                            SoundEvents.CHAIN_STEP, SoundCategory.HOSTILE, 1.2F, 0.6F);
                }
            }

            // Inicia telegrafia si esta en rango y sin cooldown
            if (e.distanceTo(owner) < 2.6 && cd <= 0) {
                d.putInt("be_ataque_prep", 10); // 10 ticks = 0.5 segundos para esquivar
                e.level.playSound(null, e.getX(), e.getY(), e.getZ(),
                        SoundEvents.PLAYER_ATTACK_SWEEP, SoundCategory.HOSTILE, 1.5F, 0.45F);
                e.level.playSound(null, e.getX(), e.getY(), e.getZ(),
                        SoundEvents.ANVIL_LAND, SoundCategory.HOSTILE, 0.5F, 0.4F);

                if (e.level instanceof ServerWorld) {
                    ((ServerWorld) e.level).sendParticles(ParticleTypes.SWEEP_ATTACK,
                            e.getX(), e.getY() + 1.2D, e.getZ(),
                            3, 0.4D, 0.2D, 0.4D, 0.0D);
                }
            }
        }

        // Latido por cercania cuando esta a menos de 7 bloques
        if (e.distanceTo(owner) < 7.0 && t % 20 == 0) {
            e.level.playSound(null, owner.getX(), owner.getY(), owner.getZ(),
                    SoundEvents.NOTE_BLOCK_BASEDRUM, SoundCategory.HOSTILE, 1.2F, 0.5F);
        }

        // 4) VEREDICTO: sobreviviste
        if (t >= duracionMax) {
            owner.getPersistentData().remove("be_bloqueo_cura");
            owner.getPersistentData().remove("be_sentencia_actual");
            Pecados.reiniciar(owner);
            owner.sendMessage(new StringTextComponent(
                    "Sobreviviste. El Verdugo baja el hacha y te perdona."), Util.NIL_UUID);
            e.remove();
            if (owner instanceof ServerPlayerEntity) {
                ServerPlayerEntity sp = (ServerPlayerEntity) owner;
                TAREAS_FIN_TICK.add(() -> {
                    if (sp.isAlive() && sp.connection != null) {
                        DimensionArena.regresarDeArena(sp);
                    }
                });
            }
        }
    }

    private static void generarOndaRuido(ServerWorld sw, PlayerEntity p, boolean ruidoAlto) {
        int puntos = 16;
        double radioAnillo = ruidoAlto ? 1.4D : 1.0D;
        for (int i = 0; i < puntos; i++) {
            double ang = (2.0 * Math.PI * i) / puntos;
            double px = p.getX() + Math.cos(ang) * radioAnillo;
            double pz = p.getZ() + Math.sin(ang) * radioAnillo;
            sw.sendParticles(
                    ruidoAlto ? ParticleTypes.CRIMSON_SPORE : ParticleTypes.SOUL,
                    px, p.getY() + 0.12D, pz,
                    1, 0.0D, 0.02D, 0.0D, 0.01D);
        }
    }

    private static int parsearNivel(String sentencia) {
        if (sentencia == null) return 1;
        if (sentencia.contains("N3") || sentencia.toLowerCase().contains("ejecucion")) return 3;
        if (sentencia.contains("N2") || sentencia.toLowerCase().contains("castigo")) return 2;
        return 1;
    }

    private static String getNombreNivel(int nivel) {
        if (nivel == 3) return "N3 - Ejecucion";
        if (nivel == 2) return "N2 - Castigo";
        return "N1 - Peaje";
    }

    private static int getDuracionPorNivel(int nivel) {
        if (nivel == 3) return 700; // 35 segundos
        if (nivel == 2) return 500; // 25 segundos
        return 300; // 15 segundos
    }

    private static double getVelocidadPorNivel(int nivel) {
        if (nivel == 3) return 0.28;
        if (nivel == 2) return 0.23;
        return 0.18;
    }

    private static double getRadioCaminarPorNivel(int nivel) {
        if (nivel == 3) return 16.0;
        if (nivel == 2) return 12.0;
        return 8.0;
    }

    private static double getRadioSaltarPorNivel(int nivel) {
        if (nivel == 3) return 32.0;
        if (nivel == 2) return 26.0;
        return 20.0;
    }

    private static float getDanoPorNivel(int nivel) {
        if (nivel == 3) return 9.0F; // 4.5 corazones
        if (nivel == 2) return 7.0F; // 3.5 corazones
        return 5.0F; // 2.5 corazones
    }
}