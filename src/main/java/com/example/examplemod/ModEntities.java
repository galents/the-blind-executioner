package com.example.examplemod;

import com.example.examplemod.entity.BuhoEntity;
import com.example.examplemod.entity.CuervoEntity;
import com.example.examplemod.entity.VerdugoEntity;

import net.minecraft.entity.EntityClassification;
import net.minecraft.entity.EntityType;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.RegistryObject;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

@Mod.EventBusSubscriber(modid = "blindexecutioner", bus = Mod.EventBusSubscriber.Bus.MOD)
public class ModEntities {

    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITIES, "blindexecutioner");

    public static final RegistryObject<EntityType<VerdugoEntity>> VERDUGO = ENTITIES.register("verdugo",
            () -> EntityType.Builder.of(VerdugoEntity::new, EntityClassification.MONSTER)
                    .sized(0.9F, 2.5F)
                    .build("verdugo"));

    public static final RegistryObject<EntityType<CuervoEntity>> CUERVO = ENTITIES.register("cuervo",
            () -> EntityType.Builder.of(CuervoEntity::new, EntityClassification.CREATURE)
                    .sized(0.5F, 0.6F)
                    .build("cuervo"));

    public static final RegistryObject<EntityType<BuhoEntity>> BUHO = ENTITIES.register("buho",
            () -> EntityType.Builder.of(BuhoEntity::new, EntityClassification.CREATURE)
                    .sized(0.6F, 0.8F)
                    .build("buho"));

    @SubscribeEvent
    public static void registrarAtributos(EntityAttributeCreationEvent event) {
        event.put(VERDUGO.get(), VerdugoEntity.crearAtributos().build());
        event.put(CUERVO.get(), CuervoEntity.crearAtributos().build());
        event.put(BUHO.get(), BuhoEntity.crearAtributos().build());
    }
}