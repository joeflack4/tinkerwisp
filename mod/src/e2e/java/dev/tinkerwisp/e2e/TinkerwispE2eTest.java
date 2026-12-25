package dev.tinkerwisp.e2e;

import dev.tinkerwisp.Tinkerwisp;
import dev.tinkerwisp.client.relay.RelayClient;
import dev.tinkerwisp.client.relay.TurnOutcome;
import dev.tinkerwisp.common.catalogue.Call;
import dev.tinkerwisp.common.net.ActPayload;
import dev.tinkerwisp.common.net.ResultPayload;
import dev.tinkerwisp.server.ServerHooks;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/**
 * The whole slice once: relay, model, validator, executor and undo. Run with "gradlew runE2e" while a
 * relay with RELAY_DEV_ACCOUNTS=1 is up. Its own source set, so that runGametest never sees it.
 */
public final class TinkerwispE2eTest implements FabricGameTest {
    private static final String PROPERTY = "tinkerwisp.e2eRelay";
    private static final int RADIUS = 20;
    private static final BlockPos CENTRE = new BlockPos(1000, 100, 1000);

    /** The test server ticks as fast as it can, so the real limit on waiting is in seconds. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 10_000_000)
    public void askBuildAndUndo(GameTestHelper helper) {
        String address = System.getProperty(PROPERTY);
        if (address == null || address.isBlank()) {
            Tinkerwisp.LOG.info("e2e skipped: {} is not set", PROPERTY);
            helper.succeed();
            return;
        }
        ServerLevel level = helper.getLevel();
        ServerPlayer player = flatGround(helper, level);
        Map<BlockPos, BlockState> before = snapshot(level);
        ServerHooks.executor(level.getServer()).config().allowEveryone = true;
        RelayClient relay = new RelayClient(RelayClient.allowed(address).orElseThrow(), id -> { },
                () -> "WispTester");
        long deadline = System.nanoTime() + 90_000_000_000L;

        String first = "build me a small house here";
        when(helper, deadline, relay.turn(first, "Daytime. Clear weather. Last build: none.", false), build -> {
            act(player, first, build);
            Call call = build.calls().getFirst();
            helper.assertTrue(call.action().equals("build") && call.param("structure").equals("house")
                    && call.param("size").equals("small"), "asked for a small house: " + build.calls());
            whenPlaced(helper, deadline, player, () -> {
                houseIsThere(helper, level);
                when(helper, deadline, relay.result(build.turnId(), 1, 0), left -> {
                    reported(helper, left);
                    undo(helper, deadline, level, player, relay, before);
                });
            });
        });
    }

    private static void undo(GameTestHelper helper, long deadline, ServerLevel level, ServerPlayer player,
                             RelayClient relay, Map<BlockPos, BlockState> before) {
        when(helper, deadline, relay.turn("undo", "Daytime. Clear weather. Last build: small house.", true), undo -> {
            act(player, "undo", undo);
            helper.assertTrue(undo.calls().getFirst().action().equals("undo"), "undo: " + undo.calls());
            whenPlaced(helper, deadline, player, () -> {
                before.forEach((pos, state) -> {
                    BlockState now = level.getBlockState(pos);
                    // Grass dies under a block; that much may differ.
                    boolean soil = state.is(Blocks.GRASS_BLOCK) && now.is(Blocks.DIRT);
                    helper.assertTrue(soil || now == state, "after undo " + pos + " was " + state + ", is " + now);
                });
                when(helper, deadline, relay.result(undo.turnId(), 1, 0), left -> {
                    reported(helper, left);
                    level.getServer().getPlayerList().remove(player);
                    helper.succeed();
                });
            });
        });
    }

    /** Hands the calls to the server exactly as a tinkerwisp:act packet would. */
    private static void act(ServerPlayer player, String said, TurnOutcome outcome) {
        Tinkerwisp.LOG.info("e2e \"{}\" -> error={} kind={} calls={} remaining={}",
                said, outcome.error(), outcome.kind(), outcome.calls(), outcome.remaining());
        if (outcome.error() != null || outcome.calls().size() != 1) {
            throw new IllegalStateException("No single call from the relay: " + outcome);
        }
        ResultPayload answer = ServerHooks.onAct(player, new ActPayload("e2e", outcome.calls()));
        Tinkerwisp.LOG.info("e2e server: {}", answer.results());
        if (!answer.results().getFirst().ok()) throw new IllegalStateException("The server refused: " + answer);
    }

    private static void reported(GameTestHelper helper, Integer left) {
        Tinkerwisp.LOG.info("e2e result reported, remaining={}", left);
        helper.assertTrue(left != null, "the relay took the result");
    }

    private static void houseIsThere(GameTestHelper helper, ServerLevel level) {
        // The player looks south; a small house starts two blocks ahead, its front wall three.
        helper.assertTrue(level.getBlockState(CENTRE.offset(0, 1, 3)).is(Blocks.OAK_DOOR)
                && level.getBlockState(CENTRE.offset(0, 2, 3)).is(Blocks.OAK_DOOR), "door");
        helper.assertTrue(level.getBlockState(CENTRE.offset(3, 1, 3)).is(Blocks.OAK_LOG), "corner");
        helper.assertTrue(level.getBlockState(CENTRE.offset(1, 1, 7)).is(Blocks.OAK_PLANKS), "back wall");
        long roof = BlockPos.betweenClosedStream(CENTRE.offset(-6, 4, 0), CENTRE.offset(6, 10, 10))
                .filter(pos -> level.getBlockState(pos).is(Blocks.BRICKS)).count();
        helper.assertTrue(roof > 20, "roof: " + roof);
    }

    private static ServerPlayer flatGround(GameTestHelper helper, ServerLevel level) {
        for (int x = (CENTRE.getX() - RADIUS) >> 4; x <= (CENTRE.getX() + RADIUS) >> 4; x++) {
            for (int z = (CENTRE.getZ() - RADIUS) >> 4; z <= (CENTRE.getZ() + RADIUS) >> 4; z++) {
                level.setChunkForced(x, z, true);
                level.getChunk(x, z);
            }
        }
        snapshot(level).keySet().forEach(pos -> {
            int v = pos.getY() - CENTRE.getY();
            Block block = v > 0 ? Blocks.AIR : v == 0 ? Blocks.GRASS_BLOCK : Blocks.DIRT;
            level.setBlock(pos, block.defaultBlockState(),
                    Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
        });
        @SuppressWarnings("removal")
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.teleportTo(level, CENTRE.getX() + 0.5, CENTRE.getY() + 1, CENTRE.getZ() + 0.5, 0, 0);
        return player;
    }

    private static Map<BlockPos, BlockState> snapshot(ServerLevel level) {
        Map<BlockPos, BlockState> out = new HashMap<>();
        for (BlockPos pos : BlockPos.betweenClosed(CENTRE.offset(-RADIUS, -5, -RADIUS),
                CENTRE.offset(RADIUS, 20, RADIUS))) {
            out.put(pos.immutable(), level.getBlockState(pos));
        }
        return out;
    }

    /** Looks once a tick, so the server thread never waits for the network. */
    private static <T> void when(GameTestHelper helper, long deadline, CompletableFuture<T> future,
                                 Consumer<T> then) {
        poll(helper, deadline, future::isDone, () -> then.accept(future.join()));
    }

    private static void whenPlaced(GameTestHelper helper, long deadline, ServerPlayer player, Runnable then) {
        // A few ticks more, for the world to settle.
        poll(helper, deadline, () -> !ServerHooks.executor(player.server).busy(player.getUUID()),
                () -> helper.runAfterDelay(5, then));
    }

    private static void poll(GameTestHelper helper, long deadline, java.util.function.BooleanSupplier ready,
                             Runnable then) {
        // A new lambda each time: the test's schedule is keyed by the object.
        helper.runAfterDelay(1, () -> {
            if (ready.getAsBoolean()) then.run();
            else if (System.nanoTime() > deadline) helper.fail("Took too long");
            else poll(helper, deadline, ready, then);
        });
    }
}
