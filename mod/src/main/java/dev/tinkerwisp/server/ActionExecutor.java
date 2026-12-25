package dev.tinkerwisp.server;

import dev.tinkerwisp.Tinkerwisp;
import dev.tinkerwisp.common.builder.BuildPlan;
import dev.tinkerwisp.common.builder.Env;
import dev.tinkerwisp.common.builder.Pos;
import dev.tinkerwisp.common.builder.Structures;
import dev.tinkerwisp.common.catalogue.Call;
import dev.tinkerwisp.common.catalogue.CallValidator;
import dev.tinkerwisp.common.catalogue.Catalogue;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * The only way anything gets done, whether asked for by packet or by command. One per running server;
 * call it on the server thread.
 */
public final class ActionExecutor {
    public static final int MAX_CALLS = 2;
    /** Two seconds for each action. */
    public static final int COOLDOWN_TICKS = 40;

    private final MinecraftServer server;
    private final CallValidator validator = new CallValidator(Catalogue.get());
    private final List<Placement> placements = new ArrayList<>();
    private final Map<UUID, Integer> readyAt = new HashMap<>();
    private ServerConfig config;

    public ActionExecutor(MinecraftServer server, ServerConfig config) {
        this.server = server;
        this.config = config;
    }

    public ServerConfig config() {
        return config;
    }

    public void config(ServerConfig value) {
        config = value;
    }

    /** Just above what is being placed for this player, for Wisp to hover at. */
    public Optional<Vec3> site(UUID player, ServerLevel level) {
        return placements.stream().filter(p -> p.owner.equals(player) && p.level == level).findFirst().map(p -> {
            BoundingBox box = BoundingBox.encapsulatingPositions(p.positions).orElseThrow();
            BlockPos centre = box.getCenter();
            return new Vec3(centre.getX() + 0.5, box.maxY() + 1.5, centre.getZ() + 0.5);
        });
    }

    public boolean busy(UUID player) {
        return placements.stream().anyMatch(p -> p.owner.equals(player));
    }

    public List<Result> execute(ServerPlayer player, List<Call> calls) {
        if (calls.isEmpty() || calls.size() > MAX_CALLS) return List.of(Result.fail("bad_call"));
        boolean allowed = Permissions.mayUse(player, config);
        int now = server.getTickCount();
        boolean waiting = readyAt.getOrDefault(player.getUUID(), 0) > now;
        int used = 0;
        List<Result> results = new ArrayList<>();
        for (Call asked : calls) {
            Optional<Call> call = validator.validate(asked);
            if (call.isEmpty()) {
                results.add(Result.fail("bad_call"));
            } else if (!allowed) {
                results.add(Result.fail("not_allowed"));
            } else if (call.get().action().equals("undo")) {
                // Taking something back is never made to wait.
                results.add(attempt(player, call.get()));
            } else if (waiting) {
                results.add(Result.fail("too_fast"));
            } else {
                used++;
                results.add(attempt(player, call.get()));
            }
        }
        if (used > 0) readyAt.put(player.getUUID(), now + used * COOLDOWN_TICKS);
        return results;
    }

    private Result attempt(ServerPlayer player, Call call) {
        try {
            return run(player, call);
        } catch (RuntimeException e) {
            Tinkerwisp.LOG.error("Action {} failed", call.action(), e);
            return Result.fail("error");
        }
    }

    private Result run(ServerPlayer player, Call call) {
        return switch (call.action()) {
            case "build" -> build(player, call);
            case "undo" -> undo(player);
            case "set_time" -> setTime(player, call.param("time"));
            case "set_weather" -> setWeather(player, call.param("weather"));
            case "give_block" -> giveBlock(player, call.param("block"), Integer.parseInt(call.param("amount")));
            case "flatten" -> flatten(player, call.param("size"));
            case "light_up" -> lightUp(player, call.param("size"));
            default -> Result.fail("bad_call");
        };
    }

    private Result build(ServerPlayer player, Call call) {
        String structure = call.param("structure");
        String size = call.param("size");
        if (!Structures.has(structure)) return Result.fail("bad_call");
        if (player.gameMode.getGameModeForPlayer() == net.minecraft.world.level.GameType.ADVENTURE
                && !player.hasPermissions(2)) return Result.fail("not_allowed");
        finishOwn(player);

        ServerLevel level = player.serverLevel();
        Direction forward = player.getDirection();
        long seed = level.random.nextLong();
        String material = call.param("material");
        // A first drawing on flat ground tells how far ahead the build's centre has to be.
        int ahead = 2 - Structures.build(structure, size, material, seed, Env.FLAT).minW();
        BlockPos origin = player.blockPosition().below().relative(forward, ahead);
        WorldEnv env = new WorldEnv(level, origin, forward);
        BuildPlan plan = Structures.build(structure, size, material, seed, env);
        if (env.unloaded) return Result.fail("too_far");

        List<Change> wanted = new ArrayList<>(plan.cells().size());
        for (var entry : plan.ordered()) {
            Pos p = entry.getKey();
            wanted.add(new Change(env.world(p.u(), p.v(), p.w()), BlockStates.of(entry.getValue(), forward),
                    entry.getValue().fluidOk()));
        }
        Result refusal = start(player, wanted, origin.getY() + plan.floor(), false);
        return refusal != null ? refusal : Result.done("build", size, structure);
    }

    private Result flatten(ServerPlayer player, String size) {
        if (player.gameMode.getGameModeForPlayer() == net.minecraft.world.level.GameType.ADVENTURE
                && !player.hasPermissions(2)) return Result.fail("not_allowed");
        finishOwn(player);
        BlockPos feet = player.blockPosition();
        List<Change> wanted = AreaTools.flatten(player.serverLevel(), feet, size);
        // Columns were already vetted, so the roof rule does not apply.
        Result refusal = start(player, wanted, Integer.MAX_VALUE, true);
        return refusal != null ? refusal : Result.done("flatten", size);
    }

    private Result lightUp(ServerPlayer player, String size) {
        if (player.gameMode.getGameModeForPlayer() == net.minecraft.world.level.GameType.ADVENTURE
                && !player.hasPermissions(2)) return Result.fail("not_allowed");
        finishOwn(player);
        List<Change> wanted = AreaTools.lightUp(player.serverLevel(), player.blockPosition(), size);
        Result refusal = start(player, wanted, Integer.MAX_VALUE, true);
        return refusal != null ? refusal : Result.done("light_up", size);
    }

    /** Checks the changes and starts placing them. @return null if it started */
    private Result start(ServerPlayer player, List<Change> wanted, int floorY, boolean skipBadSpots) {
        ServerLevel level = player.serverLevel();
        SafetyCheck check = new SafetyCheck(level, player, pos -> placements.stream()
                .anyMatch(p -> p.level == level && p.positions.contains(pos)));
        SafetyCheck.Outcome outcome = check.check(wanted, floorY, skipBadSpots);
        if (outcome.code() != null) return Result.fail(outcome.code());
        if (outcome.changes().isEmpty()) return Result.fail("nothing_to_do");
        if (outcome.changes().size() > config.maxBlocks) return Result.fail("too_big");
        UndoData.of(server).push(player.getUUID(), new UndoData.Entry(level.dimension(), outcome.changes()));
        placements.add(new Placement(player.getUUID(), level, outcome.changes()));
        return null;
    }

    private Result undo(ServerPlayer player) {
        UndoData data = UndoData.of(server);
        UndoData.Entry entry = data.peek(player.getUUID());
        if (entry == null) return Result.fail("nothing_to_undo");

        // Still being built: stop, and take back what is there so far.
        for (Iterator<Placement> it = placements.iterator(); it.hasNext(); ) {
            Placement placement = it.next();
            if (placement.changes == entry.changes()) {
                it.remove();
                int skipped = Restore.restore(placement.level, placement.placed());
                data.remove(player.getUUID(), entry.changes());
                return undone(skipped);
            }
        }

        ServerLevel level = server.getLevel(entry.dimension());
        if (level == null || entry.changes().stream()
                .anyMatch(c -> !level.hasChunk(c.pos.getX() >> 4, c.pos.getZ() >> 4))) {
            return Result.fail("too_far");
        }
        int skipped = Restore.restore(level, entry.changes());
        data.remove(player.getUUID(), entry.changes());
        return undone(skipped);
    }

    private static Result undone(int skipped) {
        return skipped == 0 ? Result.done("undo") : Result.done("undo_some", skipped);
    }

    private Result setTime(ServerPlayer player, String time) {
        if (!config.enableTimeWeather) return Result.fail("turned_off");
        if (!Permissions.mayCheat(player)) return Result.fail("not_allowed");
        long ticks = switch (time) {
            case "noon" -> 6000;
            case "sunset" -> 12000;
            case "night" -> 13000;
            default -> 1000;
        };
        for (ServerLevel level : server.getAllLevels()) {
            // Keep the day count.
            level.setDayTime(level.getDayTime() / 24000 * 24000 + ticks);
        }
        server.forceTimeSynchronization();
        return Result.done("set_time", time);
    }

    private Result setWeather(ServerPlayer player, String weather) {
        if (!config.enableTimeWeather) return Result.fail("turned_off");
        if (!Permissions.mayCheat(player)) return Result.fail("not_allowed");
        ServerLevel level = server.overworld();
        switch (weather) {
            case "rain" -> level.setWeatherParameters(0, 12000, true, false);
            case "thunder" -> level.setWeatherParameters(0, 12000, true, true);
            default -> level.setWeatherParameters(12000, 0, false, false);
        }
        return Result.done("set_weather", weather);
    }

    private Result giveBlock(ServerPlayer player, String block, int amount) {
        if (!config.enableGive) return Result.fail("turned_off");
        if (!Permissions.mayCheat(player)) return Result.fail("not_allowed");
        Item item = BuiltInRegistries.ITEM.get(ResourceLocation.withDefaultNamespace(block));
        if (item == net.minecraft.world.item.Items.AIR) return Result.fail("bad_call");
        int left = amount;
        while (left > 0) {
            ItemStack stack = new ItemStack(item, Math.min(left, item.getDefaultMaxStackSize()));
            left -= stack.getCount();
            player.getInventory().add(stack);
            // What does not fit is dropped at the player's feet.
            if (!stack.isEmpty()) player.drop(stack, false);
        }
        return Result.done("give_block", amount, block.replace('_', ' '));
    }

    /** A new job starts from a finished world. */
    private void finishOwn(ServerPlayer player) {
        for (Iterator<Placement> it = placements.iterator(); it.hasNext(); ) {
            Placement placement = it.next();
            if (placement.owner.equals(player.getUUID())) {
                placement.step(Integer.MAX_VALUE);
                UndoData.of(server).setDirty();
                it.remove();
            }
        }
    }

    public void tick() {
        for (Iterator<Placement> it = placements.iterator(); it.hasNext(); ) {
            boolean done = it.next().step(Placement.PER_TICK);
            UndoData.of(server).setDirty();
            if (done) it.remove();
        }
    }

    /** Places everything still waiting, so a saved world never holds half a build. */
    public void finishAll() {
        if (placements.isEmpty()) return;
        placements.forEach(p -> p.step(Integer.MAX_VALUE));
        placements.clear();
        UndoData.of(server).setDirty();
    }
}
