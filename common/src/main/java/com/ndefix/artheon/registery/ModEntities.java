package com.ndefix.artheon.registry;

import com.ndefix.artheon.aegis.AegisDomeEntity;
import com.ndefix.artheon.seal.BladeSealEntity;
import com.ndefix.artheon.seal.FallingBladeEntity;
import com.ndefix.artheon.singularity.SingularityEntity;
import com.ndefix.artheon.storm.StormArcEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import com.ndefix.artheon.dawn.DawnArrowEntity;
import com.ndefix.artheon.dawn.DawnBowEntity;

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

    /** The circle of the Seal of a Hundred Blades. Same rules as the singularity. */
    public static final EntityType<BladeSealEntity> BLADE_SEAL = EntityType.Builder
            .<BladeSealEntity>of(BladeSealEntity::new, MobCategory.MISC)
            .sized(1.0F, 1.0F)
            .fireImmune()
            .noSave()
            .noSummon()
            .clientTrackingRange(10)
            .updateInterval(20)
            .build("blade_seal");

    /** One falling blade. Lives a few ticks, motion is simulated on both sides, so a low update interval is enough. */
    public static final EntityType<FallingBladeEntity> FALLING_BLADE = EntityType.Builder
            .<FallingBladeEntity>of(FallingBladeEntity::new, MobCategory.MISC)
            .sized(0.5F, 0.5F)
            .fireImmune()
            .noSave()
            .noSummon()
            .clientTrackingRange(8)
            .updateInterval(20)
            .build("falling_blade");

    /** The dome of the Aegis of the Unbroken. Same rules as the singularity. */
    public static final EntityType<AegisDomeEntity> AEGIS_DOME = EntityType.Builder
            .<AegisDomeEntity>of(AegisDomeEntity::new, MobCategory.MISC)
            .sized(1.0F, 1.0F)
            .fireImmune()
            .noSave()
            .noSummon()
            .clientTrackingRange(10)
            .updateInterval(20)
            .build("aegis_dome");

    /** One lightning arc of the Stormcaller's Sigil. Lives about half a second. */
    public static final EntityType<StormArcEntity> STORM_ARC = EntityType.Builder
            .<StormArcEntity>of(StormArcEntity::new, MobCategory.MISC)
            .sized(0.5F, 0.5F)
            .fireImmune()
            .noSave()
            .noSummon()
            .clientTrackingRange(8)
            .updateInterval(20)
            .build("storm_arc");

    /** The bow of light of the Arc of the Dawn. Follows its owner, so it is synchronized more often. */
    public static final EntityType<DawnBowEntity> DAWN_BOW = EntityType.Builder
            .<DawnBowEntity>of(DawnBowEntity::new, MobCategory.MISC)
            .sized(0.5F, 0.5F)
            .fireImmune()
            .noSave()
            .noSummon()
            .clientTrackingRange(10)
            .updateInterval(2)
            .build("dawn_bow");



    /** One arrow of light. Motion is simulated on both sides, so a low update interval is enough. */
    public static final EntityType<DawnArrowEntity> DAWN_ARROW = EntityType.Builder
            .<DawnArrowEntity>of(DawnArrowEntity::new, MobCategory.MISC)
            .sized(0.5F, 0.5F)
            .fireImmune()
            .noSave()
            .noSummon()
            .clientTrackingRange(10)
            .updateInterval(20)
            .build("dawn_arrow");



    /** Effects of the ascended abilities. ALL_SEEING follows its owner, hence the short update interval. */
    public static final EntityType<com.ndefix.artheon.ascension.AscensionEffectEntity> ASCENSION_EFFECT = EntityType.Builder
            .<com.ndefix.artheon.ascension.AscensionEffectEntity>of(
                    com.ndefix.artheon.ascension.AscensionEffectEntity::new, MobCategory.MISC)
            .sized(0.5F, 0.5F)
            .fireImmune()
            .noSave()
            .noSummon()
            .clientTrackingRange(10)
            .updateInterval(2)
            .build("ascension_effect");



    /** The eye of the Eye of the Abyss. Follows its owner, so it is synchronized often. */
    public static final EntityType<com.ndefix.artheon.eye.AbyssEyeEntity> ABYSS_EYE = EntityType.Builder
            .<com.ndefix.artheon.eye.AbyssEyeEntity>of(
                    com.ndefix.artheon.eye.AbyssEyeEntity::new, MobCategory.MISC)
            .sized(0.5F, 0.5F)
            .fireImmune()
            .noSave()
            .noSummon()
            .clientTrackingRange(10)
            .updateInterval(2)
            .build("abyss_eye");

    /** One gaze beam of the Eye of the Abyss. Lives less than a second. */
    public static final EntityType<com.ndefix.artheon.eye.AbyssBeamEntity> ABYSS_BEAM = EntityType.Builder
            .<com.ndefix.artheon.eye.AbyssBeamEntity>of(
                    com.ndefix.artheon.eye.AbyssBeamEntity::new, MobCategory.MISC)
            .sized(0.5F, 0.5F)
            .fireImmune()
            .noSave()
            .noSummon()
            .clientTrackingRange(10)
            .updateInterval(20)
            .build("abyss_beam");

    private ModEntities() {
    }
}