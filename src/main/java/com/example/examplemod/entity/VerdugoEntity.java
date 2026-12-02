package com.example.examplemod.entity;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.MobEntity;
import net.minecraft.entity.ai.attributes.AttributeModifierMap;
import net.minecraft.entity.ai.attributes.Attributes;
import net.minecraft.entity.monster.MonsterEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.world.World;

public class VerdugoEntity extends MonsterEntity {

    public static final int TICKS_PREPARACION = 10;
    public static final int TICKS_RECUPERACION = 6;
    private static final DataParameter<Integer> TICK_IMPACTO =
            EntityDataManager.defineId(VerdugoEntity.class, DataSerializers.INT);

    private Vector3d posicionAnteriorDelJugador;

    public boolean registrarPosicionDelJugador(PlayerEntity jugador) {
        Vector3d posicion = jugador.position();
        boolean seMovio = posicionAnteriorDelJugador != null
                && posicion.distanceToSqr(posicionAnteriorDelJugador) > 1.0E-6D;
        posicionAnteriorDelJugador = posicion;
        return seMovio;
    }

    public VerdugoEntity(EntityType<? extends MonsterEntity> type, World world) {
        super(type, world);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(TICK_IMPACTO, 0);
    }

    public void fijarImpactoEn(int ticks) {
        entityData.set(TICK_IMPACTO, (int) level.getGameTime() + ticks);
    }

    public float ticksDesdeImpacto(float parcial) {
        int impacto = entityData.get(TICK_IMPACTO);
        if (impacto == 0) return Float.POSITIVE_INFINITY;
        return ((int) level.getGameTime() - impacto) + parcial;
    }

    public static AttributeModifierMap.MutableAttribute crearAtributos() {
        return MobEntity.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 200.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.25D)
                .add(Attributes.ATTACK_DAMAGE, 6.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D);
    }
}