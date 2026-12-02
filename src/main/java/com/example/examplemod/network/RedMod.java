package com.example.examplemod.network;

import java.util.Optional;

import com.example.examplemod.client.PaqueteSincronizarHud;

import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.network.NetworkDirection;
import net.minecraftforge.fml.network.NetworkRegistry;
import net.minecraftforge.fml.network.PacketDistributor;
import net.minecraftforge.fml.network.simple.SimpleChannel;

public class RedMod {

    private static final String PROTOCOL_VERSION = "5";

    public static final SimpleChannel CANAL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation("blindexecutioner", "main"),
            () -> PROTOCOL_VERSION,
            PROTOCOL_VERSION::equals,
            PROTOCOL_VERSION::equals
    );

    private static int idPaquete = 0;

    public static void registrar() {
        CANAL.registerMessage(
                idPaquete++,
                PaqueteSincronizarHud.class,
                PaqueteSincronizarHud::codificar,
                PaqueteSincronizarHud::decodificar,
                PaqueteSincronizarHud::manejar,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT)
        );
        CANAL.registerMessage(
                idPaquete++,
                PaqueteAvisoHud.class,
                PaqueteAvisoHud::codificar,
                PaqueteAvisoHud::decodificar,
                PaqueteAvisoHud::manejar,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT)
        );
    }

    public static void enviarAJugador(ServerPlayerEntity jugador, Object paquete) {
        if (jugador != null && jugador.connection != null) {
            CANAL.send(PacketDistributor.PLAYER.with(() -> jugador), paquete);
        }
    }
}