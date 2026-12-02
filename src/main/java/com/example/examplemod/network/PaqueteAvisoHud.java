package com.example.examplemod.network;

import java.util.function.Supplier;

import net.minecraft.network.PacketBuffer;
import net.minecraftforge.fml.network.NetworkEvent;

public final class PaqueteAvisoHud {
    private final String titulo;
    private final String detalle;
    private final String instruccion;

    public PaqueteAvisoHud(String titulo, String detalle) {
        this(titulo, detalle, "");
    }

    public PaqueteAvisoHud(String titulo, String detalle, String instruccion) {
        this.titulo = titulo;
        this.detalle = detalle;
        this.instruccion = instruccion;
    }

    public static void codificar(PaqueteAvisoHud aviso, PacketBuffer buffer) {
        buffer.writeUtf(aviso.titulo);
        buffer.writeUtf(aviso.detalle);
        buffer.writeUtf(aviso.instruccion);
    }

    public static PaqueteAvisoHud decodificar(PacketBuffer buffer) {
        return new PaqueteAvisoHud(buffer.readUtf(), buffer.readUtf(), buffer.readUtf());
    }

    public static void manejar(PaqueteAvisoHud aviso, Supplier<NetworkEvent.Context> contexto) {
        NetworkEvent.Context ctx = contexto.get();
        ctx.enqueueWork(() -> DatosHudCliente.mostrarAviso(aviso.titulo, aviso.detalle, aviso.instruccion));
        ctx.setPacketHandled(true);
    }
}
