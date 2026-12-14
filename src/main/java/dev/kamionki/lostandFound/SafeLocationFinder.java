package dev.kamionki.lostandFound;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;

public final class SafeLocationFinder {

    private static final int LOCAL_RADIUS = 16;
    private static final int LOCAL_VERTICAL_RANGE = 24;
    private static final int FALLBACK_RADIUS = 32;

    private SafeLocationFinder() {
    }

    public record SafeResult(Location location, boolean shifted) {
    }

    public static SafeResult findSafeLocation(Location rawLocation) {
        World world = rawLocation.getWorld();
        if (world == null) {
            return new SafeResult(rawLocation, false);
        }

        int originX = rawLocation.getBlockX();
        int originY = rawLocation.getBlockY();
        int originZ = rawLocation.getBlockZ();

        int minY = world.getMinHeight() + 1;
        int maxY = (world.getEnvironment() == World.Environment.NETHER && originY < 126)
                ? 124
                : world.getMaxHeight() - 2;

        // If the exact death spot is already safe, keep it untouched
        if (originY >= minY && originY <= maxY && isSafeSpot(world, originX, originY, originZ)) {
            return new SafeResult(rawLocation, false);
        }

        int clampedY = Math.clamp(originY, minY, maxY);

        // Pass 1: Local 3D search around the death point (expanding horizontal rings)
        Location localSafe = searchExpandingRings(world, originX, clampedY, originZ, minY, maxY, LOCAL_RADIUS, LOCAL_VERTICAL_RANGE);
        if (localSafe != null) {
            return new SafeResult(localSafe, true);
        }

        // Pass 2: Wider full-column search (handles deep Void or large lava lakes)
        Location fallbackSafe = searchFullColumns(world, originX, clampedY, originZ, minY, maxY, FALLBACK_RADIUS);
        if (fallbackSafe != null) {
            return new SafeResult(fallbackSafe, true);
        }

        // Pass 3: Ultimate fallback if no solid ground exists nearby (e.g. far out over End void)
        double safeY = originY < minY
                ? (world.getEnvironment() == World.Environment.THE_END ? 64.0 : minY + 1.0)
                : clampedY;
        return new SafeResult(new Location(world, originX + 0.5, safeY, originZ + 0.5), safeY != rawLocation.getY());
    }

    private static Location searchExpandingRings(
            World world,
            int originX,
            int originY,
            int originZ,
            int minY,
            int maxY,
            int maxRadius,
            int verticalRange
    ) {
        for (int radius = 0; radius <= maxRadius; radius++) {
            Location bestInRing = null;
            double bestDistSq = Double.MAX_VALUE;

            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (radius > 0 && Math.abs(dx) != radius && Math.abs(dz) != radius) {
                        continue; // Only check perimeter of this ring
                    }

                    int x = originX + dx;
                    int z = originZ + dz;
                    if (!world.isChunkLoaded(x >> 4, z >> 4)) {
                        continue;
                    }

                    for (int dyStep = 0; dyStep <= verticalRange; dyStep++) {
                        int[] candidateYs = (dyStep == 0)
                                ? new int[]{originY}
                                : new int[]{originY + dyStep, originY - dyStep};

                        for (int y : candidateYs) {
                            if (y < minY || y > maxY) {
                                continue;
                            }
                            if (!isSafeSpot(world, x, y, z)) {
                                continue;
                            }

                            double dy = y - originY;
                            double distSq = (double) dx * dx + dy * dy + (double) dz * dz;
                            if (distSq < bestDistSq) {
                                bestDistSq = distSq;
                                bestInRing = new Location(world, x + 0.5, y, z + 0.5);
                            }
                        }
                    }
                }
            }

            if (bestInRing != null) {
                return bestInRing;
            }
        }
        return null;
    }

    private static Location searchFullColumns(
            World world,
            int originX,
            int originY,
            int originZ,
            int minY,
            int maxY,
            int maxRadius
    ) {
        boolean isNether = world.getEnvironment() == World.Environment.NETHER;

        for (int radius = 0; radius <= maxRadius; radius++) {
            Location bestInRing = null;
            double bestDistSq = Double.MAX_VALUE;

            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (radius > 0 && Math.abs(dx) != radius && Math.abs(dz) != radius) {
                        continue;
                    }

                    int x = originX + dx;
                    int z = originZ + dz;
                    if (!world.isChunkLoaded(x >> 4, z >> 4)) {
                        continue;
                    }

                    // Fast check at surface height first for non-Nether dimensions
                    if (!isNether) {
                        int surfaceY = world.getHighestBlockYAt(x, z) + 1;
                        if (surfaceY >= minY && surfaceY <= maxY && isSafeSpot(world, x, surfaceY, z)) {
                            double dy = surfaceY - originY;
                            double distSq = (double) dx * dx + dy * dy + (double) dz * dz;
                            if (distSq < bestDistSq) {
                                bestDistSq = distSq;
                                bestInRing = new Location(world, x + 0.5, surfaceY, z + 0.5);
                            }
                            continue;
                        }
                    }

                    // Scan column vertically for caves / Nether ledges
                    for (int y = maxY; y >= minY; y--) {
                        if (isSafeSpot(world, x, y, z)) {
                            double dy = y - originY;
                            double distSq = (double) dx * dx + dy * dy + (double) dz * dz;
                            if (distSq < bestDistSq) {
                                bestDistSq = distSq;
                                bestInRing = new Location(world, x + 0.5, y, z + 0.5);
                            }
                        }
                    }
                }
            }

            if (bestInRing != null) {
                return bestInRing;
            }
        }
        return null;
    }

    private static boolean isSafeSpot(World world, int x, int y, int z) {
        Block feet = world.getBlockAt(x, y, z);
        Block head = world.getBlockAt(x, y + 1, z);
        Block floor = world.getBlockAt(x, y - 1, z);

        if (!feet.isPassable() || isHazardousSpace(feet.getType())) {
            return false;
        }
        if (!head.isPassable() || isHazardousSpace(head.getType())) {
            return false;
        }
        return floor.isSolid() && !isHazardousFloor(floor.getType());
    }

    private static boolean isHazardousSpace(Material type) {
        return switch (type) {
            case LAVA, FIRE, SOUL_FIRE, POWDER_SNOW, WITHER_ROSE, SWEET_BERRY_BUSH -> true;
            default -> false;
        };
    }

    private static boolean isHazardousFloor(Material type) {
        return switch (type) {
            case LAVA, FIRE, SOUL_FIRE, MAGMA_BLOCK, CACTUS, CAMPFIRE, SOUL_CAMPFIRE, POINTED_DRIPSTONE, POWDER_SNOW -> true;
            default -> false;
        };
    }
}
