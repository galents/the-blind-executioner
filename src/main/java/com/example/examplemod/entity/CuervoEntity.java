package com.example.examplemod.entity;

import net.minecraft.entity.CreatureEntity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.MobEntity;
import net.minecraft.entity.ai.attributes.AttributeModifierMap;
import net.minecraft.entity.ai.attributes.Attributes;
import net.minecraft.entity.ai.goal.LookAtGoal;
import net.minecraft.entity.ai.goal.LookRandomlyGoal;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.ai.goal.WaterAvoidingRandomWalkingGoal;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.particles.ItemParticleData;
import net.minecraft.particles.ParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvents;
import net.minecraft.world.World;
import net.minecraft.world.server.ServerWorld;

public class CuervoEntity extends CreatureEntity {

    public CuervoEntity(EntityType<? extends CreatureEntity> type, World world) {
        super(type, world);
        this.getPersistentData().putBoolean(com.example.examplemod.Testigos.TAG, true);
    }

    public static AttributeModifierMap.MutableAttribute crearAtributos() {
        return MobEntity.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 10.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.30D);
    }

    // IA AMBIENTAL EN REPOSO: camina lento y te observa fijamente si te acercas
    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new SwimGoal(this));
        this.goalSelector.addGoal(1, new WaterAvoidingRandomWalkingGoal(this, 0.65D));
        this.goalSelector.addGoal(2, new LookAtGoal(this, PlayerEntity.class, 16.0F, 1.0F));
        this.goalSelector.addGoal(3, new LookRandomlyGoal(this));
    }

    // 1) SONIDO Y PARTICULAS AL APARECER
    @Override
    public void onAddedToWorld() {
        super.onAddedToWorld();
        if (!this.level.isClientSide && this.level instanceof ServerWorld) {
            CompoundNBT d = this.getPersistentData();
            if (!d.getBoolean("be_spawn_fx")) {
                d.putBoolean("be_spawn_fx", true);
                ServerWorld sw = (ServerWorld) this.level;

                sw.playSound(null, this.getX(), this.getY(), this.getZ(),
                        SoundEvents.PARROT_AMBIENT, SoundCategory.HOSTILE, 1.2F, 0.45F);
                sw.playSound(null, this.getX(), this.getY(), this.getZ(),
                        SoundEvents.BAT_TAKEOFF, SoundCategory.HOSTILE, 1.0F, 0.7F);

                sw.sendParticles(ParticleTypes.SMOKE,
                        this.getX(), this.getY() + 0.3D, this.getZ(),
                        14, 0.25D, 0.25D, 0.25D, 0.03D);
                sw.sendParticles(ParticleTypes.SOUL,
                        this.getX(), this.getY() + 0.3D, this.getZ(),
                        5, 0.2D, 0.2D, 0.2D, 0.02D);
            }
        }
    }

    // 2) ESTELA Y ALETEO MIENTRAS HUYE HACIA EL CIELO
    @Override
    public void aiStep() {
        super.aiStep();

        if (!this.level.isClientSide) {
            boolean delatando = this.getPersistentData().getBoolean("be_delatando");
            if (this.isGlowing() != delatando) {
                this.setGlowing(delatando);
            }
        }

        if (this.isAlive() && this.isNoGravity()) {
            this.yRot += 6.0F;
            this.yBodyRot = this.yRot;
            this.yHeadRot = this.yRot;

            if (!this.level.isClientSide && this.level instanceof ServerWorld) {
                ServerWorld sw = (ServerWorld) this.level;

                if (this.tickCount % 10 == 0) {
                    sw.playSound(null, this.getX(), this.getY(), this.getZ(),
                            SoundEvents.PARROT_FLY, SoundCategory.HOSTILE, 1.1F, 0.65F);
                }

                if (this.tickCount % 2 == 0) {
                    sw.sendParticles(ParticleTypes.SQUID_INK,
                            this.getX(), this.getY(), this.getZ(),
                            2, 0.12D, 0.1D, 0.12D, 0.01D);
                    sw.sendParticles(ParticleTypes.ASH,
                            this.getX(), this.getY(), this.getZ(),
                            3, 0.18D, 0.15D, 0.18D, 0.01D);
                }
            }
        }
    }

    // 3) EFECTO DRAMATICO AL LOGRAR HUIR
    public void reproducirEfectoHuida() {
        if (!this.level.isClientSide && this.level instanceof ServerWorld) {
            ServerWorld sw = (ServerWorld) this.level;

            sw.playSound(null, this.getX(), this.getY(), this.getZ(),
                    SoundEvents.PHANTOM_FLAP, SoundCategory.HOSTILE, 1.4F, 0.7F);
            sw.playSound(null, this.getX(), this.getY(), this.getZ(),
                    SoundEvents.ENDERMAN_TELEPORT, SoundCategory.HOSTILE, 1.1F, 0.55F);

            sw.sendParticles(ParticleTypes.LARGE_SMOKE,
                    this.getX(), this.getY() + 0.3D, this.getZ(),
                    22, 0.3D, 0.3D, 0.3D, 0.05D);
            sw.sendParticles(ParticleTypes.SQUID_INK,
                    this.getX(), this.getY() + 0.3D, this.getZ(),
                    15, 0.25D, 0.25D, 0.25D, 0.08D);
            sw.sendParticles(ParticleTypes.SOUL,
                    this.getX(), this.getY() + 0.3D, this.getZ(),
                    8, 0.2D, 0.2D, 0.2D, 0.04D);
        }
    }

    // 4) ANIMACION DE CAIDA EN ESPIRAL, PLUMAS Y SONIDO AL MATARLO
    @Override
    protected void tickDeath() {
        ++this.deathTime;

        if (this.deathTime == 1) {
            this.setGlowing(false);
            this.setNoGravity(false);
            this.setDeltaMovement(this.getDeltaMovement().x * 0.5D, -0.18D, this.getDeltaMovement().z * 0.5D);
        }

        if (!this.onGround) {
            this.yRot += 28.0F;
            this.yBodyRot = this.yRot;
            this.yHeadRot = this.yRot;
        }

        if (!this.level.isClientSide && this.level instanceof ServerWorld) {
            ServerWorld sw = (ServerWorld) this.level;

            if (this.deathTime == 1) {
                sw.playSound(null, this.getX(), this.getY(), this.getZ(),
                        SoundEvents.PARROT_DEATH, SoundCategory.HOSTILE, 1.4F, 0.5F);
                sw.playSound(null, this.getX(), this.getY(), this.getZ(),
                        SoundEvents.BAT_DEATH, SoundCategory.HOSTILE, 1.1F, 0.6F);

                sw.sendParticles(new ItemParticleData(ParticleTypes.ITEM, new ItemStack(Items.FEATHER)),
                        this.getX(), this.getY() + 0.3D, this.getZ(),
                        20, 0.25D, 0.25D, 0.25D, 0.14D);
                sw.sendParticles(ParticleTypes.SQUID_INK,
                        this.getX(), this.getY() + 0.3D, this.getZ(),
                        14, 0.2D, 0.2D, 0.2D, 0.08D);
            } else if (this.deathTime % 3 == 0 && this.deathTime < 20) {
                sw.sendParticles(new ItemParticleData(ParticleTypes.ITEM, new ItemStack(Items.FEATHER)),
                        this.getX(), this.getY() + 0.2D, this.getZ(),
                        3, 0.15D, 0.15D, 0.15D, 0.05D);
                sw.sendParticles(ParticleTypes.SMOKE,
                        this.getX(), this.getY() + 0.2D, this.getZ(),
                        3, 0.15D, 0.15D, 0.15D, 0.02D);
            }

            if (this.deathTime == 20) {
                sw.sendParticles(ParticleTypes.LARGE_SMOKE,
                        this.getX(), this.getY() + 0.2D, this.getZ(),
                        12, 0.2D, 0.15D, 0.2D, 0.03D);
                sw.sendParticles(ParticleTypes.POOF,
                        this.getX(), this.getY() + 0.2D, this.getZ(),
                        8, 0.2D, 0.15D, 0.2D, 0.04D);
            }
        }

        if (this.deathTime >= 20) {
            this.remove();
        }
    }
}