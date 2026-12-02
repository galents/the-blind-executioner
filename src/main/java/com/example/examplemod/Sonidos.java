package com.example.examplemod;

import net.minecraft.entity.Entity;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.SoundEvents;

public class Sonidos {

    private static void tocar(Entity e, SoundEvent s, SoundCategory c, float vol, float pitch) {
        e.level.playSound(null, e.getX(), e.getY(), e.getZ(), s, c, vol, pitch);
    }

    private static float variacion(Entity e, float base, float rango) {
        return base + (e.level.random.nextFloat() - 0.5F) * rango;
    }

    // CUERVO: graznido de alarma al empezar a delatar
    public static void cuervoDelata(Entity cuervo) {
        tocar(cuervo, SoundEvents.PARROT_AMBIENT, SoundCategory.HOSTILE, 1.5F, 0.55F);
        tocar(cuervo, SoundEvents.PHANTOM_SWOOP, SoundCategory.HOSTILE, 0.9F, 1.5F);
    }

    // CUERVO: pulso de reloj; progreso va de 0 a 1
    public static void cuervoPulso(Entity cuervo, float progreso) {
        tocar(cuervo, SoundEvents.NOTE_BLOCK_BASEDRUM, SoundCategory.HOSTILE, 1.2F, 0.6F + progreso * 0.3F);
        tocar(cuervo, SoundEvents.NOTE_BLOCK_HAT, SoundCategory.HOSTILE, 0.9F, 0.7F + progreso * 0.9F);
        if (progreso > 0.7F) {
            tocar(cuervo, SoundEvents.PARROT_FLY, SoundCategory.HOSTILE, 0.8F, 0.6F);
        }
    }

    public static void testigoSilenciado(Entity jugador) {
        tocar(jugador, SoundEvents.SOUL_ESCAPE, SoundCategory.NEUTRAL, 1.0F, 0.8F);
    }

    public static void obstruccion(Entity jugador) {
        tocar(jugador, SoundEvents.ELDER_GUARDIAN_CURSE, SoundCategory.HOSTILE, 1.0F, 0.6F);
        tocar(jugador, SoundEvents.BELL_BLOCK, SoundCategory.HOSTILE, 1.5F, 0.4F);
    }

    // VERDUGO: campanada de citacion
    public static void campanaJuicio(Entity jugador) {
        tocar(jugador, SoundEvents.BELL_BLOCK, SoundCategory.HOSTILE, 2.0F, 0.5F);
        tocar(jugador, SoundEvents.BELL_RESONATE, SoundCategory.HOSTILE, 1.5F, 0.5F);
    }

    // VERDUGO: te oyo (fuerte = saltaste)
    public static void verdugoOye(Entity jugador, boolean fuerte) {
        if (fuerte) {
            tocar(jugador, SoundEvents.ENDERMAN_STARE, SoundCategory.HOSTILE, 0.9F, 0.55F);
        } else {
            tocar(jugador, SoundEvents.SOUL_ESCAPE, SoundCategory.HOSTILE, 1.2F, 0.6F);
        }
    }

    public static void verdugoPaso(Entity verdugo) {
        tocar(verdugo, SoundEvents.IRON_GOLEM_STEP, SoundCategory.HOSTILE, 1.5F, variacion(verdugo, 0.5F, 0.12F));
        tocar(verdugo, SoundEvents.CHAIN_STEP, SoundCategory.HOSTILE, 1.2F, variacion(verdugo, 0.6F, 0.25F));
    }

    // VERDUGO: levanta el hacha (0.5 s para esquivar)
    public static void verdugoPrepara(Entity verdugo) {
        tocar(verdugo, SoundEvents.PLAYER_ATTACK_SWEEP, SoundCategory.HOSTILE, 1.5F, 0.45F);
        tocar(verdugo, SoundEvents.WITHER_SKELETON_AMBIENT, SoundCategory.HOSTILE, 1.0F, 0.45F);
        tocar(verdugo, SoundEvents.CHAIN_HIT, SoundCategory.HOSTILE, 1.0F, 0.6F);
    }

    public static void verdugoTajo(Entity verdugo) {
        tocar(verdugo, SoundEvents.PLAYER_ATTACK_STRONG, SoundCategory.HOSTILE, 1.4F, 0.5F);
    }

    // Impacto con pitido agudo en el oido
    public static void verdugoImpacto(Entity jugador) {
        tocar(jugador, SoundEvents.IRON_GOLEM_ATTACK, SoundCategory.HOSTILE, 1.2F, 0.6F);
        tocar(jugador, SoundEvents.NOTE_BLOCK_BELL, SoundCategory.HOSTILE, 0.35F, 2.0F);
    }

    public static void perdon(Entity jugador) {
        tocar(jugador, SoundEvents.BELL_BLOCK, SoundCategory.NEUTRAL, 1.0F, 0.9F);
        tocar(jugador, SoundEvents.SOUL_ESCAPE, SoundCategory.NEUTRAL, 1.0F, 1.0F);
    }

    public static void ambienteArena(Entity jugador) {
        tocar(jugador, SoundEvents.AMBIENT_CAVE, SoundCategory.AMBIENT, 0.8F, variacion(jugador, 0.55F, 0.2F));
    }
}