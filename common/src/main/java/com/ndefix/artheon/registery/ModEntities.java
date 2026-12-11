package com.ndefix.artheon.registry;

import com.ndefix.artheon.singularity.SingularityEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

public final class ModEntities {

    /** Not saved, not summonable by command (it needs an owner), fire immune. Tracked up to 10 chunks away. */
    public static final EntityType<SingularityEntity> SINGULARITY = EntityType.Builder
            .<SingularityEntity>of(SingularityEntity::new, MobCategory.MISC)
            .sized(1.0F, 1.0F)
            .fireImmune()
            .noSave()
            .noSummon()
            .clientTrackingRange(10)
            .updateInterval(20)
            .build("singularity");

    private ModEntities() {
    }
}