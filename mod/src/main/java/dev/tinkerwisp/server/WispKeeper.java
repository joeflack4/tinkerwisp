package dev.tinkerwisp.server;

import dev.tinkerwisp.common.entity.ModEntities;
import dev.tinkerwisp.common.entity.WispEntity;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/** One Wisp for each player who has talked to it: summons, moves and removes them. */
public final class WispKeeper {
    private static final double TOO_FAR = 32;
    private static final int LINGER_TICKS = 40;

    private static final class Companion {
        WispEntity entity;
        Vec3 site;
        int linger;
    }

    private final MinecraftServer server;
    private final Map<UUID, Companion> companions = new HashMap<>();

    WispKeeper(MinecraftServer server) {
        this.server = server;
    }

    public WispEntity of(UUID owner) {
        Companion companion = companions.get(owner);
        return companion == null ? null : companion.entity;
    }

    /** Makes sure the player has their Wisp. */
    public void summon(ServerPlayer player) {
        Companion companion = companions.computeIfAbsent(player.getUUID(), id -> new Companion());
        if (companion.entity == null || companion.entity.isRemoved()
                || companion.entity.level() != player.level()) {
            if (companion.entity != null) companion.entity.discard();
            WispEntity wisp = new WispEntity(ModEntities.WISP, player.serverLevel());
            Vec3 spot = beside(player);
            wisp.moveTo(spot.x, spot.y, spot.z, player.getYRot() + 180, 0);
            wisp.setCustomName(Component.literal("Wisp"));
            wisp.setCustomNameVisible(true);
            player.serverLevel().addFreshEntity(wisp);
            companion.entity = wisp;
        }
    }

    public void come(ServerPlayer player) {
        summon(player);
        Companion companion = companions.get(player.getUUID());
        companion.site = null;
        companion.linger = 0;
        Vec3 spot = beside(player);
        companion.entity.teleportTo(spot.x, spot.y, spot.z);
    }

    public void dismiss(UUID owner) {
        Companion companion = companions.remove(owner);
        if (companion != null && companion.entity != null) companion.entity.discard();
    }

    /** At the player's side and a little ahead, where it can be seen. */
    private static Vec3 beside(ServerPlayer player) {
        double yaw = Math.toRadians(player.getYRot());
        Vec3 forward = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
        Vec3 right = new Vec3(-forward.z, 0, forward.x);
        return player.position().add(forward.scale(1.4)).add(right.scale(1.1)).add(0, 1.2, 0);
    }

    void tick(ActionExecutor executor) {
        for (Iterator<Map.Entry<UUID, Companion>> it = companions.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Companion> entry = it.next();
            Companion companion = entry.getValue();
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player == null || companion.entity == null
                    || companion.entity.getRemovalReason() == Entity.RemovalReason.KILLED) {
                if (companion.entity != null) companion.entity.discard();
                it.remove();
                continue;
            }
            // Unloaded, or left behind in another dimension: a new one appears.
            if (companion.entity.isRemoved() || companion.entity.level() != player.level()) {
                if (!player.isRemoved()) summon(player);
                companion.site = null;
                companion.linger = 0;
                continue;
            }
            fly(companion, player, executor);
        }
    }

    private void fly(Companion companion, ServerPlayer player, ActionExecutor executor) {
        var site = executor.site(player.getUUID(), player.serverLevel());
        if (site.isPresent()) {
            companion.site = site.get();
            companion.linger = LINGER_TICKS;
        }
        Vec3 target = companion.linger > 0 ? companion.site : beside(player);
        if (site.isEmpty() && companion.linger > 0) companion.linger--;

        WispEntity wisp = companion.entity;
        Vec3 from = wisp.position();
        double distance = from.distanceTo(target);
        float yaw = (float) Math.toDegrees(Math.atan2(-(player.getX() - from.x), player.getZ() - from.z));
        if (distance > TOO_FAR) {
            wisp.teleportTo(target.x, target.y, target.z);
        } else if (distance > 0.25) {
            // Fast when far, gentle when near.
            Vec3 step = target.subtract(from).scale(Math.min(0.15, 0.8 / distance));
            wisp.setPos(from.add(step));
        }
        wisp.setYRot(yaw);
    }

    void removeAll() {
        companions.values().forEach(c -> {
            if (c.entity != null) c.entity.discard();
        });
        companions.clear();
    }
}
