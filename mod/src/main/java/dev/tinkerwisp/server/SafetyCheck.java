package dev.tinkerwisp.server;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Decides, before anything is placed, whether every change is harmless. The aim is never to destroy what
 * a player built, at the price of sometimes refusing.
 */
final class SafetyCheck {
    /** @param code null if the changes may go ahead */
    record Outcome(String code, List<Change> changes) {
        static Outcome refuse(String code) {
            return new Outcome(code, List.of());
        }
    }

    private final ServerLevel level;
    private final ServerPlayer player;
    private final Predicate<BlockPos> reserved;

    SafetyCheck(ServerLevel level, ServerPlayer player, Predicate<BlockPos> reserved) {
        this.level = level;
        this.player = player;
        this.reserved = reserved;
    }

    /**
     * @param wanted changes without their old state; spots already as wanted are dropped
     * @param floorY above this height a natural block with air under it counts as somebody's roof
     * @param skip   drop the spots that fail instead of refusing the whole list
     */
    Outcome check(List<Change> wanted, int floorY, boolean skip) {
        List<Change> changes = new ArrayList<>();
        Set<BlockPos> planned = new HashSet<>();
        // Only what really changes: a block left as it is still counts as a neighbour to protect.
        for (Change change : wanted) {
            BlockPos pos = change.pos;
            if (!level.hasChunk(pos.getX() >> 4, pos.getZ() >> 4) || level.getBlockState(pos) != change.placed) {
                planned.add(pos);
            }
        }

        for (Change change : wanted) {
            BlockPos pos = change.pos;
            String code = null;
            if (level.isOutsideBuildHeight(pos) || !level.getWorldBorder().isWithinBounds(pos)) {
                code = "in_the_way";
            } else if (!level.hasChunk(pos.getX() >> 4, pos.getZ() >> 4)) {
                code = "too_far";
            } else {
                BlockState old = level.getBlockState(pos);
                if (old == change.placed) continue;
                change.old = old;
                if (!level.mayInteract(player, pos)) code = "not_allowed";
                else if (reserved.test(pos) || !harmless(change, planned, floorY)) code = "in_the_way";
            }
            if (code == null) changes.add(change);
            else if (!skip) return Outcome.refuse(code);
        }
        if (!changes.isEmpty() && entityInTheWay(changes)) return Outcome.refuse("in_the_way");
        return new Outcome(null, changes);
    }

    private boolean harmless(Change change, Set<BlockPos> planned, int floorY) {
        BlockState old = change.old;
        boolean water = change.fluidOk && old.is(Blocks.WATER);
        if (!water && !BlockRules.replaceable(old)) return false;

        // A roof or overhang made of dirt or stone: do not take it down.
        if (BlockRules.natural(old) && change.pos.getY() > floorY
                && level.getBlockState(change.pos.below()).isAir()) return false;

        for (Direction side : Direction.values()) {
            BlockPos next = change.pos.relative(side);
            if (planned.contains(next) || !level.hasChunk(next.getX() >> 4, next.getZ() >> 4)) continue;
            BlockState state = level.getBlockState(next);
            if (state.getFluidState().is(FluidTags.LAVA)) return false;
            // Clearing a spot beside water would let it flood in.
            if (change.placed.isAir() && !change.fluidOk && !state.getFluidState().isEmpty()
                    && side != Direction.DOWN) return false;
            // Something small (a torch, sign, rail, crop, door...) that may hang on this block.
            if (!old.isAir() && !water && fragile(state)) return false;
        }
        return true;
    }

    private static boolean fragile(BlockState state) {
        return !state.isAir() && state.getFluidState().isEmpty() && !BlockRules.plant(state)
                && !BlockRules.natural(state)
                && (state.hasBlockEntity()
                || !state.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO));
    }

    /** Do not bury a player or a pet, or knock a painting or armour stand off. */
    private boolean entityInTheWay(List<Change> changes) {
        AABB box = null;
        for (Change change : changes) {
            AABB block = new AABB(change.pos);
            box = box == null ? block : box.minmax(block);
        }
        List<Entity> entities = level.getEntities((Entity) null, box.inflate(1), SafetyCheck::precious);
        for (Entity entity : entities) {
            for (Change change : changes) {
                boolean hit = entity instanceof HangingEntity
                        ? !change.old.isAir() && entity.getBoundingBox().inflate(0.1).intersects(new AABB(change.pos))
                        || !change.placed.isAir() && entity.getBoundingBox().intersects(new AABB(change.pos))
                        : !change.placed.getCollisionShape(level, change.pos).isEmpty()
                        && entity.getBoundingBox().intersects(new AABB(change.pos).deflate(0.01));
                if (hit) return true;
            }
        }
        return false;
    }

    private static boolean precious(Entity entity) {
        if (entity instanceof Player p) return !p.isSpectator();
        if (entity instanceof HangingEntity || entity instanceof ArmorStand) return true;
        if (!(entity instanceof LivingEntity)) return false;
        return entity.hasCustomName()
                || entity instanceof OwnableEntity pet && pet.getOwnerUUID() != null
                || entity instanceof Mob mob && mob.isPersistenceRequired();
    }
}
