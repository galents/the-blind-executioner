package com.example.examplemod.entity;

import java.util.List;

import com.example.examplemod.ArbolDecision;
import com.example.examplemod.ClienteIA;
import com.example.examplemod.DimensionArena;
import com.example.examplemod.ModEntities;
import com.example.examplemod.Pecados;
import com.example.examplemod.network.PaqueteAvisoHud;
import com.example.examplemod.network.RedMod;

import net.minecraft.entity.CreatureEntity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.MobEntity;
import net.minecraft.entity.ai.attributes.AttributeModifierMap;
import net.minecraft.entity.ai.attributes.Attributes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.particles.ParticleTypes;
import net.minecraft.util.Hand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.world.World;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = "blindexecutioner")
public class BuhoEntity extends CreatureEntity {

    public static final String TAG = "be_buho_presagio";
    private static final int DURACION_PRESAGIO = 300; // 15 segundos
    private static final int ENFRIAMIENTO_PRESAGIO = 6000; // 5 minutos

    public BuhoEntity(EntityType<? extends CreatureEntity> type, World world) {
        super(type, world);
    }

    public static AttributeModifierMap.MutableAttribute crearAtributos() {
        return MobEntity.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 14.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.28D);
    }

    // Aparición rara de noche cuando el jugador ya acumuló pecados
    @SubscribeEvent
    public static void alTickJugador(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (!(event.player instanceof ServerPlayerEntity)) return;

        ServerPlayerEntity p = (ServerPlayerEntity) event.player;
        if (p.level.dimension().equals(DimensionArena.ARENA_KEY)) return;

        CompoundNBT pData = p.getPersistentData();
        int cd = pData.getInt("be_buho_cd");
        if (cd > 0) {
            pData.putInt("be_buho_cd", cd - 1);
            return;
        }

        // Revisa cada 10 segundos durante la noche.
        if (p.level.isDay() || p.tickCount % 200 != 0) return;

        int totalPecados = Pecados.getSangre(p) + Pecados.getCodicia(p) + Pecados.getCobardia(p);
        if (totalPecados < 3) return;

        int nivel = amenaza(p);
        float probabilidad = nivel >= 3 ? 0.45F : nivel == 2 ? 0.25F : 0.12F;
        if (p.getRandom().nextFloat() >= probabilidad) return;

        if (invocarPresagio(p)) pData.putInt("be_buho_cd", ENFRIAMIENTO_PRESAGIO);
    }

    private static int amenaza(PlayerEntity jugador) {
        return ArbolDecision.nivelAmenaza(Pecados.getSangre(jugador), Pecados.getCodicia(jugador),
                Pecados.getCobardia(jugador), Pecados.getReincidencias(jugador));
    }

    public static boolean invocarPresagio(ServerPlayerEntity jugador) {
        if (jugador.level.dimension().equals(DimensionArena.ARENA_KEY)) return false;
        List<BuhoEntity> cercanos = jugador.level.getEntitiesOfClass(BuhoEntity.class,
                jugador.getBoundingBox().inflate(32), buho -> buho.isAlive()
                        && buho.getPersistentData().hasUUID("be_bdueno")
                        && jugador.getUUID().equals(buho.getPersistentData().getUUID("be_bdueno")));
        if (!cercanos.isEmpty()) return false;

        BuhoEntity buho = ModEntities.BUHO.get().create(jugador.level);
        if (buho == null) return false;

        int nivel = amenaza(jugador);
        int perdon = nivel >= 3 ? 2 : 1;
        double distancia = nivel >= 2 ? 1.8D : 2.7D;
        double rumbo = Math.toRadians(jugador.yRot);
        double altura = jugador.getY() + 0.35D;
        for (int i = 0; i < 8; i++) {
            double angulo = rumbo + i * Math.PI / 4.0D;
            buho.moveTo(jugador.getX() - Math.sin(angulo) * distancia, altura,
                    jugador.getZ() + Math.cos(angulo) * distancia, 0.0F, 0.0F);
            if (jugador.level.noCollision(buho) && jugador.canSee(buho)) {
                buho.setCustomName(new StringTextComponent("Omen Owl"));
                buho.setNoGravity(true);
                CompoundNBT datos = buho.getPersistentData();
                datos.putBoolean(TAG, true);
                datos.putInt("be_nivel_amenaza", nivel);
                datos.putInt("be_perdon", perdon);
                datos.putUUID("be_bdueno", jugador.getUUID());
                datos.putDouble("be_altura_base", altura);
                if (!jugador.level.addFreshEntity(buho)) return false;
                jugador.level.playSound(null, buho.getX(), altura, buho.getZ(),
                        SoundEvents.AMBIENT_CAVE, SoundCategory.AMBIENT, 1.2F, 0.7F);
                ClienteIA.reflejarAccion(jugador, "Buho: ofrece clemencia");
                ClienteIA.registrar("ArbolDecision: Omen Owl ofrece hasta " + perdon
                        + " puntos de clemencia a " + distancia + " bloques por amenaza N" + nivel);
                RedMod.enviarAJugador(jugador, new PaqueteAvisoHud("Omen Owl",
                        "15 s para reducir hasta " + perdon + " de tu pecado mayor", "Ag\u00e1chate y haz clic derecho con la mano principal vac\u00eda."));
                return true;
            }
        }
        return false;
    }

    // Mira al jugador mientras flota y desaparece a los 15 segundos
    @SubscribeEvent
    public static void alActualizarBuho(LivingEvent.LivingUpdateEvent event) {
        LivingEntity e = event.getEntityLiving();
        if (e.level.isClientSide() || !(e instanceof BuhoEntity)) return;

        CompoundNBT d = e.getPersistentData();
        if (!d.getBoolean(TAG) || !d.hasUUID("be_bdueno") || !e.isAlive()) return;

        int t = d.getInt("be_bticks") + 1;
        d.putInt("be_bticks", t);

        if (!d.contains("be_altura_base")) d.putDouble("be_altura_base", e.getY());
        int nivel = d.getInt("be_nivel_amenaza");
        double altura = d.getDouble("be_altura_base") + Math.sin(t * 0.18D) * (nivel >= 2 ? 0.28D : 0.16D);
        if (e.level.noCollision(e, e.getBoundingBox().move(0.0D, altura - e.getY(), 0.0D))) {
            e.setPos(e.getX(), altura, e.getZ());
        }

        PlayerEntity dueno = e.level.getPlayerByUUID(d.getUUID("be_bdueno"));
        if (dueno != null) {
            double dx = dueno.getX() - e.getX();
            double dz = dueno.getZ() - e.getZ();
            float yaw = (float) (Math.atan2(dz, dx) * 180.0 / Math.PI) - 90.0F;
            e.yRot += MathHelper.clamp(MathHelper.wrapDegrees(yaw - e.yRot), -8.0F, 8.0F);
            e.yBodyRot = e.yRot;
            e.yHeadRot = e.yRot;
        }

        if (t >= DURACION_PRESAGIO) {
            if (e.level instanceof ServerWorld) {
                ((ServerWorld) e.level).sendParticles(ParticleTypes.SMOKE,
                        e.getX(), e.getY() + 0.4, e.getZ(), 15, 0.3, 0.3, 0.3, 0.02);
            }
            e.remove();
        }
    }

    // Si el jugador le da clic derecho antes de que se vaya, le perdona 1 punto de su pecado más alto
    @SubscribeEvent
    public static void alInteractuarBuho(PlayerInteractEvent.EntityInteract event) {
        if (event.getHand() != Hand.MAIN_HAND) return;
        if (!(event.getTarget() instanceof BuhoEntity)) return;

        BuhoEntity buho = (BuhoEntity) event.getTarget();
        if (!buho.getPersistentData().getBoolean(TAG)) return;

        if (!(event.getPlayer() instanceof ServerPlayerEntity) || !buho.isAlive()) return;
        ServerPlayerEntity p = (ServerPlayerEntity) event.getPlayer();
        CompoundNBT datos = buho.getPersistentData();
        if (!datos.hasUUID("be_bdueno") || !p.getUUID().equals(datos.getUUID("be_bdueno"))) return;
        if (!p.isCrouching() || !p.getMainHandItem().isEmpty()) {
            RedMod.enviarAJugador(p, new PaqueteAvisoHud("Pide clemencia",
                    "Ag\u00e1chate e interact\u00faa con la mano principal vac\u00eda"));
            return;
        }

        int sangre = Pecados.getSangre(p);
        int codicia = Pecados.getCodicia(p);
        int cobardia = Pecados.getCobardia(p);

        String mayorCat = "sangre";
        int mayorVal = sangre;
        if (codicia > mayorVal) {
            mayorCat = "codicia";
            mayorVal = codicia;
        }
        if (cobardia > mayorVal) {
            mayorCat = "cobardia";
            mayorVal = cobardia;
        }

        if (mayorVal > 0) {
            int perdon = Math.min(mayorVal, Math.max(1, datos.getInt("be_perdon")));
            Pecados.ajustar(p, mayorCat, -perdon);
            ClienteIA.reflejarAccion(p, "Buho: -" + perdon + " en " + mayorCat);
            RedMod.enviarAJugador(p, new PaqueteAvisoHud("Clemencia concedida", "-" + perdon + " en " + mayorCat));
        } else {
            RedMod.enviarAJugador(p, new PaqueteAvisoHud("Nada que perdonar", "Omen Owl se retira"));
        }

        if (buho.level instanceof ServerWorld) {
            ((ServerWorld) buho.level).sendParticles(ParticleTypes.SOUL,
                    buho.getX(), buho.getY() + 0.4, buho.getZ(), 20, 0.3, 0.3, 0.3, 0.03);
        }
        p.level.playSound(null, buho.getX(), buho.getY(), buho.getZ(),
                SoundEvents.SOUL_ESCAPE, SoundCategory.AMBIENT, 1.0F, 1.2F);
        buho.remove();
    }
}