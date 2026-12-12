package com.skyframework.snifferamulet;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** Protección del amuleto lleno cuando está tirado en el mundo (config "indestructible"). */
public final class AmuletProtection {
	private AmuletProtection() {
	}

	public static boolean isProtected(ItemEntity item) {
		return SnifferAmulet.Config.get().indestructible && SnifferAmuletItem.isFilled(item.getItem());
	}

	/** Cada tick: nunca caduca (como los objetos de /give con vida infinita). */
	public static void tick(ItemEntity item) {
		if (!item.level().isClientSide && isProtected(item) && item.getAge() >= 0) {
			item.setUnlimitedLifetime();
		}
	}

	/**
	 * Lo sube encima del bloque más alto de su columna; si la columna está vacía (islas en el vacío), al punto de
	 * aparición del mundo. Se queda quieto ahí.
	 */
	public static void rescue(ItemEntity item) {
		Level level = item.level();
		BlockPos column = BlockPos.containing(item.getX(), level.getMinBuildHeight(), item.getZ());
		int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, column.getX(), column.getZ());
		Vec3 target;
		if (top > level.getMinBuildHeight()) {
			target = new Vec3(item.getX(), top + 0.5, item.getZ());
		} else {
			BlockPos spawn = level.getSharedSpawnPos();
			int spawnTop = level.getHeight(Heightmap.Types.MOTION_BLOCKING, spawn.getX(), spawn.getZ());
			target = new Vec3(spawn.getX() + 0.5, Math.max(spawnTop, spawn.getY()) + 0.5, spawn.getZ() + 0.5);
		}
		item.teleportTo(target.x, target.y, target.z);
		item.setDeltaMovement(Vec3.ZERO);
		item.fallDistance = 0;
		SnifferAmulet.LOGGER.info("Amuleto con sniffer rescatado del vacío en {}", BlockPos.containing(target));
	}
}
