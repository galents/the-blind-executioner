package com.example.examplemod;

import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

import com.example.examplemod.entity.VerdugoEntity;
import com.example.examplemod.network.PaqueteAvisoHud;
import com.example.examplemod.network.RedMod;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.particles.ParticleTypes;
import net.minecraft.util.DamageSource;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingHealEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = "blindexecutioner")
public class Verdugo {

    public static final String TAG = "be_verdugo";
    public static final int DURACION = 20 * 20;
    private static final java.util.Map<VerdugoEntity, TelemetriaArena> RONDAS = new java.util.WeakHashMap<>();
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
            if (!sp.level.dimension().equals(DimensionArena.ARENA_KEY)) return;

            // Evita invocar dos verdugos para el mismo jugador
            List<VerdugoEntity> cercanos = sp.level.getEntitiesOfClass(
                    VerdugoEntity.class, sp.getBoundingBox().inflate(128));
            for (VerdugoEntity otro : cercanos) {
                if (esDe(otro, sp)) return;
            }

            VerdugoEntity v = ModEntities.VERDUGO.get().create(sp.level);
            if (v == null) return;

            String titulo = getNombreNivel(nivel);

            double altura = DimensionArena.PISO_Y + 1.0D;
            v.moveTo(0.5D, altura, -7.5D, 0.0F, 0.0F);
            v.setCustomName(new StringTextComponent("The Executioner [" + titulo + "]"));
            v.setNoAi(true);
            v.setNoGravity(true);
            v.setInvulnerable(true);

            CompoundNBT d = v.getPersistentData();
            d.putBoolean(TAG, true);
            d.putInt("be_nivel", nivel);
            d.putInt("be_quietud", 0);
            d.putInt("be_vticks", 0);
            d.putInt("be_cd", 0);
            d.putInt("be_ataque_prep", 0);
            d.putInt("be_snd_cd", 0);
            d.putInt("be_onda_cd", 0);
            d.putUUID("be_vdueno", sp.getUUID());
            iniciarAproximacion(d, sp);

            v.registrarPosicionDelJugador(sp);
            if (!sp.level.addFreshEntity(v)) return;
            sp.getPersistentData().putBoolean("be_bloqueo_cura", nivel >= 3);
            RONDAS.put(v, new TelemetriaArena(sp));
            sp.getPersistentData().putString("be_sentencia_anterior", sentencia);
            SincronizadorHud.sincronizar(sp);

            String instruccion = "Qu\u00e9date inm\u00f3vil 20 segundos. Moverte reinicia el contador.";
            if (nivel >= 3) instruccion += " curaci\u00f3n bloqueada.";
            RedMod.enviarAJugador(sp, new PaqueteAvisoHud("The Executioner se acerca", titulo, instruccion));
        });
    }

    @SubscribeEvent
    public static void alActualizar(LivingEvent.LivingUpdateEvent event) {
        if (!(event.getEntityLiving() instanceof VerdugoEntity)) return;
        VerdugoEntity e = (VerdugoEntity) event.getEntityLiving();
        if (e.level.isClientSide()) return;

        CompoundNBT d = e.getPersistentData();
        if (!d.getBoolean(TAG)) return;

        PlayerEntity owner = e.level.getPlayerByUUID(d.getUUID("be_vdueno"));
        if (owner == null || !owner.isAlive()) {
            TelemetriaArena ronda = RONDAS.remove(e);
            if (ronda != null) ronda.terminar(d.getInt("be_vticks"), owner == null ? null : false);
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
        double velocidad = getVelocidadPorNivel(nivel);
        boolean conPrediccion = d.contains("be_p_supervivencia");
        double probabilidad = d.getDouble("be_p_supervivencia");
        boolean sigiloso = "sigiloso".equals(d.getString("be_perfil_ia"));
        int espera = conPrediccion ? d.getInt("be_espera_ia") : 0;
        if (espera > 0) d.putInt("be_espera_ia", espera - 1);
        if (conPrediccion) velocidad *= 0.85 + 0.5 * probabilidad + (sigiloso ? 0 : 0.10);
        double radioCaminar = getRadioCaminarPorNivel(nivel);
        double radioSaltar = getRadioSaltarPorNivel(nivel);
        float dano = getDanoPorNivel(nivel);

        int t = d.getInt("be_vticks") + 1;
        d.putInt("be_vticks", t);
        boolean seMovio = e.registrarPosicionDelJugador(owner);
        int quietudAnterior = d.getInt("be_quietud");
        d.putInt("be_quietud", seMovio ? 0 : quietudAnterior + 1);
        if (seMovio && quietudAnterior > 0) SincronizadorHud.sincronizar(owner);
        TelemetriaArena ronda = RONDAS.get(e);
        if (ronda != null) ronda.medir(owner, e, t);

        int sndCd = d.getInt("be_snd_cd");
        if (sndCd > 0) d.putInt("be_snd_cd", sndCd - 1);

        int ondaCd = d.getInt("be_onda_cd");
        if (ondaCd > 0) d.putInt("be_onda_cd", ondaCd - 1);

        boolean enArena = e.level.dimension().equals(DimensionArena.ARENA_KEY);
        double alturaArena = DimensionArena.PISO_Y + 1.0D;
        if (enArena) {
            if (!DimensionArena.dentroDeLaSala(e)) {
                e.moveTo(0.5D, alturaArena, -7.5D, 0.0F, 0.0F);
                iniciarAproximacion(d, owner);
            } else if (e.getY() != alturaArena) {
                e.setPos(e.getX(), alturaArena, e.getZ());
            }
        }

        // 1) OIDO Y ONDAS VISUALES DE RUIDO
        boolean enAire = !owner.isOnGround();
        double radio = owner.isCrouching() ? 0 : (enAire ? radioSaltar : radioCaminar);

        boolean oyeMovimiento = seMovio && radio > 0.0D && e.distanceTo(owner) <= radio;
        if (oyeMovimiento) {
            d.putDouble("be_hx", owner.getX());
            d.putDouble("be_hy", owner.getY());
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

        if (t % 5 == 0) {
            ((ServerWorld) e.level).sendParticles(ParticleTypes.ASH,
                    e.getX(), e.getY() + 0.3D, e.getZ(), 3, 0.30D, 0.18D, 0.30D, 0.01D);
        }

        // 2) TELEGRAFIA DEL ATAQUE (0.5s de preparacion antes del golpe)
        int cd = d.getInt("be_cd");
        if (cd > 0) d.putInt("be_cd", cd - 1);

        int prep = d.getInt("be_ataque_prep");
        if (prep > 0) {
            // Apunta al ruido al levantar el arma y mantiene el rumbo durante el tajo.
            if (prep > 3 && d.contains("be_rumbo_ataque")) {
                girarHacia(e, d.getFloat("be_rumbo_ataque"), 12.0F);
            }

            prep--;
            d.putInt("be_ataque_prep", prep);
            e.fijarImpactoEn(prep);

            if (prep == 0) {
                e.level.playSound(null, e.getX(), e.getY(), e.getZ(),
                        SoundEvents.PLAYER_ATTACK_STRONG, SoundCategory.HOSTILE, 1.2F, 0.65F);
                e.level.playSound(null, e.getX(), e.getY(), e.getZ(),
                        SoundEvents.ANVIL_LAND, SoundCategory.HOSTILE, 0.35F, 0.65F);

                double rumbo = Math.toRadians(e.yBodyRot);
                double frenteX = -Math.sin(rumbo);
                double frenteZ = Math.cos(rumbo);
                ((ServerWorld) e.level).sendParticles(ParticleTypes.SWEEP_ATTACK,
                        e.getX() + frenteX, e.getY() + 1.2D, e.getZ() + frenteZ,
                        0, 0.0D, 0.0D, 0.0D, 0.0D);

                double dx = owner.getX() - e.getX();
                double dz = owner.getZ() - e.getZ();
                double distanciaHorizontal = Math.hypot(dx, dz);
                boolean alFrente = distanciaHorizontal < 0.1D
                        || dx * frenteX + dz * frenteZ >= distanciaHorizontal * 0.35D;
                if (alFrente && e.distanceTo(owner) < 3.1 && e.canSee(owner) && owner.hurt(DamageSource.mobAttack(e), dano)) {
                    if (ronda != null) ronda.registrarGolpe(t);
                    owner.push(frenteX * 0.45D, 0.25D, frenteZ * 0.45D);
                    owner.hurtMarked = true;
                }
                d.putInt("be_cd", 40);
            }
        } else {
            // 3) MOVIMIENTO: avanza hacia el ultimo punto donde te oyo
            double dx = d.getDouble("be_hx") - e.getX();
            double dy = enArena ? 0.0D : d.getDouble("be_hy") - e.getY();
            double dz = d.getDouble("be_hz") - e.getZ();
            double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
            boolean aproximacionInicial = d.getBoolean("be_aproximacion_inicial");
            double distanciaDeParada = aproximacionInicial ? 2.85D : 1.0D;
            if (dist > distanciaDeParada && (aproximacionInicial || espera == 0)) {
                double paso = Math.min(velocidad, dist - distanciaDeParada);
                float yaw = (float) (Math.atan2(dz, dx) * 180.0 / Math.PI) - 90.0F;
                girarHacia(e, yaw, 8.0F);
                Vector3d posicionAnterior = e.position();
                e.move(MoverType.SELF, new Vector3d(dx, dy, dz).scale(paso / dist));

                // Pasos pesados y cadenas cada 15 ticks
                if (t % 15 == 0 && e.position().distanceToSqr(posicionAnterior) > 1.0E-6D) {
                    e.level.playSound(null, e.getX(), e.getY(), e.getZ(),
                            SoundEvents.IRON_GOLEM_STEP, SoundCategory.HOSTILE, 1.25F, 0.65F);
                    e.level.playSound(null, e.getX(), e.getY(), e.getZ(),
                            SoundEvents.CHAIN_STEP, SoundCategory.HOSTILE, 0.8F, 0.70F + e.getRandom().nextFloat() * 0.12F);
                }
            }

            if (aproximacionInicial && (oyeMovimiento || dist <= distanciaDeParada + 1.0E-6D)) {
                d.putBoolean("be_aproximacion_inicial", false);
                if (!oyeMovimiento) {
                    d.putDouble("be_hx", e.getX());
                    d.putDouble("be_hz", e.getZ());
                }
            }

            // Hace falta un ruido nuevo para iniciar otro tajo.
            if (oyeMovimiento && e.distanceTo(owner) < 2.6D && cd <= 0 && e.canSee(owner)) {
                double dxObjetivo = owner.getX() - e.getX();
                double dzObjetivo = owner.getZ() - e.getZ();
                float rumboAtaque = Math.hypot(dxObjetivo, dzObjetivo) < 0.1D ? e.yBodyRot
                        : (float) Math.toDegrees(Math.atan2(dzObjetivo, dxObjetivo)) - 90.0F;
                d.putFloat("be_rumbo_ataque", rumboAtaque);
                d.putInt("be_ataque_prep", VerdugoEntity.TICKS_PREPARACION);
                e.fijarImpactoEn(VerdugoEntity.TICKS_PREPARACION);
                e.level.playSound(null, e.getX(), e.getY(), e.getZ(),
                        SoundEvents.CHAIN_BREAK, SoundCategory.HOSTILE, 0.7F, 0.65F);
            }
        }

        // 4) VEREDICTO: sobreviviste
        if (ticksRestantes(e) == 0 && owner.isAlive()) {
            if (ronda != null) {
                RONDAS.remove(e);
                ronda.terminar(t, true);
            }
            owner.getPersistentData().remove("be_bloqueo_cura");
            owner.getPersistentData().remove("be_sentencia_actual");
            Pecados.reiniciar(owner);
            e.remove();
            if (owner instanceof ServerPlayerEntity) {
                ServerPlayerEntity sp = (ServerPlayerEntity) owner;
                TAREAS_FIN_TICK.add(() -> {
                    if (sp.isAlive() && sp.connection != null) {
                        DimensionArena.regresarDeArena(sp);
                        RedMod.enviarAJugador(sp,
                                new PaqueteAvisoHud("Sobreviviste", "The Executioner baja el hacha"));
                    }
                });
            }
        }
    }

    private static void iniciarAproximacion(CompoundNBT datos, PlayerEntity jugador) {
        datos.putBoolean("be_aproximacion_inicial", true);
        datos.putDouble("be_hx", jugador.getX());
        datos.putDouble("be_hy", jugador.getY());
        datos.putDouble("be_hz", jugador.getZ());
    }

    private static void girarHacia(VerdugoEntity verdugo, float rumbo, float maximoPorTick) {
        float diferencia = MathHelper.wrapDegrees(rumbo - verdugo.yRot);
        verdugo.yRot += MathHelper.clamp(diferencia, -maximoPorTick, maximoPorTick);
        verdugo.yBodyRot = verdugo.yRot;
        verdugo.yHeadRot = verdugo.yRot;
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

    public static int ticksRestantes(VerdugoEntity verdugo) {
        return Math.max(0, DURACION - verdugo.getPersistentData().getInt("be_quietud"));
    }

    public static boolean esDe(VerdugoEntity verdugo, PlayerEntity jugador) {
        CompoundNBT datos = verdugo.getPersistentData();
        return datos.getBoolean(TAG) && datos.hasUUID("be_vdueno")
                && jugador.getUUID().equals(datos.getUUID("be_vdueno"));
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