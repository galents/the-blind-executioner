package com.example.examplemod;

import com.example.examplemod.entity.BuhoEntity;

import net.minecraft.command.Commands;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.util.text.StringTextComponent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = "blindexecutioner")
public class ComandoBuho {
    @SubscribeEvent
    public static void registrar(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("owl")
                .requires(source -> source.hasPermission(2))
                .executes(context -> {
                    ServerPlayerEntity jugador = context.getSource().getPlayerOrException();
                    if (!BuhoEntity.invocarPresagio(jugador)) {
                        context.getSource().sendFailure(new StringTextComponent(
                                "No se pudo invocar. Sal de la arena, busca un lugar despejado "
                                        + "y espera a que se retire tu presagio anterior."));
                        return 0;
                    }
                    return 1;
                }));
    }
}
