package com.azox.utils.core.location;

import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;

/**
 * Safe-location finding and random-teleport sampling. A location is "safe" when the player can
 * stand there: solid floor, two passable blocks for the body, and no dangerous block at the feet.
 */
public final class LocationUtil {

    private static final Set<Material> UNSAFE_FLOOR = EnumSet.of(
            Material.LAVA, Material.FIRE, Material.MAGMA_BLOCK, Material.CACTUS,
            Material.CAMPFIRE, Material.SOUL_CAMPFIRE, Material.SWEET_BERRY_BUSH,
            Material.POWDER_SNOW, Material.WATER);

    /** True if a player can safely stand with their feet at {@code loc}. */
    public boolean isSafe(Location loc) {
        World world = loc.getWorld();
        if (world == null) {
            return false;
        }
        int y = loc.getBlockY();
        if (y <= world.getMinHeight() + 1 || y >= world.getMaxHeight() - 1) {
            return false;
        }
        Block feet = loc.getBlock();
        Block head = feet.getRelative(0, 1, 0);
        Block floor = feet.getRelative(0, -1, 0);
        if (!feet.isPassable() || !head.isPassable()) {
            return false;
        }
        if (!floor.getType().isSolid()) {
            return false;
        }
        return !UNSAFE_FLOOR.contains(floor.getType()) && !UNSAFE_FLOOR.contains(feet.getType());
    }

    /** Scans the vertical column at (x,z) for the highest safe standing spot. */
    public Optional<Location> safeInColumn(World world, int x, int z) {
        int max = world.getMaxHeight() - 2;
        int min = world.getMinHeight() + 1;
        for (int y = max; y > min; y--) {
            Location candidate = new Location(world, x + 0.5, y, z + 0.5);
            if (isSafe(candidate)) {
                return Optional.of(candidate);
            }
        }
        return Optional.empty();
    }

    /**
     * Attempts to find a random safe location around {@code center} within [minRadius, maxRadius].
     * Makes up to {@code attempts} tries; empty if none found (caller should message + refund).
     */
    public Optional<Location> randomSafe(Location center, int minRadius, int maxRadius, int attempts) {
        World world = center.getWorld();
        if (world == null) {
            return Optional.empty();
        }
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        for (int i = 0; i < attempts; i++) {
            double angle = rng.nextDouble(0, Math.PI * 2);
            int distance = rng.nextInt(minRadius, Math.max(minRadius + 1, maxRadius));
            int x = center.getBlockX() + (int) (Math.cos(angle) * distance);
            int z = center.getBlockZ() + (int) (Math.sin(angle) * distance);
            Optional<Location> found = safeInColumn(world, x, z);
            if (found.isPresent()) {
                return found;
            }
        }
        return Optional.empty();
    }

    /** Centers a location on the block and clears pitch to look forward. */
    public static Location centered(Location loc) {
        Location c = loc.clone();
        c.setX(c.getBlockX() + 0.5);
        c.setZ(c.getBlockZ() + 0.5);
        return c;
    }
}
