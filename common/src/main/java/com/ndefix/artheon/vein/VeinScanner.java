package com.ndefix.artheon.vein;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Server-side ore search in a sphere around a point. Never loads chunks. */
public final class VeinScanner {

    private VeinScanner() {
    }

    /** True when every chunk touched by the bounding square of the sphere is already loaded (non-loading lookup). */
    public static boolean isAreaLoaded(ServerLevel level, Vec3 center, int radius) {
        int minChunkX = SectionPos.blockToSectionCoord(Mth.floor(center.x - radius));
        int maxChunkX = SectionPos.blockToSectionCoord(Mth.floor(center.x + radius));
        int minChunkZ = SectionPos.blockToSectionCoord(Mth.floor(center.z - radius));
        int maxChunkZ = SectionPos.blockToSectionCoord(Mth.floor(center.z + radius));
        for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
                if (!level.hasChunk(chunkX, chunkZ)) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * Positions of all ores whose block centre lies within RADIUS of the centre point (a sphere), nearest first when
     * there are more than MAX_ORES. The caller must have checked isAreaLoaded first.
     * To scan a cube instead of a sphere, delete the two "radiusSqr" distance checks below.
     */
    public static List<BlockPos> scan(ServerLevel level, Vec3 center) {
        int radius = VeinStats.RADIUS;
        double radiusSqr = (double) radius * radius;

        int minX = Mth.floor(center.x - radius);
        int maxX = Mth.floor(center.x + radius);
        int minZ = Mth.floor(center.z - radius);
        int maxZ = Mth.floor(center.z + radius);
        int minY = Math.max(level.getMinBuildHeight(), Mth.floor(center.y - radius));
        int maxY = Math.min(level.getMaxBuildHeight() - 1, Mth.floor(center.y + radius));

        List<BlockPos> hits = new ArrayList<>();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int x = minX; x <= maxX; x++) {
            double dx = x + 0.5 - center.x;
            for (int z = minZ; z <= maxZ; z++) {
                double dz = z + 0.5 - center.z;
                double flatSqr = dx * dx + dz * dz;
                if (flatSqr > radiusSqr) {
                    continue;
                }
                for (int y = minY; y <= maxY; y++) {
                    double dy = y + 0.5 - center.y;
                    if (flatSqr + dy * dy > radiusSqr) {
                        continue;
                    }
                    cursor.set(x, y, z);
                    if (VeinTargeting.isOre(level.getBlockState(cursor))) {
                        hits.add(cursor.immutable());
                    }
                }
            }
        }
        return nearest(hits, center, VeinStats.MAX_ORES);
    }

    private static List<BlockPos> nearest(List<BlockPos> list, Vec3 center, int max) {
        if (list.size() <= max) {
            return list;
        }
        List<BlockPos> sorted = new ArrayList<>(list);
        sorted.sort(Comparator.comparingDouble((BlockPos pos) -> distanceSqr(pos, center)));
        return new ArrayList<>(sorted.subList(0, max));
    }

    private static double distanceSqr(BlockPos pos, Vec3 center) {
        double dx = pos.getX() + 0.5 - center.x;
        double dy = pos.getY() + 0.5 - center.y;
        double dz = pos.getZ() + 0.5 - center.z;
        return dx * dx + dy * dy + dz * dz;
    }
}
