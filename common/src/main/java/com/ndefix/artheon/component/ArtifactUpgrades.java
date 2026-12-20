package com.ndefix.artheon.component;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ExtraCodecs;

import java.util.HashMap;
import java.util.Map;

/** Purchased levels of one artifact stack: branch id -> level. Stored as a data component on the item. */
public record ArtifactUpgrades(Map<String, Integer> levels) {

    public static final ArtifactUpgrades EMPTY = new ArtifactUpgrades(Map.of());

    public static final Codec<ArtifactUpgrades> CODEC = Codec.unboundedMap(Codec.STRING, ExtraCodecs.NON_NEGATIVE_INT)
            .xmap(ArtifactUpgrades::new, ArtifactUpgrades::levels);

    private static final StreamCodec<ByteBuf, Map<String, Integer>> LEVELS_STREAM =
            ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.VAR_INT);

    public static final StreamCodec<ByteBuf, ArtifactUpgrades> STREAM_CODEC =
            LEVELS_STREAM.map(ArtifactUpgrades::new, ArtifactUpgrades::levels);

    public ArtifactUpgrades {
        levels = Map.copyOf(levels);
    }

    public int level(String branchId) {
        return levels.getOrDefault(branchId, 0);
    }

    public boolean isEmpty() {
        return levels.isEmpty();
    }

    public ArtifactUpgrades with(String branchId, int level) {
        Map<String, Integer> copy = new HashMap<>(levels);
        if (level <= 0) {
            copy.remove(branchId);
        } else {
            copy.put(branchId, level);
        }
        return new ArtifactUpgrades(copy);
    }
}