package com.ndefix.artheon.component;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * A position remembered by the Wayfarer's Anchor. Stored as a data component on the item stack,
 * so it is persisted with the inventory and synchronized to clients automatically.
 */
public record AnchorLocation(ResourceKey<Level> dimension, double x, double y, double z) {

    public static final Codec<AnchorLocation> CODEC = RecordCodecBuilder.<AnchorLocation>create(instance -> instance.group(
            Level.RESOURCE_KEY_CODEC.fieldOf("dimension").forGetter(AnchorLocation::dimension),
            Codec.DOUBLE.fieldOf("x").forGetter(AnchorLocation::x),
            Codec.DOUBLE.fieldOf("y").forGetter(AnchorLocation::y),
            Codec.DOUBLE.fieldOf("z").forGetter(AnchorLocation::z)
    ).apply(instance, AnchorLocation::new)).validate(AnchorLocation::validate);

    public static final StreamCodec<ByteBuf, AnchorLocation> STREAM_CODEC = StreamCodec.composite(
            ResourceKey.streamCodec(Registries.DIMENSION), AnchorLocation::dimension,
            ByteBufCodecs.DOUBLE, AnchorLocation::x,
            ByteBufCodecs.DOUBLE, AnchorLocation::y,
            ByteBufCodecs.DOUBLE, AnchorLocation::z,
            AnchorLocation::new
    );

    public Vec3 position() {
        return new Vec3(x, y, z);
    }

    private static DataResult<AnchorLocation> validate(AnchorLocation location) {
        if (!Double.isFinite(location.x()) || !Double.isFinite(location.y()) || !Double.isFinite(location.z())) {
            return DataResult.error(() -> "Anchor location contains non-finite coordinates");
        }
        if (Math.abs(location.x()) > Level.MAX_LEVEL_SIZE
                || Math.abs(location.y()) > Level.MAX_LEVEL_SIZE
                || Math.abs(location.z()) > Level.MAX_LEVEL_SIZE) {
            return DataResult.error(() -> "Anchor location is outside of the world limits");
        }
        return DataResult.success(location);
    }
}