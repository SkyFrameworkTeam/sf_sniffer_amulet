package com.skyframework.snifferamulet;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.animal.sniffer.Sniffer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.UUID;

/**
 * Amuleto del sniffer. Vacío: clic derecho sobre un sniffer lo guarda (NBT completo de la entidad, incluidos los datos
 * que añadan otros mods) y lo quita del mundo. Lleno: clic derecho sobre un bloque lo suelta en el hueco libre más cercano
 * y el amuleto vuelve a quedar vacío. Toda la lógica corre en el servidor; el cliente solo pinta el tooltip y el modelo
 * (CUSTOM_MODEL_DATA 1 = lleno).
 */
public class SnifferAmuletItem extends Item {
	private static final String KEY = "sf_sniffer_amulet";
	/** Radio y altura de búsqueda de un hueco libre al soltar. */
	private static final int SEARCH_RADIUS = 4;
	private static final int SEARCH_UP = 4;

	public SnifferAmuletItem(Properties properties) {
		super(properties);
	}

	// --- datos guardados en el amuleto (custom_data, viajan al cliente para el tooltip) ---------------------

	public static boolean isFilled(ItemStack stack) {
		return stack.getItem() instanceof SnifferAmuletItem && data(stack).contains("Entity");
	}

	static CompoundTag data(ItemStack stack) {
		CustomData custom = stack.get(DataComponents.CUSTOM_DATA);
		return custom == null ? new CompoundTag() : custom.copyTag().getCompound(KEY);
	}

	public static void fill(ItemStack stack, CompoundTag entityTag, Sniffer sniffer, Player owner) {
		CompoundTag info = new CompoundTag();
		info.put("Entity", entityTag);
		info.putUUID("Owner", owner.getUUID());
		info.putString("OwnerName", owner.getGameProfile().getName());
		if (sniffer.hasCustomName()) {
			info.putString("Name", Component.Serializer.toJson(sniffer.getCustomName(), sniffer.registryAccess()));
		}
		info.putBoolean("Baby", sniffer.isBaby());
		info.putFloat("Health", sniffer.getHealth());
		info.putFloat("MaxHealth", sniffer.getMaxHealth());
		CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.put(KEY, info));
		stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(1));
		stack.set(DataComponents.RARITY, Rarity.UNCOMMON);
	}

	private static void empty(ItemStack stack) {
		CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.remove(KEY));
		CustomData custom = stack.get(DataComponents.CUSTOM_DATA);
		if (custom != null && custom.isEmpty()) {
			stack.remove(DataComponents.CUSTOM_DATA);
		}
		stack.remove(DataComponents.CUSTOM_MODEL_DATA);
		stack.remove(DataComponents.RARITY);
	}

	/** Dueño guardado en el amuleto (null si no hay). */
	public static UUID owner(ItemStack stack) {
		CompoundTag info = data(stack);
		return info.hasUUID("Owner") ? info.getUUID("Owner") : null;
	}

	// --- guardar --------------------------------------------------------------------------------------------

	@Override
	public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
		if (!(target instanceof Sniffer sniffer)) {
			return InteractionResult.PASS;
		}
		if (player.level().isClientSide) {
			return isFilled(stack) ? InteractionResult.PASS : InteractionResult.SUCCESS;
		}
		ItemStack held = player.getItemInHand(hand); // el stack real de la mano (el parametro puede ser una copia en creativo)
		SnifferAmulet.Config config = SnifferAmulet.Config.get();
		if (isFilled(held)) {
			message(player, "full");
			return InteractionResult.FAIL;
		}
		if (!sniffer.isAlive() || sniffer.isRemoved()) {
			return InteractionResult.FAIL;
		}
		if (sniffer.isBaby() && !config.allowCaptureBabies) {
			message(player, "no_babies");
			return InteractionResult.FAIL;
		}
		UUID otherOwner = foreignOwner(sniffer, player);
		if (otherOwner != null && !config.allowCaptureOthers) {
			message(player, "not_yours");
			return InteractionResult.FAIL;
		}
		// Nada colgando de la entidad: jinetes fuera, correa soltada (cae como objeto), sin montar a nadie.
		sniffer.ejectPassengers();
		sniffer.stopRiding();
		if (sniffer instanceof Leashable leashable && leashable.isLeashed()) {
			leashable.dropLeash(true, true);
		}
		CompoundTag entityTag = new CompoundTag();
		if (!sniffer.save(entityTag)) {
			message(player, "error");
			return InteractionResult.FAIL;
		}
		ItemStack filled = held.getCount() > 1 ? held.split(1) : held;
		fill(filled, entityTag, sniffer, player);
		if (filled != held && !player.getInventory().add(filled)) {
			player.drop(filled, false);
		}
		sniffer.discard(); // DISCARDED: no suelta su inventario (lo lleva el NBT guardado)
		player.level().playSound(null, sniffer.getX(), sniffer.getY(), sniffer.getZ(), SoundEvents.SNIFFER_HAPPY, SoundSource.NEUTRAL, 1.0F, 1.0F);
		message(player, "captured");
		return InteractionResult.SUCCESS;
	}

	/**
	 * Dueño distinto del jugador si la entidad lo tiene: OwnableEntity (vanilla / mods) o una clave "Owner"/"OwnerUUID" en
	 * su NBT (mods que domestican al sniffer sin la interfaz). null = sin dueño o es el propio jugador.
	 */
	private static UUID foreignOwner(Sniffer sniffer, Player player) {
		UUID owner = null;
		if (sniffer instanceof OwnableEntity ownable) {
			owner = ownable.getOwnerUUID();
		}
		if (owner == null) {
			CompoundTag tag = sniffer.saveWithoutId(new CompoundTag());
			for (String key : new String[] {"Owner", "OwnerUUID", "owner"}) {
				if (tag.hasUUID(key)) {
					owner = tag.getUUID(key);
					break;
				}
			}
		}
		return owner != null && !owner.equals(player.getUUID()) ? owner : null;
	}

	// --- soltar ---------------------------------------------------------------------------------------------

	@Override
	public InteractionResult useOn(UseOnContext context) {
		ItemStack stack = context.getItemInHand();
		Player player = context.getPlayer();
		if (!isFilled(stack) || player == null) {
			return InteractionResult.PASS;
		}
		Level level = context.getLevel();
		if (level.isClientSide) {
			return InteractionResult.SUCCESS;
		}
		SnifferAmulet.Config config = SnifferAmulet.Config.get();
		UUID owner = owner(stack);
		if (config.ownerOnlyRelease && owner != null && !owner.equals(player.getUUID())) {
			message(player, "only_owner", data(stack).getString("OwnerName"));
			return InteractionResult.FAIL;
		}
		ServerLevel serverLevel = (ServerLevel) level;
		CompoundTag entityTag = data(stack).getCompound("Entity").copy();
		Entity entity = EntityType.loadEntityRecursive(entityTag, serverLevel, e -> e);
		if (entity == null) {
			message(player, "error");
			return InteractionResult.FAIL;
		}
		BlockPos clicked = context.getClickedPos();
		BlockPos start = level.getBlockState(clicked).canBeReplaced() ? clicked : clicked.relative(context.getClickedFace());
		Vec3 spot = findFreeSpot(serverLevel, entity, start);
		if (spot == null) {
			message(player, "no_space");
			return InteractionResult.FAIL;
		}
		entity.moveTo(spot.x, spot.y, spot.z, player.getYRot() + 180.0F, 0.0F);
		entity.setDeltaMovement(Vec3.ZERO);
		entity.fallDistance = 0;
		// Si hay una copia con el mismo UUID en el mundo (amuleto duplicado en creativo), la nueva lleva otro UUID.
		if (serverLevel.getEntity(entity.getUUID()) != null) {
			entity.setUUID(UUID.randomUUID());
		}
		if (!serverLevel.addFreshEntity(entity) || entity.isRemoved()) {
			// Otro mod no lo deja aparecer o lo quita al momento (p. ej. Mobs Be Gone en Cobbleverse): se queda en el amuleto.
			SnifferAmulet.LOGGER.warn("Otro mod ha quitado al sniffer soltado en {} ({}); sigue guardado en el amuleto", spot, player.getGameProfile().getName());
			message(player, "blocked");
			return InteractionResult.FAIL;
		}
		empty(stack);
		if (config.cooldownTicks > 0) {
			player.getCooldowns().addCooldown(this, config.cooldownTicks);
		}
		level.playSound(null, spot.x, spot.y, spot.z, SoundEvents.SNIFFER_IDLE, SoundSource.NEUTRAL, 1.0F, 1.0F);
		message(player, "released");
		return InteractionResult.SUCCESS;
	}

	/**
	 * Hueco donde cabe la caja del sniffer sin chocar con bloques sólidos (el agua no cuenta), empezando por {@code start}
	 * y alejándose: primero hacia arriba en la misma columna, luego en anillos alrededor. null si no hay ninguno.
	 */
	static Vec3 findFreeSpot(ServerLevel level, Entity entity, BlockPos start) {
		for (int up = 0; up <= SEARCH_UP; up++) {
			for (int radius = 0; radius <= SEARCH_RADIUS; radius++) {
				for (int dx = -radius; dx <= radius; dx++) {
					for (int dz = -radius; dz <= radius; dz++) {
						if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) {
							continue;
						}
						BlockPos pos = start.offset(dx, up, dz);
						if (!level.isInWorldBounds(pos)) {
							continue;
						}
						Vec3 center = Vec3.atBottomCenterOf(pos);
						AABB box = entity.getDimensions(entity.getPose()).makeBoundingBox(center);
						if (level.noCollision(entity, box)) {
							return center;
						}
					}
				}
			}
		}
		return null;
	}

	// --- tooltip (cliente) ----------------------------------------------------------------------------------

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		if (!isFilled(stack)) {
			tooltip.add(Component.translatable("item.sf_sniffer_amulet.sniffer_amulet.empty").withStyle(ChatFormatting.GRAY));
			return;
		}
		CompoundTag info = data(stack);
		Component name = Component.translatable("entity.minecraft.sniffer");
		if (info.contains("Name") && context.registries() != null) {
			Component custom = Component.Serializer.fromJson(info.getString("Name"), context.registries());
			if (custom != null) {
				name = custom;
			}
		}
		tooltip.add(Component.translatable("item.sf_sniffer_amulet.sniffer_amulet.contains", name).withStyle(ChatFormatting.GOLD));
		tooltip.add(Component.translatable(info.getBoolean("Baby") ? "item.sf_sniffer_amulet.sniffer_amulet.baby"
				: "item.sf_sniffer_amulet.sniffer_amulet.adult").withStyle(ChatFormatting.GRAY));
		tooltip.add(Component.translatable("item.sf_sniffer_amulet.sniffer_amulet.health",
				String.format(java.util.Locale.ROOT, "%.1f", info.getFloat("Health")),
				String.format(java.util.Locale.ROOT, "%.1f", info.getFloat("MaxHealth"))).withStyle(ChatFormatting.RED));
		if (info.contains("OwnerName")) {
			tooltip.add(Component.translatable("item.sf_sniffer_amulet.sniffer_amulet.owner", info.getString("OwnerName")).withStyle(ChatFormatting.DARK_GRAY));
		}
		tooltip.add(Component.translatable("item.sf_sniffer_amulet.sniffer_amulet.release_hint").withStyle(ChatFormatting.DARK_GRAY));
	}

	@Override
	public boolean isFoil(ItemStack stack) {
		return isFilled(stack) || super.isFoil(stack);
	}

	private static void message(Player player, String key, Object... args) {
		if (player instanceof ServerPlayer serverPlayer) {
			serverPlayer.displayClientMessage(Component.translatable("sf_sniffer_amulet.msg." + key, args), true);
		}
	}
}
