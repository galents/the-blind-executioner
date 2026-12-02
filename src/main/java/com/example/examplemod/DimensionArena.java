package com.example.examplemod;

import java.util.List;
import java.util.Random;
import java.util.function.Function;

import com.example.examplemod.entity.VerdugoEntity;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.LanternBlock;
import net.minecraft.block.RedstoneWallTorchBlock;
import net.minecraft.block.StairsBlock;
import net.minecraft.block.VineBlock;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.potion.Effects;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Direction;
import net.minecraft.util.RegistryKey;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.registry.Registry;
import net.minecraft.world.IWorld;
import net.minecraft.world.World;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.common.util.ITeleporter;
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

    public static final int PISO_Y = 64;
    public static final int RADIO = 22;  // Arena de 45x45 bloques
    public static final int ALTURA = 20; // Techo alto para cadenas y puente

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
        // Te coloca en el extremo sur mirando hacia el centro y el puente
        player.changeDimension(arena, new TeletransporteSinPortal(0.5, PISO_Y + 1.0, 13.5, 180.0F));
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

        List<VerdugoEntity> verdugos = sp.level.getEntitiesOfClass(
                VerdugoEntity.class, sp.getBoundingBox().inflate(128));
        boolean hayVerdugo = false;
        for (VerdugoEntity v : verdugos) {
            if (v.getPersistentData().getBoolean(Verdugo.TAG)) {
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

    private static void construirArena(ServerWorld arena) {
        Random rand = new Random(666165L); // Semilla fija para desgaste consistente

        BlockState bedrock = Blocks.BEDROCK.defaultBlockState();
        BlockState aire = Blocks.AIR.defaultBlockState();
        BlockState barrotes = Blocks.IRON_BARS.defaultBlockState();
        BlockState cadena = Blocks.CHAIN.defaultBlockState();
        BlockState linternaColgante = Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
        BlockState linternaSuelo = Blocks.SOUL_LANTERN.defaultBlockState();
        BlockState magma = Blocks.MAGMA_BLOCK.defaultBlockState();
        BlockState telarana = Blocks.COBWEB.defaultBlockState();
        BlockState cincelada = Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState();

        // 1. CAJA BASE: Piso, muros exteriores y techo sellado
        for (int x = -RADIO - 1; x <= RADIO + 1; x++) {
            for (int z = -RADIO - 1; z <= RADIO + 1; z++) {
                boolean esExterior = Math.abs(x) == RADIO + 1 || Math.abs(z) == RADIO + 1;
                boolean esMuro = Math.abs(x) == RADIO || Math.abs(z) == RADIO;

                // Capa indestructibe bajo el piso y sobre el techo
                arena.setBlockAndUpdate(new BlockPos(x, PISO_Y - 1, z), bedrock);
                arena.setBlockAndUpdate(new BlockPos(x, PISO_Y + ALTURA + 1, z), bedrock);

                // Piso principal desgastado
                arena.setBlockAndUpdate(new BlockPos(x, PISO_Y, z), bloquePiso(x, z, rand));

                // Techo oscuro
                arena.setBlockAndUpdate(new BlockPos(x, PISO_Y + ALTURA, z), bloqueMuro(rand));

                // Interior y paredes
                for (int dy = 1; dy < ALTURA; dy++) {
                    BlockPos pos = new BlockPos(x, PISO_Y + dy, z);
                    if (esExterior) {
                        arena.setBlockAndUpdate(pos, bedrock);
                    } else if (esMuro) {
                        arena.setBlockAndUpdate(pos, bloqueMuro(rand));
                    } else {
                        arena.setBlockAndUpdate(pos, aire);
                    }
                }
            }
        }

        // 2. FOSAS DE MAGMA EN EL SUELO (como en las esquinas de la imagen)
        int[][] fosas = {{-14, 11}, {13, 11}, {-14, -15}, {13, -15}};
        for (int[] f : fosas) {
            for (int dx = 0; dx < 2; dx++) {
                for (int dz = 0; dz < 2; dz++) {
                    arena.setBlockAndUpdate(new BlockPos(f[0] + dx, PISO_Y, f[1] + dz), magma);
                }
            }
        }

        // 3. CELDAS EMPOTRADAS EN LOS MUROS INFERIORES (y = 65..69)
        for (int offset : new int[]{-12, -4, 4, 12}) {
            // Muros Oeste y Este
            crearCelda(arena, -RADIO, offset, true, barrotes, aire, rand);
            crearCelda(arena, RADIO, offset, true, barrotes, aire, rand);
            // Muros Norte y Sur
            crearCelda(arena, offset, -RADIO, false, barrotes, aire, rand);
            crearCelda(arena, offset, RADIO, false, barrotes, aire, rand);
        }

        // 4. PASARELA PERIMETRAL DEL SEGUNDO PISO (y = 72) + BARANDALES
        int yPasarela = PISO_Y + 8;
        for (int x = -RADIO + 1; x <= RADIO - 1; x++) {
            for (int z = -RADIO + 1; z <= RADIO - 1; z++) {
                int distBorde = Math.min(RADIO - Math.abs(x), RADIO - Math.abs(z));
                if (distBorde <= 2) {
                    arena.setBlockAndUpdate(new BlockPos(x, yPasarela, z), bloqueMuro(rand));
                    if (distBorde == 2) {
                        arena.setBlockAndUpdate(new BlockPos(x, yPasarela + 1, z), barrotes);
                    }
                }
            }
        }

        // 5. PUENTE ELEVADO CRUZANDO EL FONDO (z = -11..-9, y = 72)
        for (int x = -RADIO + 3; x <= RADIO - 3; x++) {
            for (int z = -11; z <= -9; z++) {
                arena.setBlockAndUpdate(new BlockPos(x, yPasarela, z), bloqueMuro(rand));
            }
            arena.setBlockAndUpdate(new BlockPos(x, yPasarela + 1, -11), barrotes);
            arena.setBlockAndUpdate(new BlockPos(x, yPasarela + 1, -9), barrotes);
        }

        // 6. ESCALERAS LATERALES HACIA LA PASARELA (Oeste y Este)
        BlockState escaleraNorte = Blocks.STONE_BRICK_STAIRS.defaultBlockState().setValue(StairsBlock.FACING, Direction.NORTH);
        for (int paso = 0; paso < 8; paso++) {
            int yEsc = PISO_Y + 1 + paso;
            int zEsc = 6 - paso;
            for (int x : new int[]{-RADIO + 2, RADIO - 2}) {
                arena.setBlockAndUpdate(new BlockPos(x, yEsc, zEsc), escaleraNorte);
                // Relleno debajo del escalón
                for (int yRelleno = PISO_Y + 1; yRelleno < yEsc; yRelleno++) {
                    arena.setBlockAndUpdate(new BlockPos(x, yRelleno, zEsc), bloqueMuro(rand));
                }
            }
        }

        // 7. PILARES DE COBERTURA Y LINTERNAS DE ALMAS
        // Pilares delanteros (bajos con linterna de almas encima)
        for (int xPilar : new int[]{-8, 8}) {
            for (int dy = 1; dy <= 3; dy++) {
                arena.setBlockAndUpdate(new BlockPos(xPilar, PISO_Y + dy, 7), bloqueMuro(rand));
            }
            arena.setBlockAndUpdate(new BlockPos(xPilar, PISO_Y + 4, 7), linternaSuelo);

            // Barandal bajo de cobertura junto al pilar izquierdo
            if (xPilar == -8) {
                for (int dz = 1; dz <= 3; dz++) {
                    arena.setBlockAndUpdate(new BlockPos(xPilar, PISO_Y + 1, 7 + dz), barrotes);
                }
            }
        }

        // Pilares traseros altos que sostienen el puente (y = 65..71)
        for (int xPilar : new int[]{-8, 8}) {
            for (int dy = 1; dy < 8; dy++) {
                arena.setBlockAndUpdate(new BlockPos(xPilar, PISO_Y + dy, -10), bloqueMuro(rand));
            }
            // Linterna colgando del pilar hacia el centro
            int dirCentro = xPilar < 0 ? 1 : -1;
            arena.setBlockAndUpdate(new BlockPos(xPilar + dirCentro, PISO_Y + 6, -10), bloqueMuro(rand));
            arena.setBlockAndUpdate(new BlockPos(xPilar + dirCentro, PISO_Y + 5, -10), linternaColgante);
        }

        // 8. CADENAS, LINTERNAS Y JAULAS COLGANTES DESDE EL TECHO
        int[][] linternasTecho = {{-11, 8}, {11, 8}, {-5, 2}, {5, 2}, {-12, -5}, {12, -5}, {0, -15}};
        for (int[] l : linternasTecho) {
            int largoCadena = 3 + rand.nextInt(5);
            for (int i = 1; i <= largoCadena; i++) {
                arena.setBlockAndUpdate(new BlockPos(l[0], PISO_Y + ALTURA - i, l[1]), cadena);
            }
            arena.setBlockAndUpdate(new BlockPos(l[0], PISO_Y + ALTURA - largoCadena - 1, l[1]), linternaColgante);
        }

        // Jaulas suspendidas (tapa cincelada + barrotes + base cincelada)
        int[][] jaulas = {{-6, 6}, {6, -3}, {-3, -7}};
        for (int[] j : jaulas) {
            int yTop = PISO_Y + ALTURA - 4;
            for (int i = 1; i <= 3; i++) {
                arena.setBlockAndUpdate(new BlockPos(j[0], PISO_Y + ALTURA - i, j[1]), cadena);
            }
            arena.setBlockAndUpdate(new BlockPos(j[0], yTop, j[1]), cincelada);
            arena.setBlockAndUpdate(new BlockPos(j[0], yTop - 1, j[1]), barrotes);
            arena.setBlockAndUpdate(new BlockPos(j[0], yTop - 2, j[1]), cincelada);
        }

        // Estalactita / masa de piedra colgante en el techo
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                int profundidad = (dx == 0 && dz == 0) ? 5 : ((dx == 0 || dz == 0) ? 3 : 1);
                for (int dy = 1; dy <= profundidad; dy++) {
                    arena.setBlockAndUpdate(new BlockPos(5 + dx, PISO_Y + ALTURA - dy, -6 + dz), bloqueMuro(rand));
                }
            }
        }

        // 9. ANTORCHAS DE REDSTONE EN LOS MUROS ALTOS, TELARAÑAS Y ENREDADERAS
        BlockState antorchaOeste = Blocks.REDSTONE_WALL_TORCH.defaultBlockState().setValue(RedstoneWallTorchBlock.FACING, Direction.EAST);
        BlockState antorchaEste = Blocks.REDSTONE_WALL_TORCH.defaultBlockState().setValue(RedstoneWallTorchBlock.FACING, Direction.WEST);
        for (int zTorch : new int[]{-14, -4, 6, 14}) {
            arena.setBlockAndUpdate(new BlockPos(-RADIO + 1, yPasarela + 4, zTorch), antorchaOeste);
            arena.setBlockAndUpdate(new BlockPos(RADIO - 1, yPasarela + 4, zTorch), antorchaEste);
        }

        // Telarañas en esquinas
        arena.setBlockAndUpdate(new BlockPos(-8, PISO_Y + 3, 6), telarana);
        arena.setBlockAndUpdate(new BlockPos(8, PISO_Y + 6, -9), telarana);
        arena.setBlockAndUpdate(new BlockPos(-RADIO + 3, yPasarela + 3, -RADIO + 3), telarana);
        arena.setBlockAndUpdate(new BlockPos(RADIO - 3, yPasarela + 3, -RADIO + 3), telarana);

        // Enredaderas colgando del puente y pasarelas
        BlockState enredaderaNorte = Blocks.VINE.defaultBlockState().setValue(VineBlock.NORTH, true);
        for (int xVine : new int[]{-6, -2, 3, 7}) {
            for (int dy = 0; dy < 3; dy++) {
                arena.setBlockAndUpdate(new BlockPos(xVine, yPasarela - dy, -8), enredaderaNorte);
            }
        }
    }

    private static void crearCelda(ServerWorld arena, int muroX, int muroZ, boolean ejeX,
                                   BlockState barrotes, BlockState aire, Random rand) {
        for (int ancho = -1; ancho <= 1; ancho++) {
            for (int dy = 1; dy <= 4; dy++) {
                int x = ejeX ? muroX : muroX + ancho;
                int z = ejeX ? muroZ + ancho : muroZ;
                arena.setBlockAndUpdate(new BlockPos(x, PISO_Y + dy, z), barrotes);

                // Hueco interior de la celda 1 bloque atrás del barrote
                int backX = ejeX ? (muroX > 0 ? muroX + 1 : muroX - 1) : x;
                int backZ = ejeX ? z : (muroZ > 0 ? muroZ + 1 : muroZ - 1);
                arena.setBlockAndUpdate(new BlockPos(backX, PISO_Y + dy, backZ), aire);
            }
        }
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