package dev.tinkerwisp.common.entity;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

public final class ModEntities {
    public static final ResourceLocation WISP_ID = ResourceLocation.fromNamespaceAndPath("tinkerwisp", "wisp");
    public static final EntityType<WispEntity> WISP = EntityType.Builder
            .<WispEntity>of(WispEntity::new, MobCategory.MISC)
            .sized(0.5f, 0.5f)
            .clientTrackingRange(8)
            .updateInterval(1)
            .noSave()
            .noSummon()
            .fireImmune()
            .build(WISP_ID.toString());

    private ModEntities() {
    }

    public static void register() {
        Registry.register(BuiltInRegistries.ENTITY_TYPE, WISP_ID, WISP);
    }
}
