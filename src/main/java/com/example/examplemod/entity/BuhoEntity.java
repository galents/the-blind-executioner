package com.example.examplemod.entity;

import java.util.List;

import com.example.examplemod.DimensionArena;
import com.example.examplemod.ModEntities;
import com.example.examplemod.Pecados;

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
import net.minecraft.util.Util;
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
        if (p.level.isDay()) return;

        CompoundNBT pData = p.getPersistentData();
        int cd = pData.getInt("be_buho_cd");
        if (cd > 0) {
            pData.putInt("be_buho_cd", cd - 1);
            return;
        }

        // Revisa cada 10 segundos (200 ticks)
        if (p.tickCount % 200 != 0) return;

        int totalPecados = Pecados.getSangre(p) + Pecados.getCodicia(p) + Pecados.getCobardia(p);
        if (totalPecados < 3) return;

        // 12% de probabilidad por chequeo nocturno
        if (p.getRandom().nextFloat() > 0.12F) return;

        List<BuhoEntity> cercanos = p.level.getEntitiesOfClass(
                BuhoEntity.class, p.getBoundingBox().inflate(32));
        if (!cercanos.isEmpty()) return;

        BuhoEntity buho = ModEntities.BUHO.get().create(p.level);
        if (buho == null) return;

        double angulo = p.getRandom().nextDouble() * Math.PI * 2;
        double bx = p.getX() + Math.cos(angulo) * 8.0;
        double bz = p.getZ() + Math.sin(angulo) * 8.0;
        buho.moveTo(bx, p.getY() + 2.0, bz, 0, 0);
        buho.setCustomName(new StringTextComponent("Buho de Presagio"));
        buho.setNoGravity(true);

        CompoundNBT d = buho.getPersistentData();
        d.putBoolean(TAG, true);
        d.putInt("be_bticks", 0);
        d.putUUID("be_bdueno", p.getUUID());

        p.level.addFreshEntity(buho);
        pData.putInt("be_buho_cd", 6000); // Cooldown de 5 minutos

        p.level.playSound(null, bx, p.getY() + 2.0, bz,
                SoundEvents.AMBIENT_CAVE, SoundCategory.AMBIENT, 1.2F, 0.7F);
        p.sendMessage(new StringTextComponent(
                "§7Un Buho de Presagio te observa en la oscuridad... Acercate e interactua con el."), Util.NIL_UUID);
    }

    // Mira al jugador mientras flota y desaparece a los 15 segundos
    @SubscribeEvent
    public static void alActualizarBuho(LivingEvent.LivingUpdateEvent event) {
        LivingEntity e = event.getEntityLiving();
        if (e.level.isClientSide() || !(e instanceof BuhoEntity)) return;

        CompoundNBT d = e.getPersistentData();
        if (!d.getBoolean(TAG)) return;

        int t = d.getInt("be_bticks") + 1;
        d.putInt("be_bticks", t);

        PlayerEntity dueno = e.level.getPlayerByUUID(d.getUUID("be_bdueno"));
        if (dueno != null) {
            double dx = dueno.getX() - e.getX();
            double dz = dueno.getZ() - e.getZ();
            float yaw = (float) (Math.atan2(dz, dx) * 180.0 / Math.PI) - 90.0F;
            e.yRot = yaw;
            e.yHeadRot = yaw;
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

        PlayerEntity p = event.getPlayer();
        if (p.level.isClientSide()) return;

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
            Pecados.ajustar(p, mayorCat, -1);
            p.sendMessage(new StringTextComponent(
                    "§bEl Buho acepta tu arrepentimiento (-1 en " + mayorCat + ")."), Util.NIL_UUID);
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