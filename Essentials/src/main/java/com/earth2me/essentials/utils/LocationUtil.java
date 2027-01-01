package com.earth2me.essentials.utils;

import com.earth2me.essentials.Essentials;
import com.earth2me.essentials.IEssentials;
import net.ess3.api.IUser;
import net.ess3.api.TranslatableException;
import net.ess3.provider.WorldInfoProvider;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.LivingEntity;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

public final class LocationUtil {
    public static final int RADIUS = 3;
    public static final Vector3D[] VOLUME;
    // Water types used for TRANSPARENT_MATERIALS and is-water-safe config option
    private static final Set<Material> WATER_TYPES = EnumUtil.getAllMatching(Material.class,
            "FLOWING_WATER", "WATER");
    // Types checked by isBlockDamaging
    private static final Set<Material> DAMAGING_TYPES = EnumUtil.getAllMatching(Material.class,
        "BRITTLE_ICE", "CACTUS", "CAMPFIRE", "FIRE", "MAGMA_BLOCK", "POWDER_SNOW", "SOUL_CAMPFIRE", "SOUL_FIRE", "SWEET_BERRY_BUSH", "WITHER_ROSE");
    private static final Set<Material> LAVA_TYPES = EnumUtil.getAllMatching(Material.class,
            "FLOWING_LAVA", "LAVA", "STATIONARY_LAVA");
    private static final Set<Material> PORTAL_TYPES = EnumUtil.getAllMatching(Material.class,
            "NETHER_PORTAL", "PORTAL", "END_PORTAL", "ENDER_PORTAL", "END_GATEWAY");
    private static final Material LIGHT = EnumUtil.getMaterial("LIGHT");

    private static final Material PATH = EnumUtil.getMaterial("GRASS_PATH");

    private static final Material FARMLAND = EnumUtil.getMaterial("FARMLAND");

    // The player can stand inside these materials
    private static final Set<Material> HOLLOW_MATERIALS = EnumSet.noneOf(Material.class);
    private static final Set<Material> TRANSPARENT_MATERIALS = EnumSet.noneOf(Material.class);

    static {
        // If the server is running in a test environment, the isTransparent() method will blow up since
        // it requires the registry to be initialized. This is a workaround to prevent that from happening.
        if (!Essentials.TESTING) {
            // Include materials that are either marked as transparent OR have no physical collision box
            // This natively covers pink petals, wild flowers, tall grass, leaf litter, etc.
            for (final Material mat : Material.values()) {
                if (mat.isTransparent() || !mat.isSolid()) {
                    HOLLOW_MATERIALS.add(mat);
                }
            }
        }

        // Force water types to be considered safe in this fork
        HOLLOW_MATERIALS.addAll(WATER_TYPES);

        TRANSPARENT_MATERIALS.addAll(HOLLOW_MATERIALS);
        TRANSPARENT_MATERIALS.addAll(WATER_TYPES);

        // Barrier is transparent, but solid
        HOLLOW_MATERIALS.remove(Material.BARRIER);

        // Path and farmland are transparent, but solid
        HOLLOW_MATERIALS.remove(PATH);
        HOLLOW_MATERIALS.remove(FARMLAND);

        // Remove dangerous/damaging non-solid blocks from hollow materials to prevent false-safeties
        HOLLOW_MATERIALS.removeAll(DAMAGING_TYPES);
        HOLLOW_MATERIALS.removeAll(LAVA_TYPES);
        HOLLOW_MATERIALS.removeAll(PORTAL_TYPES);

        // Light blocks can be passed through and are not considered transparent for some reason
        if (LIGHT != null) {
            HOLLOW_MATERIALS.add(LIGHT);
        }
    }

    static {
        final List<Vector3D> pos = new ArrayList<>();
        for (int x = -RADIUS; x <= RADIUS; x++) {
            for (int y = -RADIUS; y <= RADIUS; y++) {
                for (int z = -RADIUS; z <= RADIUS; z++) {
                    pos.add(new Vector3D(x, y, z));
                }
            }
        }
        pos.sort(Comparator.comparingInt(a -> a.x * a.x + a.y * a.y + a.z * a.z));
        VOLUME = pos.toArray(new Vector3D[0]);
    }

    private LocationUtil() {
    }

    public static void setIsWaterSafe(final boolean isWaterSafe) {
        // Override to always treat water as safe in our fork
        HOLLOW_MATERIALS.addAll(WATER_TYPES);
    }

    public static ItemStack convertBlockToItem(final Block block) {
        return new ItemStack(block.getType(), 1);
    }

    public static Location getTarget(final LivingEntity entity) throws Exception {
        return getTarget(entity, 300);
    }

    public static Location getTarget(final LivingEntity entity, final int maxDistance) throws Exception {
        Block block = null;
        try {
            block = entity.getTargetBlock(TRANSPARENT_MATERIALS, maxDistance);
        } catch (final NoSuchMethodError ignored) {
        } // failing now :(
        if (block == null) {
            throw new Exception("Not targeting a block");
        }
        return block.getLocation();
    }

    public static boolean isBlockAboveAir(IEssentials ess, final World world, final int x, final int y, final int z) {
        return y > ess.provider(WorldInfoProvider.class).getMaxHeight(world) || HOLLOW_MATERIALS.contains(world.getBlockAt(x, y - 1, z).getType());
    }

    public static boolean isBlockOutsideWorldBorder(final World world, final int x, final int z) {
        final Location center = world.getWorldBorder().getCenter();
        final int radius = (int) world.getWorldBorder().getSize() / 2;
        final int x1 = center.getBlockX() - radius, x2 = center.getBlockX() + radius;
        final int z1 = center.getBlockZ() - radius, z2 = center.getBlockZ() + radius;
        return x < x1 || x > x2 || z < z1 || z > z2;
    }

    public static int getXInsideWorldBorder(final World world, final int x) {
        final Location center = world.getWorldBorder().getCenter();
        final int radius = (int) world.getWorldBorder().getSize() / 2;
        final int x1 = center.getBlockX() - radius, x2 = center.getBlockX() + radius;
        if (x < x1) {
            return x1;
        } else if (x > x2) {
            return x2;
        }
        return x;
    }

    public static int getZInsideWorldBorder(final World world, final int z) {
        final Location center = world.getWorldBorder().getCenter();
        final int radius = (int) world.getWorldBorder().getSize() / 2;
        final int z1 = center.getBlockZ() - radius, z2 = center.getBlockZ() + radius;
        if (z < z1) {
            return z1;
        } else if (z > z2) {
            return z2;
        }
        return z;
    }

    public static boolean isBlockUnsafeForUser(IEssentials ess, final IUser user, final World world, final int x, final int y, final int z) {
        if (world == null) {
            return true;
        }
        final int minY = ess == null ? world.getMinHeight() : ess.provider(WorldInfoProvider.class).getMinHeight(world);
        final int maxY = ess == null ? world.getMaxHeight() : ess.provider(WorldInfoProvider.class).getMaxHeight(world);

        if (isBlockOutsideWorldBorder(world, x, z)) {
            return true;
        }

        final boolean validUser = user.getBase().isOnline() && world.equals(user.getBase().getWorld());
        final boolean isCreativeOrSpectator = validUser && (user.getBase().getGameMode() == GameMode.CREATIVE || user.getBase().getGameMode() == GameMode.SPECTATOR);
        final boolean isInvulnerable = isCreativeOrSpectator || (validUser && user.isGodModeEnabled());
        final boolean canFly = validUser && user.getBase().getAllowFlight();

        if (!isCreativeOrSpectator && (y <= minY || y > maxY)) {
            return true;
        }

        if (isInvulnerable && canFly) {
            return false;
        }

        if (isBlockDamaging(world, x, y, z)) {
            return true;
        }

        // If they can fly, hovering over air within valid world height & border is safe
        if (isBlockAboveAir(ess, world, x, y, z)) {
            return !canFly;
        }

        return false;
    }

    public static boolean isBlockUnsafe(IEssentials ess, final World world, final int x, final int y, final int z) {
        return isBlockDamaging(world, x, y, z) || isBlockAboveAir(ess, world, x, y, z);
    }

    private static boolean isBlockUnsafe(IEssentials ess, final World world, final int x, final int y, final int z, final int maxY) {
        return y >= maxY || isBlockUnsafe(ess, world, x, y, z);
    }

    public static boolean isBlockDamaging(final World world, final int x, final int y, final int z) {
        final Material block = world.getBlockAt(x, y, z).getType();
        final Material below = world.getBlockAt(x, y - 1, z).getType();
        final Material above = world.getBlockAt(x, y + 1, z).getType();

        if (DAMAGING_TYPES.contains(below) || LAVA_TYPES.contains(below) || MaterialUtil.isBed(below)) {
            return true;
        }

        if (PORTAL_TYPES.contains(block) || PORTAL_TYPES.contains(below) || PORTAL_TYPES.contains(above)) {
            return true;
        }

        return !HOLLOW_MATERIALS.contains(block) || !HOLLOW_MATERIALS.contains(above);
    }

    // Not needed if using getSafeDestination(loc)
    public static Location getRoundedDestination(final Location loc) {
        final World world = loc.getWorld();
        final int x = loc.getBlockX();
        final int y = (int) Math.round(loc.getY());
        final int z = loc.getBlockZ();
        return new Location(world, x + 0.5, y, z + 0.5, loc.getYaw(), loc.getPitch());
    }

    /**
     * @deprecated Use {@link #getSafeDestination(IEssentials, IUser, Location)}
     */
    @Deprecated
    public static Location getSafeDestination(final IUser user, final Location loc) throws Exception {
        return getSafeDestination(null, user, loc);
    }

    public static Location getSafeDestination(final IEssentials ess, final IUser user, final Location loc) throws Exception {
        if (loc == null || loc.getWorld() == null) {
            throw new TranslatableException("destinationNotSet");
        }
        if (!user.getBase().isOnline()) {
            return getSafeDestination(ess, loc);
        }

        final World world = loc.getWorld();
        final int minY = ess == null ? world.getMinHeight() : ess.provider(WorldInfoProvider.class).getMinHeight(world);
        final int maxY = ess == null ? world.getMaxHeight() : ess.provider(WorldInfoProvider.class).getMaxHeight(world);
        final int blockX = loc.getBlockX();
        final int blockY = (int) Math.round(loc.getY());
        final int blockZ = loc.getBlockZ();
        final boolean insideBorder = !isBlockOutsideWorldBorder(world, blockX, blockZ) && world.getWorldBorder().isInside(loc);
        final boolean withinHeight = loc.getY() > minY + 1 && loc.getY() <= maxY;

        final boolean isCreativeOrSpectator = user.getBase().getGameMode() == GameMode.CREATIVE || user.getBase().getGameMode() == GameMode.SPECTATOR;
        final boolean isInvulnerable = isCreativeOrSpectator || user.isGodModeEnabled();
        final boolean canFly = user.getBase().getAllowFlight();
        final boolean isFlying = user.getBase().isFlying();
        final boolean bypassSafety = ess == null || !ess.getSettings().isAlwaysTeleportSafety();

        if (isFlying && insideBorder && withinHeight && !isBlockDamaging(world, blockX, blockY, blockZ)) {
            user.getBase().setFlying(true);
            if (ess == null || ess.getSettings().isTeleportToCenterLocation()) {
                return getRoundedDestination(loc);
            } else {
                return loc;
            }
        }

        if (bypassSafety && insideBorder) {
            // Verify if user can bypass placement: creative/spectator, OR within safe world height and invulnerable/flying into non-damaging space
            if (isCreativeOrSpectator || (withinHeight && (isInvulnerable || (canFly && !isBlockDamaging(world, blockX, blockY, blockZ))))) {
                if (canFly && shouldFly(ess, loc)) {
                    user.getBase().setFlying(true);
                }

                if (ess == null || ess.getSettings().isTeleportToCenterLocation()) {
                    return getRoundedDestination(loc);
                } else {
                    return loc;
                }
            }
        }

        return getSafeDestination(ess, loc);
    }

    public static Location getSafeDestination(IEssentials ess, final Location loc) throws Exception {
        if (loc == null || loc.getWorld() == null) {
            throw new TranslatableException("destinationNotSet");
        }
        final WorldInfoProvider worldInfoProvider = ess.provider(WorldInfoProvider.class);

        final World world = loc.getWorld();
        final int worldMinY = worldInfoProvider.getMinHeight(world);
        final int worldLogicalY = worldInfoProvider.getLogicalHeight(world);
        final int worldMaxY = ess.getSettings().isConsiderWorldHeightForTeleportSafety() && loc.getBlockY() < worldLogicalY
                ? worldLogicalY
                : worldInfoProvider.getMaxHeight(world);
        int x = loc.getBlockX();
        int y = (int) Math.round(loc.getY());
        int z = loc.getBlockZ();
        if (isBlockOutsideWorldBorder(world, x, z)) {
            x = getXInsideWorldBorder(world, x);
            z = getZInsideWorldBorder(world, z);
        }
        final int origX = x;
        final int origY = y;
        final int origZ = z;
        while (isBlockAboveAir(ess, world, x, y, z)) {
            y -= 1;
            if (y < 0) {
                y = origY;
                break;
            }
        }
        if (isBlockUnsafe(ess, world, x, y, z, worldMaxY)) {
            x = Math.round(loc.getX()) == origX ? x - 1 : x + 1;
            z = Math.round(loc.getZ()) == origZ ? z - 1 : z + 1;
        }
        int i = 0;
        while (isBlockUnsafe(ess, world, x, y, z, worldMaxY)) {
            i++;
            if (i >= VOLUME.length) {
                x = origX;
                y = NumberUtil.constrainToRange(origY + RADIUS, worldMinY, worldMaxY);
                z = origZ;
                break;
            }
            x = origX + VOLUME[i].x;
            y = NumberUtil.constrainToRange(origY + VOLUME[i].y, worldMinY, worldMaxY);
            z = origZ + VOLUME[i].z;
        }
        while (isBlockUnsafe(ess, world, x, y, z, worldMaxY)) {
            y += 1;
            if (y >= worldMaxY) {
                x += 1;
                break;
            }
        }
        while (isBlockUnsafe(ess, world, x, y, z, worldMaxY)) {
            y -= 1;
            if (y <= worldMinY + 1) {
                x += 1;
                // Allow spawning at the top of the world, but not above the nether roof
                y = Math.min(world.getHighestBlockYAt(x, z) + 1, worldMaxY);
                if (x - 48 > loc.getBlockX()) {
                    throw new TranslatableException("holeInFloor");
                }
            }
        }
        return new Location(world, x + 0.5, y, z + 0.5, loc.getYaw(), loc.getPitch());
    }

    public static boolean shouldFly(IEssentials ess, final Location loc) {
        final WorldInfoProvider worldInfoProvider = ess.provider(WorldInfoProvider.class);
        final World world = loc.getWorld();
        final int x = loc.getBlockX();
        int y = (int) Math.round(loc.getY());
        final int z = loc.getBlockZ();
        int count = 0;
        // Check whether more than 2 unsafe block are below player.
        while (LocationUtil.isBlockUnsafe(ess, world, x, y, z) && y >= worldInfoProvider.getMinHeight(world)) {
            y--;
            count++;
            if (count > 2) {
                return true;
            }
        }

        // If not then check if player is in the void
        return y < worldInfoProvider.getMinHeight(world);
    }

    public static class Vector3D {
        public final int x;
        public final int y;
        public final int z;

        Vector3D(final int x, final int y, final int z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }
    }
}