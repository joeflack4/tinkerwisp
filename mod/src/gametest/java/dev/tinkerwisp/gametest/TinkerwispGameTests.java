package dev.tinkerwisp.gametest;

import dev.tinkerwisp.common.catalogue.Call;
import dev.tinkerwisp.common.catalogue.CallValidator;
import dev.tinkerwisp.common.catalogue.Catalogue;
import dev.tinkerwisp.common.entity.ModEntities;
import dev.tinkerwisp.common.entity.WispEntity;
import dev.tinkerwisp.common.net.ActPayload;
import dev.tinkerwisp.common.net.HelloPayload;
import dev.tinkerwisp.server.ActionExecutor;
import dev.tinkerwisp.server.Result;
import dev.tinkerwisp.server.ServerConfig;
import dev.tinkerwisp.server.ServerHooks;
import dev.tinkerwisp.server.UndoData;
import net.fabricmc.api.EnvType;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.minecraft.world.phys.AABB;

import java.io.File;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Run headless with "gradlew runGametest". Each test makes its own flat area far from the others,
 * with a mock player standing in the middle looking south.
 */
public final class TinkerwispGameTests implements FabricGameTest {
    private static final int RADIUS = 30;
    private static final int GROUND = 100;

    /** A flat grass field with a player on it. */
    private static final class Field {
        final GameTestHelper helper;
        final ServerLevel level;
        final BlockPos centre;
        final ServerPlayer player;
        ActionExecutor executor;

        @SuppressWarnings("removal")
        Field(GameTestHelper helper, int number) {
            this.helper = helper;
            this.level = helper.getLevel();
            this.centre = new BlockPos(1000 + number * 256, GROUND, 1000);
            for (int x = (centre.getX() - RADIUS) >> 4; x <= (centre.getX() + RADIUS) >> 4; x++) {
                for (int z = (centre.getZ() - RADIUS) >> 4; z <= (centre.getZ() + RADIUS) >> 4; z++) {
                    level.setChunkForced(x, z, true);
                    level.getChunk(x, z);
                }
            }
            for (BlockPos pos : box(-8, 35)) {
                int v = pos.getY() - GROUND;
                BlockState state = v > 0 ? Blocks.AIR.defaultBlockState()
                        : v == 0 ? Blocks.GRASS_BLOCK.defaultBlockState()
                        : v > -5 ? Blocks.DIRT.defaultBlockState() : Blocks.STONE.defaultBlockState();
                set(pos, state);
            }
            this.player = helper.makeMockServerPlayerInLevel();
            player.teleportTo(level, centre.getX() + 0.5, GROUND + 1, centre.getZ() + 0.5, 0, 0);
            fresh();
        }

        /** A new executor, which also means no cooldown. */
        void fresh() {
            ServerConfig config = new ServerConfig();
            config.allowEveryone = true;
            executor = new ActionExecutor(level.getServer(), config);
        }

        Iterable<BlockPos> box(int low, int high) {
            return BlockPos.betweenClosed(centre.offset(-RADIUS, low, -RADIUS), centre.offset(RADIUS, high, RADIUS));
        }

        /** u = the player's right, v = height above the grass, w = ahead. The player looks south. */
        BlockPos at(int u, int v, int w) {
            return centre.offset(-u, v, w);
        }

        void set(BlockPos pos, BlockState state) {
            level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
        }

        Map<BlockPos, BlockState> snapshot() {
            Map<BlockPos, BlockState> out = new HashMap<>();
            for (BlockPos pos : box(-8, 35)) out.put(pos.immutable(), level.getBlockState(pos));
            return out;
        }

        void assertSame(Map<BlockPos, BlockState> before, Set<BlockPos> except, String when) {
            before.forEach((pos, state) -> {
                if (except.contains(pos)) return;
                BlockState now = level.getBlockState(pos);
                // Grass dies under a block; that much may differ.
                boolean soil = (state.is(Blocks.GRASS_BLOCK) && now.is(Blocks.DIRT));
                helper.assertTrue(soil || now.getBlock() == state.getBlock(),
                        when + ": " + pos.subtract(centre) + " was " + state + ", is " + now);
            });
        }

        int count(Block block) {
            int n = 0;
            for (BlockPos pos : box(-8, 35)) if (level.getBlockState(pos).is(block)) n++;
            return n;
        }

        /** Runs one call and places everything at once. */
        Result run(String line) {
            Result result = ask(line);
            executor.finishAll();
            return result;
        }

        Result ask(String line) {
            Call call = CallValidator.parse(line).orElseThrow();
            return executor.execute(player, List.of(call)).getFirst();
        }

        void expect(Result result, String code) {
            helper.assertTrue(result.code().equals(code), "expected " + code + ", got " + result.code());
        }

        void done() {
            level.getServer().getPlayerList().remove(player);
            helper.succeed();
        }
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void houseIsBuiltAndUndone(GameTestHelper helper) {
        Field f = new Field(helper, 0);
        Map<BlockPos, BlockState> before = f.snapshot();
        // The server's own executor, so the blocks go in over real ticks.
        ActionExecutor server = ServerHooks.executor(helper.getLevel().getServer());
        server.config().allowEveryone = true;
        f.executor = server;
        f.expect(f.ask("build structure=house size=small"), "done");
        helper.assertTrue(server.busy(f.player.getUUID()), "placed over several ticks");
        helper.assertTrue(f.count(Blocks.OAK_DOOR) == 0, "nothing placed before the first tick");
        helper.runAfterDelay(10, () -> {
            helper.assertFalse(server.busy(f.player.getUUID()), "finished");
            // A small house: 7 wide, 5 deep, its nearest row (the flowers) 2 ahead.
            BlockState door = helper.getLevel().getBlockState(f.at(0, 1, 3));
            helper.assertTrue(door.is(Blocks.OAK_DOOR) && door.getValue(DoorBlock.FACING) == Direction.SOUTH
                    && door.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER, "door: " + door);
            helper.assertTrue(helper.getLevel().getBlockState(f.at(0, 2, 3)).is(Blocks.OAK_DOOR), "upper door");
            helper.assertTrue(helper.getLevel().getBlockState(f.at(3, 1, 3)).is(Blocks.OAK_LOG), "corner");
            helper.assertTrue(helper.getLevel().getBlockState(f.at(1, 1, 7)).is(Blocks.OAK_PLANKS), "back wall");
            helper.assertTrue(f.count(Blocks.BRICKS) > 20, "roof");
            helper.assertTrue(f.count(Blocks.GLASS) > 0 && f.count(Blocks.LANTERN) == 2, "windows and light");
            f.expect(f.run("undo"), "done");
            f.assertSame(before, Set.of(), "after undo");
            f.expect(f.run("undo"), "nothing_to_undo");
            f.done();
        });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void refusesWhatThePlayerBuilt(GameTestHelper helper) {
        Field f = new Field(helper, 1);
        for (Block block : new Block[] {Blocks.CHEST, Blocks.CRAFTING_TABLE, Blocks.OAK_PLANKS, Blocks.COBBLESTONE,
                Blocks.OAK_LOG, Blocks.OAK_LEAVES, Blocks.FARMLAND, Blocks.TORCH, Blocks.WATER, Blocks.LAVA}) {
            f.set(f.at(1, 1, 5), block.defaultBlockState());
            Map<BlockPos, BlockState> before = f.snapshot();
            f.fresh();
            f.expect(f.run("build structure=house size=small"), "in_the_way");
            f.assertSame(before, Set.of(), "refused for " + block);
        }
        // A torch beside ground that would be dug out, outside the build itself.
        f.set(f.at(1, 1, 5), Blocks.AIR.defaultBlockState());
        f.set(f.at(4, 1, 4), Blocks.WALL_TORCH.defaultBlockState());
        f.set(f.at(3, 1, 4), Blocks.DIRT.defaultBlockState());
        f.fresh();
        f.expect(f.run("build structure=house size=small"), "in_the_way");
        // A dirt hut: its roof gives it away.
        f.set(f.at(4, 1, 4), Blocks.AIR.defaultBlockState());
        f.set(f.at(3, 1, 4), Blocks.AIR.defaultBlockState());
        f.set(f.at(0, 3, 5), Blocks.DIRT.defaultBlockState());
        f.fresh();
        f.expect(f.run("build structure=house size=small"), "in_the_way");
        helper.assertTrue(UndoData.of(helper.getLevel().getServer()).depth(f.player.getUUID()) == 0, "nothing to undo");
        f.done();
    }

    private static List<? extends WispEntity> wisps(Field f) {
        return f.level.getEntities(ModEntities.WISP, new AABB(f.centre).inflate(RADIUS + 10), Entity::isAlive);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300)
    public void wispComesHelpsAndGoes(GameTestHelper helper) {
        Field f = new Field(helper, 12);
        var server = f.level.getServer();
        ServerHooks.executor(server).config().allowEveryone = true;
        helper.assertTrue(wisps(f).isEmpty(), "no Wisp before anyone talks to it");
        var answer = ServerHooks.onAct(f.player, new ActPayload("turn-1",
                List.of(new Call("build", Map.of("structure", "tower", "size", "huge")))));
        helper.assertTrue(answer.turnId().equals("turn-1") && answer.results().getFirst().ok(), "built");
        ServerHooks.onHello(f.player, new HelloPayload(HelloPayload.HELLO));
        ServerHooks.onHello(f.player, new HelloPayload(HelloPayload.HELLO));
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(wisps(f).size() == 1, "one Wisp: " + wisps(f).size());
            WispEntity wisp = wisps(f).getFirst();
            helper.assertTrue(wisp.getName().getString().equals("Wisp") && wisp.isCustomNameVisible(), "name");
            helper.assertFalse(wisp.hurt(f.level.damageSources().genericKill(), 100), "cannot be hurt");
            helper.assertTrue(wisp.getType().canSerialize() == false, "never saved");
        });
        double[] highest = {0};
        for (int tick = 3; tick < 25; tick++) {
            helper.runAfterDelay(tick, () -> wisps(f).forEach(w -> highest[0] = Math.max(highest[0], w.getY())));
        }
        helper.runAfterDelay(100, () -> {
            helper.assertTrue(highest[0] > GROUND + 4, "flew up to the build: " + highest[0]);
            WispEntity wisp = wisps(f).getFirst();
            helper.assertTrue(wisp.distanceTo(f.player) < 4, "back beside its player: " + wisp.distanceTo(f.player));
            f.player.teleportTo(f.level, f.centre.getX() - 20.5, GROUND + 1, f.centre.getZ() - 20.5, 0, 0);
            ServerHooks.onHello(f.player, new HelloPayload(HelloPayload.COME));
            helper.assertTrue(wisp.distanceTo(f.player) < 3, "came at once");
            ServerHooks.onHello(f.player, new HelloPayload(HelloPayload.DISMISS));
        });
        helper.runAfterDelay(102, () -> {
            helper.assertTrue(wisps(f).isEmpty(), "dismissed");
            ServerHooks.onHello(f.player, new HelloPayload(HelloPayload.HELLO));
        });
        helper.runAfterDelay(104, () -> {
            helper.assertTrue(wisps(f).size() == 1, "called back");
            // Leaving the world takes Wisp along.
            server.getPlayerList().remove(f.player);
        });
        helper.runAfterDelay(107, () -> {
            helper.assertTrue(wisps(f).isEmpty(), "gone with its player");
            helper.succeed();
        });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theServerLoadsNoClientClass(GameTestHelper helper) {
        helper.assertTrue(FabricLoader.getInstance().getEnvironmentType() == EnvType.SERVER, "a server");
        String loaded;
        try {
            loaded = java.nio.file.Files.readString(java.nio.file.Path.of("classload.log"));
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        helper.assertTrue(loaded.contains("dev.tinkerwisp.common.entity.WispEntity"), "the log is being read");
        helper.assertFalse(loaded.contains("dev.tinkerwisp.client."), "no class of the mod's client side");
        helper.assertFalse(loaded.contains("net.minecraft.client."), "no class of the game's client side");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void doesNotBuryAnArmourStand(GameTestHelper helper) {
        Field f = new Field(helper, 10);
        var stand = new net.minecraft.world.entity.decoration.ArmorStand(helper.getLevel(),
                f.at(1, 1, 5).getX() + 0.5, f.at(1, 1, 5).getY(), f.at(1, 1, 5).getZ() + 0.5);
        helper.getLevel().addFreshEntity(stand);
        Map<BlockPos, BlockState> before = f.snapshot();
        // Over the back wall of a small house.
        stand.setPos(f.at(1, 1, 7).getX() + 0.5, f.at(1, 1, 7).getY(), f.at(1, 1, 7).getZ() + 0.5);
        helper.runAfterDelay(2, () -> {
            f.expect(f.run("build structure=house size=small"), "in_the_way");
            f.assertSame(before, Set.of(), "nothing changed");
            stand.discard();
            f.done();
        });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void bridgesWaterAndPutsItBack(GameTestHelper helper) {
        Field f = new Field(helper, 11);
        // A river across the way, inside banks.
        for (int u = -20; u <= 20; u++) {
            for (int w = 4; w <= 8; w++) {
                f.set(f.at(u, 0, w), Blocks.WATER.defaultBlockState());
                f.set(f.at(u, -1, w), Blocks.WATER.defaultBlockState());
            }
        }
        Map<BlockPos, BlockState> before = f.snapshot();
        f.expect(f.run("build structure=path size=medium"), "in_the_way");
        f.fresh();
        f.expect(f.run("build structure=bridge size=small"), "done");
        helper.assertTrue(f.count(Blocks.OAK_PLANKS) > 20, "a deck");
        helper.runAfterDelay(10, () -> {
            f.expect(f.run("undo"), "done");
            helper.runAfterDelay(40, () -> {
                f.assertSame(before, Set.of(), "after undo");
                f.done();
            });
        });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void undoKeepsWhatThePlayerChanged(GameTestHelper helper) {
        Field f = new Field(helper, 2);
        Map<BlockPos, BlockState> before = f.snapshot();
        f.expect(f.run("build structure=house size=small"), "done");
        BlockPos changed = f.at(1, 1, 7);
        f.set(changed, Blocks.GOLD_BLOCK.defaultBlockState());
        // Their own torch on the helper's wall: the block holding it stays too.
        BlockPos torch = f.at(0, 2, 8);
        f.set(torch, Blocks.WALL_TORCH.defaultBlockState().setValue(net.minecraft.world.level.block.WallTorchBlock.FACING,
                Direction.SOUTH));
        BlockPos holding = f.at(0, 2, 7);
        Result result = f.run("undo");
        f.expect(result, "done");
        helper.assertTrue(result.key().endsWith("undo_some") && result.args().equals(List.of("2")),
                "left two: " + result);
        helper.assertTrue(helper.getLevel().getBlockState(changed).is(Blocks.GOLD_BLOCK), "gold kept");
        helper.assertTrue(helper.getLevel().getBlockState(torch).is(Blocks.WALL_TORCH), "torch kept");
        helper.assertTrue(helper.getLevel().getBlockState(holding).is(Blocks.OAK_PLANKS), "its wall kept");
        f.assertSame(before, Set.of(changed, torch, holding), "the rest");
        f.done();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void undoStopsABuildHalfway(GameTestHelper helper) {
        Field f = new Field(helper, 3);
        Map<BlockPos, BlockState> before = f.snapshot();
        f.expect(f.ask("build structure=house size=huge"), "done");
        f.executor.tick();
        helper.assertTrue(f.executor.busy(f.player.getUUID()), "more than one tick of work");
        f.expect(f.ask("undo"), "done");
        helper.assertFalse(f.executor.busy(f.player.getUUID()), "cancelled");
        f.executor.tick();
        f.assertSame(before, Set.of(), "after cancel");
        f.done();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void flattenAndUndo(GameTestHelper helper) {
        Field f = new Field(helper, 4);
        for (int u = 2; u <= 4; u++) {
            for (int v = 1; v <= 3; v++) f.set(f.at(u, v, 2), Blocks.DIRT.defaultBlockState());
        }
        f.set(f.at(-3, 0, 0), Blocks.AIR.defaultBlockState());
        f.set(f.at(-3, -1, 0), Blocks.AIR.defaultBlockState());
        // A column with something made in it stays whole, ground and all.
        f.set(f.at(0, 1, 4), Blocks.DIRT.defaultBlockState());
        f.set(f.at(0, 2, 4), Blocks.OAK_PLANKS.defaultBlockState());
        // A hole over a made floor is somebody's cellar.
        f.set(f.at(0, 0, -3), Blocks.AIR.defaultBlockState());
        f.set(f.at(0, -1, -3), Blocks.OAK_PLANKS.defaultBlockState());
        Map<BlockPos, BlockState> before = f.snapshot();
        f.expect(f.run("flatten size=small"), "done");
        ServerLevel level = helper.getLevel();
        helper.assertTrue(level.getBlockState(f.at(3, 1, 2)).isAir() && level.getBlockState(f.at(3, 3, 2)).isAir(),
                "hill gone");
        helper.assertTrue(level.getBlockState(f.at(-3, 0, 0)).is(Blocks.GRASS_BLOCK)
                && level.getBlockState(f.at(-3, -1, 0)).is(Blocks.DIRT), "hole filled");
        helper.assertTrue(level.getBlockState(f.at(0, 1, 4)).is(Blocks.DIRT)
                && level.getBlockState(f.at(0, 2, 4)).is(Blocks.OAK_PLANKS), "made column kept");
        helper.assertTrue(level.getBlockState(f.at(0, 0, -3)).isAir(), "cellar kept");
        f.expect(f.run("undo"), "done");
        f.assertSame(before, Set.of(), "after undo");
        // Standing where a hill comes back: the player is moved up, not buried.
        f.fresh();
        f.expect(f.run("flatten size=small"), "done");
        f.player.teleportTo(helper.getLevel(), f.at(3, 1, 2).getX() + 0.5, GROUND + 1, f.at(3, 1, 2).getZ() + 0.5, 0, 0);
        f.expect(f.run("undo"), "done");
        helper.assertTrue(f.player.getY() >= GROUND + 4, "lifted to " + f.player.getY());
        f.done();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void lightUpPlacesTorches(GameTestHelper helper) {
        Field f = new Field(helper, 5);
        Map<BlockPos, BlockState> before = f.snapshot();
        f.expect(f.run("light_up size=medium"), "done");
        int torches = f.count(Blocks.TORCH);
        helper.assertTrue(torches > 4 && torches <= 16, "torches: " + torches);
        f.expect(f.run("undo"), "done");
        f.assertSame(before, Set.of(), "after undo");
        f.done();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "sky")
    public void timeWeatherAndBlocks(GameTestHelper helper) {
        Field f = new Field(helper, 6);
        ServerLevel level = helper.getLevel();
        f.expect(f.run("set_time time=night"), "done");
        helper.assertTrue(level.getDayTime() % 24000 == 13000, "night: " + level.getDayTime());
        f.fresh();
        f.expect(f.run("set_weather weather=thunder"), "done");
        helper.assertTrue(level.getLevelData().isRaining(), "rain");
        f.fresh();
        f.expect(f.run("set_weather weather=clear"), "done");
        helper.assertFalse(level.getLevelData().isRaining(), "clear");
        f.fresh();
        f.expect(f.run("set_time time=day"), "done");
        f.fresh();
        f.expect(f.run("give_block block=glass amount=64"), "done");
        helper.assertTrue(f.player.getInventory().countItem(Items.GLASS) == 64, "glass");
        f.fresh();
        f.executor.config().enableGive = false;
        f.executor.config().enableTimeWeather = false;
        f.expect(f.run("give_block block=glass"), "turned_off");
        f.fresh();
        f.executor.config().enableTimeWeather = false;
        f.expect(f.run("set_time time=noon"), "turned_off");
        f.done();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void badRequestsCooldownAndPermission(GameTestHelper helper) {
        Field f = new Field(helper, 7);
        Map<BlockPos, BlockState> before = f.snapshot();
        f.expect(f.executor.execute(f.player, List.of(new Call("explode", Map.of()))).getFirst(), "bad_call");
        f.expect(f.run("build structure=castle"), "bad_call");
        f.expect(f.run("build structure=house size=enormous"), "bad_call");
        f.expect(f.executor.execute(f.player, List.of()).getFirst(), "bad_call");
        Call undo = new Call("undo", Map.of());
        f.expect(f.executor.execute(f.player, List.of(undo, undo, undo)).getFirst(), "bad_call");
        f.assertSame(before, Set.of(), "bad calls change nothing");

        // Two calls in one request both run; the next request has to wait; undo never does.
        List<Result> two = f.executor.execute(f.player, List.of(
                new Call("flatten", Map.of()), new Call("build", Map.of("structure", "campfire"))));
        f.expect(two.get(0), "nothing_to_do");
        f.expect(two.get(1), "done");
        f.expect(f.ask("build structure=well"), "too_fast");
        f.expect(f.run("undo"), "done");

        ActionExecutor strict = new ActionExecutor(helper.getLevel().getServer(), new ServerConfig());
        f.expect(strict.execute(f.player, List.of(new Call("build", Map.of("structure", "well")))).getFirst(),
                "not_allowed");
        ServerConfig tiny = new ServerConfig();
        tiny.allowEveryone = true;
        tiny.maxBlocks = 5;
        f.executor = new ActionExecutor(helper.getLevel().getServer(), tiny);
        f.expect(f.run("build structure=house"), "too_big");
        f.assertSame(before, Set.of(), "nothing left behind");
        f.done();
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void theCommandUsesTheSameRules(GameTestHelper helper) {
        Field f = new Field(helper, 8);
        var server = helper.getLevel().getServer();
        ServerHooks.executor(server).config().allowEveryone = true;
        var source = f.player.createCommandSourceStack().withPermission(2).withSuppressedOutput();
        server.getCommands().performPrefixedCommand(source, "wispdo build structure=campfire");
        server.getCommands().performPrefixedCommand(source, "wispdo build structure=house");
        helper.runAfterDelay(10, () -> {
            helper.assertTrue(f.count(Blocks.CAMPFIRE) == 1, "campfire");
            helper.assertTrue(f.count(Blocks.OAK_DOOR) == 0, "the second waited its turn");
            server.getCommands().performPrefixedCommand(source, "wispdo undo");
            helper.assertTrue(f.count(Blocks.CAMPFIRE) == 0, "undone");
            f.done();
        });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void undoSurvivesSaving(GameTestHelper helper) {
        Field f = new Field(helper, 9);
        var server = helper.getLevel().getServer();
        f.expect(f.run("build structure=cabin"), "done");
        UndoData data = UndoData.of(server);
        File folder = server.getFile("tinkerwisp-savetest").toFile();
        folder.mkdirs();
        DimensionDataStorage out = new DimensionDataStorage(folder, server.getFixerUpper(), server.registryAccess());
        out.set("tinkerwisp_undo", data);
        data.setDirty();
        CompoundTag saved = entryFor(data, f.player);
        out.save();
        // saveData is written on a background thread.
        helper.runAfterDelay(20, () -> {
            var reread = new DimensionDataStorage(folder, server.getFixerUpper(), server.registryAccess());
            UndoData loaded = reread.get(UndoData.FACTORY, "tinkerwisp_undo");
            helper.assertTrue(loaded != null && loaded.depth(f.player.getUUID()) == 1, "read back");
            helper.assertTrue(saved.equals(entryFor(loaded, f.player)), "the same content");
            f.expect(f.run("undo"), "done");
            f.done();
        });
    }

    /** One player's part of the saved data; other tests add theirs at the same time. */
    private static CompoundTag entryFor(UndoData data, ServerPlayer player) {
        for (var tag : data.save(new CompoundTag(), player.server.registryAccess()).getList("players", 10)) {
            if (((CompoundTag) tag).getUUID("player").equals(player.getUUID())) return (CompoundTag) tag;
        }
        return new CompoundTag();
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 3000, batch = "all_builds")
    public void everyStructureStandsAndComesDownCleanly(GameTestHelper helper) {
        List<String> structures = List.copyOf(Catalogue.get().options("build", "structure"));
        buildNext(helper, structures, 0);
    }

    private static void buildNext(GameTestHelper helper, List<String> structures, int index) {
        if (index == structures.size() * 2) {
            helper.succeed();
            return;
        }
        String structure = structures.get(index / 2);
        String size = index % 2 == 0 ? "medium" : "huge";
        Field f = new Field(helper, 20 + index);
        Map<BlockPos, BlockState> before = f.snapshot();
        f.expect(f.run("build structure=" + structure + " size=" + size), "done");
        Map<BlockPos, BlockState> built = f.snapshot();
        helper.runAfterDelay(8, () -> {
            // Nothing popped off or washed away.
            built.forEach((pos, state) -> {
                if (state.isAir() || !state.getFluidState().isEmpty()) return;
                BlockState now = helper.getLevel().getBlockState(pos);
                helper.assertTrue(now.getBlock() == state.getBlock() || state.is(Blocks.GRASS_BLOCK),
                        size + " " + structure + " lost " + state + " at " + pos.subtract(f.centre) + ": " + now);
            });
            f.expect(f.run("undo"), "done");
            // Flowing water needs a moment to drain.
            helper.runAfterDelay(40, () -> {
                f.assertSame(before, Set.of(), "after undoing the " + size + " " + structure);
                helper.getLevel().getServer().getPlayerList().remove(f.player);
                buildNext(helper, structures, index + 1);
            });
        });
    }
}
