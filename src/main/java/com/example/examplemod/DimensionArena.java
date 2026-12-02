package com.example.examplemod;

import java.util.List;
import java.util.Random;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.example.examplemod.entity.VerdugoEntity;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.LanternBlock;
import net.minecraft.entity.Entity;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.projectile.FireballEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.potion.Effects;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.RegistryKey;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.registry.Registry;
import net.minecraft.world.IWorld;
import net.minecraft.world.World;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.common.util.ITeleporter;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = "blindexecutioner")
public class DimensionArena {

    public static final RegistryKey<World> ARENA_KEY = RegistryKey.create(
            Registry.DIMENSION_REGISTRY,
            new ResourceLocation("blindexecutioner", "arena")
    );

    // Construye la sala por encima de los recintos de versiones anteriores (Y=64..85).
    public static final int PISO_Y = 128;
    private static final int MURO_X = 9;
    private static final int MURO_Z = 11;
    private static final int TECHO_Y = PISO_Y + 8; // Siete bloques libres

    static boolean dentroDeLaSala(Entity entidad) {
        return Math.abs(entidad.getX() - 0.5D) < MURO_X - 0.5D
                && Math.abs(entidad.getZ() - 0.5D) < MURO_Z - 0.5D
                && entidad.getY() >= PISO_Y + 1 && entidad.getY() < TECHO_Y;
    }

    public static void enviarAArena(ServerPlayerEntity player) {
        MinecraftServer server = player.getServer();
        if (server == null) return;

        ServerWorld arena = server.getLevel(ARENA_KEY);
        if (arena == null) return;

        if (!player.level.dimension().equals(ARENA_KEY)) {
            CompoundNBT data = player.getPersistentData();
            data.putString("be_orig_dim", player.level.dimension().location().toString());
            data.putDouble("be_orig_x", player.getX());
            data.putDouble("be_orig_y", player.getY());
            data.putDouble("be_orig_z", player.getZ());
        }

        player.removeEffect(Effects.NIGHT_VISION);
        player.removeEffect(Effects.INVISIBILITY);

        construirArena(arena);
        if (player.level == arena) {
            colocarEnEntradaSiEstaFuera(player);
        } else {
            player.changeDimension(arena, new TeletransporteSinPortal(0.5, PISO_Y + 1.0, 8.5, 180.0F));
        }
    }

    public static void regresarDeArena(ServerPlayerEntity player) {
        MinecraftServer server = player.getServer();
        if (server == null) return;

        CompoundNBT data = player.getPersistentData();
        String dimStr = data.getString("be_orig_dim");

        RegistryKey<World> destinoKey = dimStr.isEmpty()
                ? World.OVERWORLD
                : RegistryKey.create(Registry.DIMENSION_REGISTRY, new ResourceLocation(dimStr));

        ServerWorld destino = server.getLevel(destinoKey);
        if (destino == null) destino = server.getLevel(World.OVERWORLD);

        double x = data.contains("be_orig_x") ? data.getDouble("be_orig_x") : destino.getSharedSpawnPos().getX() + 0.5;
        double y = data.contains("be_orig_y") ? data.getDouble("be_orig_y") : destino.getSharedSpawnPos().getY() + 1.0;
        double z = data.contains("be_orig_z") ? data.getDouble("be_orig_z") : destino.getSharedSpawnPos().getZ() + 0.5;

        limpiarDatosOrigen(player);

        player.changeDimension(destino, new TeletransporteSinPortal(x, y, z, player.yRot));
    }

    public static void limpiarDatosOrigen(PlayerEntity player) {
        CompoundNBT data = player.getPersistentData();
        data.remove("be_orig_dim");
        data.remove("be_orig_x");
        data.remove("be_orig_y");
        data.remove("be_orig_z");
    }

    @SubscribeEvent
    public static void alEntrarJugador(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayerEntity)) return;
        ServerPlayerEntity sp = (ServerPlayerEntity) event.getPlayer();
        if (!sp.level.dimension().equals(ARENA_KEY)) return;

        construirArena(sp.getLevel());
        colocarEnEntradaSiEstaFuera(sp);

        List<VerdugoEntity> verdugos = sp.level.getEntitiesOfClass(
                VerdugoEntity.class, sp.getBoundingBox().inflate(128));
        boolean hayVerdugo = false;
        for (VerdugoEntity v : verdugos) {
            if (Verdugo.esDe(v, sp)) {
                hayVerdugo = true;
                break;
            }
        }

        if (!hayVerdugo) {
            Verdugo.invocar(sp);
        }
    }

    @SubscribeEvent
    public static void alRomperBloque(BlockEvent.BreakEvent event) {
        IWorld world = event.getWorld();
        if (world instanceof World && ((World) world).dimension().equals(ARENA_KEY)) {
            if (!event.getPlayer().isCreative()) {
                event.setCanceled(true);
            }
        }
    }

    @SubscribeEvent
    public static void alColocarBloque(BlockEvent.EntityPlaceEvent event) {
        IWorld world = event.getWorld();
        if (world instanceof World && ((World) world).dimension().equals(ARENA_KEY)) {
            Entity entidad = event.getEntity();
            if (!(entidad instanceof PlayerEntity && ((PlayerEntity) entidad).isCreative())) {
                event.setCanceled(true);
            }
        }
    }

    @SubscribeEvent
    public static void alUsarPerla(PlayerInteractEvent.RightClickItem event) {
        if (event.getPlayer().level.dimension().equals(ARENA_KEY)
                && event.getItemStack().getItem() == Items.ENDER_PEARL) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void bloquearHostilesAjenos(EntityJoinWorldEvent event) {
        if (event.getWorld() instanceof ServerWorld && event.getWorld().dimension().equals(ARENA_KEY)
                && esHostilAjeno(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    private static boolean esHostilAjeno(Entity entidad) {
        return (entidad instanceof IMob && !(entidad instanceof VerdugoEntity))
                || entidad instanceof FireballEntity;
    }

    private static void colocarEnEntradaSiEstaFuera(ServerPlayerEntity jugador) {
        if (!dentroDeLaSala(jugador)) {
            jugador.connection.teleport(0.5D, PISO_Y + 1.0D, 8.5D, 180.0F, 0.0F);
        }
    }

    private static void construirArena(ServerWorld arena) {
        Random rand = new Random(666165L);
        BlockState bedrock = Blocks.BEDROCK.defaultBlockState();
        BlockState aire = Blocks.AIR.defaultBlockState();
        BlockState barrotes = Blocks.IRON_BARS.defaultBlockState();
        BlockState cadena = Blocks.CHAIN.defaultBlockState();
        BlockState linterna = Blocks.SOUL_LANTERN.defaultBlockState();
        BlockState colgante = linterna.setValue(LanternBlock.HANGING, true);

        for (int x = -MURO_X - 1; x <= MURO_X + 1; x++) {
            for (int z = -MURO_Z - 1; z <= MURO_Z + 1; z++) {
                boolean exterior = Math.abs(x) > MURO_X || Math.abs(z) > MURO_Z;
                boolean muro = Math.abs(x) == MURO_X || Math.abs(z) == MURO_Z;

                arena.setBlockAndUpdate(new BlockPos(x, PISO_Y - 1, z), bedrock);
                arena.setBlockAndUpdate(new BlockPos(x, PISO_Y, z), bloquePiso(x, z, rand));
                arena.setBlockAndUpdate(new BlockPos(x, TECHO_Y, z), bloqueMuro(rand));
                arena.setBlockAndUpdate(new BlockPos(x, TECHO_Y + 1, z), bedrock);

                for (int y = PISO_Y + 1; y < TECHO_Y; y++) {
                    arena.setBlockAndUpdate(new BlockPos(x, y, z),
                            exterior ? bedrock : muro ? bloqueMuro(rand) : aire);
                }
            }
        }

        // Celdas laterales decorativas y cuatro pilares bajos de cobertura.
        for (int lado : new int[]{-1, 1}) {
            for (int z : new int[]{-6, 5}) {
                for (int dz = -1; dz <= 1; dz++) {
                    for (int dy = 1; dy <= 3; dy++) {
                        arena.setBlockAndUpdate(new BlockPos(lado * MURO_X, PISO_Y + dy, z + dz), barrotes);
                    }
                }
                int xPilar = lado * 5;
                for (int dy = 1; dy <= 3; dy++) {
                    arena.setBlockAndUpdate(new BlockPos(xPilar, PISO_Y + dy, z), bloqueMuro(rand));
                }
                arena.setBlockAndUpdate(new BlockPos(xPilar, PISO_Y + 4, z), linterna);
            }

            arena.setBlockAndUpdate(new BlockPos(lado * 4, TECHO_Y - 1, 0), cadena);
            arena.setBlockAndUpdate(new BlockPos(lado * 4, TECHO_Y - 2, 0), colgante);
        }

        // Retira de esta dimension los hostiles y proyectiles que ya estaban cargados.
        arena.getEntities().filter(DimensionArena::esHostilAjeno)
                .collect(Collectors.toList()).forEach(Entity::remove);
    }

    private static BlockState bloquePiso(int x, int z, Random rand) {
        int r = rand.nextInt(10);
        if ((Math.abs(x) + Math.abs(z)) % 4 == 0) {
            return r < 3 ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS.defaultBlockState()
                         : Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
        }
        if (r < 2) return Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
        if (r < 4) return Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
        return Blocks.STONE_BRICKS.defaultBlockState();
    }

    private static BlockState bloqueMuro(Random rand) {
        int r = rand.nextInt(10);
        if (r < 4) return Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
        if (r < 6) return Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
        if (r < 8) return Blocks.STONE_BRICKS.defaultBlockState();
        if (r == 8) return Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
        return Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
    }

    private static class TeletransporteSinPortal implements ITeleporter {
        private final double x, y, z;
        private final float yaw;

        public TeletransporteSinPortal(double x, double y, double z, float yaw) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.yaw = yaw;
        }

        @Override
        public Entity placeEntity(Entity entity, ServerWorld currentWorld, ServerWorld destWorld, float yawOriginal, Function<Boolean, Entity> repositionEntity) {
            Entity repositioned = repositionEntity.apply(false);
            repositioned.yRot = this.yaw;
            repositioned.teleportTo(x, y, z);
            return repositioned;
        }

        @Override
        public boolean playTeleportSound(ServerPlayerEntity player, ServerWorld sourceWorld, ServerWorld destWorld) {
            return false;
        }
    }
}