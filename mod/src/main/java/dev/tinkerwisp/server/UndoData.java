package dev.tinkerwisp.server;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Each player's last builds, saved with the world. */
public final class UndoData extends SavedData {
    static final int DEPTH = 10;
    private static final String NAME = "tinkerwisp_undo";

    record Entry(ResourceKey<Level> dimension, List<Change> changes) {
    }

    private final Map<UUID, Deque<Entry>> stacks = new HashMap<>();

    // No data fixer: the block states are read by name. Fabric API allows the null.
    public static final SavedData.Factory<UndoData> FACTORY = new SavedData.Factory<>(UndoData::new, UndoData::load, null);

    public static UndoData of(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    void push(UUID player, Entry entry) {
        Deque<Entry> stack = stacks.computeIfAbsent(player, id -> new ArrayDeque<>());
        stack.addLast(entry);
        while (stack.size() > DEPTH) stack.removeFirst();
        setDirty();
    }

    Entry peek(UUID player) {
        Deque<Entry> stack = stacks.get(player);
        return stack == null ? null : stack.peekLast();
    }

    void remove(UUID player, List<Change> changes) {
        Deque<Entry> stack = stacks.get(player);
        if (stack != null) stack.removeIf(entry -> entry.changes() == changes);
        setDirty();
    }

    public int depth(UUID player) {
        Deque<Entry> stack = stacks.get(player);
        return stack == null ? 0 : stack.size();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag players = new ListTag();
        stacks.forEach((id, stack) -> {
            CompoundTag player = new CompoundTag();
            player.putUUID("player", id);
            ListTag entries = new ListTag();
            for (Entry entry : stack) entries.add(write(entry));
            player.put("entries", entries);
            players.add(player);
        });
        tag.put("players", players);
        return tag;
    }

    private static CompoundTag write(Entry entry) {
        // Few different states, many positions: store each state once.
        Map<BlockState, Integer> palette = new LinkedHashMap<>();
        List<Change> changes = entry.changes().stream().filter(c -> !c.skipped).toList();
        long[] positions = new long[changes.size()];
        int[] old = new int[changes.size()];
        int[] placed = new int[changes.size()];
        for (int i = 0; i < changes.size(); i++) {
            Change change = changes.get(i);
            positions[i] = change.pos.asLong();
            old[i] = palette.computeIfAbsent(change.old, s -> palette.size());
            placed[i] = palette.computeIfAbsent(change.placed, s -> palette.size());
        }
        ListTag states = new ListTag();
        palette.keySet().forEach(state -> states.add(NbtUtils.writeBlockState(state)));
        CompoundTag tag = new CompoundTag();
        tag.putString("dimension", entry.dimension().location().toString());
        tag.put("palette", states);
        tag.putLongArray("positions", positions);
        tag.putIntArray("old", old);
        tag.putIntArray("placed", placed);
        return tag;
    }

    static UndoData load(CompoundTag tag, HolderLookup.Provider registries) {
        UndoData data = new UndoData();
        HolderGetter<Block> blocks = registries.lookupOrThrow(Registries.BLOCK);
        for (Tag p : tag.getList("players", Tag.TAG_COMPOUND)) {
            CompoundTag player = (CompoundTag) p;
            Deque<Entry> stack = new ArrayDeque<>();
            for (Tag e : player.getList("entries", Tag.TAG_COMPOUND)) {
                CompoundTag entry = (CompoundTag) e;
                List<BlockState> palette = new ArrayList<>();
                for (Tag s : entry.getList("palette", Tag.TAG_COMPOUND)) {
                    palette.add(NbtUtils.readBlockState(blocks, (CompoundTag) s));
                }
                long[] positions = entry.getLongArray("positions");
                int[] old = entry.getIntArray("old");
                int[] placed = entry.getIntArray("placed");
                List<Change> changes = new ArrayList<>(positions.length);
                for (int i = 0; i < positions.length; i++) {
                    changes.add(new Change(BlockPos.of(positions[i]), palette.get(old[i]), palette.get(placed[i]), false));
                }
                ResourceKey<Level> dimension = ResourceKey.create(Registries.DIMENSION,
                        ResourceLocation.parse(entry.getString("dimension")));
                stack.addLast(new Entry(dimension, changes));
            }
            data.stacks.put(player.getUUID("player"), stack);
        }
        return data;
    }
}
