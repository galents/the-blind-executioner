package com.example.examplemod.client;

import java.util.function.Supplier;

import com.example.examplemod.network.DatosHudCliente;

import net.minecraft.network.PacketBuffer;
import net.minecraftforge.fml.network.NetworkEvent;

public class PaqueteSincronizarHud {

    private final int sangre;
    private final int codicia;
    private final int cobardia;
    private final int reincidencias;
    private final boolean enArena;
    private final int ticksRestantes;
    private final int nivelRuido;
    private final float distanciaVerdugo;
    private final float riesgoIA;
    private final int ticksTestigo;

    public PaqueteSincronizarHud(int sangre, int codicia, int cobardia, int reincidencias,
                                 boolean enArena, int ticksRestantes,
                                 int nivelRuido, float distanciaVerdugo, float riesgoIA, int ticksTestigo) {
        this.sangre = sangre;
        this.codicia = codicia;
        this.cobardia = cobardia;
        this.reincidencias = reincidencias;
        this.enArena = enArena;
        this.ticksRestantes = ticksRestantes;
        this.nivelRuido = nivelRuido;
        this.distanciaVerdugo = distanciaVerdugo;
        this.riesgoIA = riesgoIA;
        this.ticksTestigo = ticksTestigo;
    }

    // El orden de escritura y lectura debe ser exactamente el mismo
    public static void codificar(PaqueteSincronizarHud m, PacketBuffer buf) {
        buf.writeInt(m.sangre);
        buf.writeInt(m.codicia);
        buf.writeInt(m.cobardia);
        buf.writeInt(m.reincidencias);
        buf.writeBoolean(m.enArena);
        buf.writeInt(m.ticksRestantes);
        buf.writeInt(m.nivelRuido);
        buf.writeFloat(m.distanciaVerdugo);
        buf.writeFloat(m.riesgoIA);
        buf.writeVarInt(m.ticksTestigo);
    }

    public static PaqueteSincronizarHud decodificar(PacketBuffer buf) {
        return new PaqueteSincronizarHud(
                buf.readInt(), buf.readInt(), buf.readInt(), buf.readInt(),
                buf.readBoolean(), buf.readInt(), buf.readInt(), buf.readFloat(), buf.readFloat(), buf.readVarInt());
    }

    public static void manejar(PaqueteSincronizarHud m, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DatosHudCliente.actualizar(
                m.sangre, m.codicia, m.cobardia, m.reincidencias,
                m.enArena, m.ticksRestantes, m.nivelRuido, m.distanciaVerdugo, m.riesgoIA, m.ticksTestigo));
        ctx.get().setPacketHandled(true);
    }
}