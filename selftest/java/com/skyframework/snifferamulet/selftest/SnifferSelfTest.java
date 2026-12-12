package com.skyframework.snifferamulet.selftest;

import com.mojang.authlib.GameProfile;
import com.skyframework.snifferamulet.SnifferAmulet;
import com.skyframework.snifferamulet.SnifferAmuletItem;

import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.sniffer.Sniffer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Autoprueba SOLO de desarrollo (compilada con -Pselftest=true; se lanza con -Dsfsniffer.selftest=true en runServer).
 * Mismo código en Fabric y NeoForge. Escribe "SFSNIFFER SELFTEST n/m" en el log y para el servidor.
 */
public final class SnifferSelfTest {
	/** Datos de la entidad que cambian al moverla de sitio: el resto debe salir idéntico tras guardar y soltar. */
	private static final Set<String> VOLATILE = Set.of("Pos", "Motion", "Rotation", "FallDistance", "OnGround", "Air",
			"PortalCooldown", "Fire");
	private static final List<String> failures = new ArrayList<>();
	private static int passed;
	private static ServerLevel level;
	private static BlockPos base;

	private SnifferSelfTest() {
	}

	public static void run(MinecraftServer server) {
		level = server.overworld();
		base = level.getSharedSpawnPos().atY(level.getMaxBuildHeight() - 40);
		SnifferAmulet.Config config = SnifferAmulet.Config.get();
		test("datosIdenticosConNombreYEnCooldown", () -> identicalData(0));
		test("criaSeGuardaYSigueSiendoCria", () -> baby(16));
		test("criasBloqueadasPorConfig", () -> babiesBlocked(32));
		test("amuletoLlenoNoGuardaOtro", () -> fullCannotCapture(48));
		test("soloElDuenoSuelta", () -> ownerOnly(64));
		test("soltarDentroDeUnSolidoBuscaHueco", () -> insideSolid(80));
		test("soltarEnAgua", () -> water(96));
		test("soltarEnElAire", () -> air(112));
		test("sinSitioNoSuelta", () -> noSpace(128));
		test("cooldownTrasSoltar", () -> cooldown(144));
		test("indestructibleEnElSuelo", () -> indestructible(160));
		test("soltarNuncaPierdeElSniffer", () -> neverLost(176));
		config.allowCaptureBabies = true;
		config.ownerOnlyRelease = true;
		SnifferAmulet.LOGGER.info("SFSNIFFER SELFTEST {}/{} {}", passed, passed + failures.size(), failures.isEmpty() ? "OK" : "FALLOS " + failures);
		server.halt(false);
	}

	private static void test(String name, Runnable body) {
		try {
			body.run();
			passed++;
			SnifferAmulet.LOGGER.info("SFSNIFFER SELFTEST ok   {}", name);
		} catch (Throwable t) {
			failures.add(name);
			SnifferAmulet.LOGGER.error("SFSNIFFER SELFTEST FALLO {}: {}", name, t.toString(), t);
		}
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}

	// --- casos ---------------------------------------------------------------------------------------

	/** Sniffer con nombre, herido, en cooldown de cría y con datos "de otro mod" (etiquetas): sale idéntico. */
	private static void identicalData(int dx) {
		BlockPos floor = platform(dx);
		ServerPlayer player = player("owner");
		Sniffer sniffer = sniffer(floor.above());
		sniffer.setCustomName(Component.literal("Bob"));
		sniffer.setHealth(7.5F);
		sniffer.setAge(6000); // cooldown tras criar
		sniffer.addTag("otro_mod:dato");
		UUID uuid = sniffer.getUUID();
		CompoundTag before = clean(sniffer.saveWithoutId(new CompoundTag()));

		ItemStack amulet = give(player);
		check(capture(player, sniffer) == InteractionResult.SUCCESS, "no se guardo");
		check(sniffer.isRemoved() && level.getEntity(uuid) == null, "el sniffer debe desaparecer del mundo");
		check(SnifferAmuletItem.isFilled(amulet), "el amuleto debe quedar lleno");
		check(release(player, floor) == InteractionResult.SUCCESS, "no se solto");
		check(!SnifferAmuletItem.isFilled(amulet), "el amuleto debe quedar vacio (no se gasta)");
		Sniffer back = (Sniffer) level.getEntity(uuid);
		check(back != null, "debe volver con el mismo UUID");
		CompoundTag after = clean(back.saveWithoutId(new CompoundTag()));
		check(before.equals(after), "datos distintos:\n antes=" + before + "\n despues=" + after);
		check(back.getAge() == 6000 && back.getHealth() == 7.5F && "Bob".equals(back.getCustomName().getString()), "edad/vida/nombre");
		back.discard();
		remove(player);
	}

	private static void baby(int dx) {
		BlockPos floor = platform(dx);
		ServerPlayer player = player("owner");
		Sniffer sniffer = sniffer(floor.above());
		sniffer.setAge(-24000);
		UUID uuid = sniffer.getUUID();
		give(player);
		check(capture(player, sniffer) == InteractionResult.SUCCESS, "no se guardo la cria");
		check(release(player, floor) == InteractionResult.SUCCESS, "no se solto la cria");
		Sniffer back = (Sniffer) level.getEntity(uuid);
		check(back != null && back.isBaby() && back.getAge() == -24000, "debe seguir siendo cria con la misma edad");
		back.discard();
		remove(player);
	}

	private static void babiesBlocked(int dx) {
		SnifferAmulet.Config.get().allowCaptureBabies = false;
		try {
			BlockPos floor = platform(dx);
			ServerPlayer player = player("owner");
			Sniffer sniffer = sniffer(floor.above());
			sniffer.setAge(-24000);
			ItemStack amulet = give(player);
			check(capture(player, sniffer) != InteractionResult.SUCCESS, "con la opcion apagada no se guardan crias");
			check(!sniffer.isRemoved() && !SnifferAmuletItem.isFilled(amulet), "nada debe cambiar");
			sniffer.discard();
			remove(player);
		} finally {
			SnifferAmulet.Config.get().allowCaptureBabies = true;
		}
	}

	private static void fullCannotCapture(int dx) {
		BlockPos floor = platform(dx);
		ServerPlayer player = player("owner");
		Sniffer first = sniffer(floor.above());
		Sniffer second = sniffer(floor.above().east(3));
		give(player);
		check(capture(player, first) == InteractionResult.SUCCESS, "el primero se guarda");
		check(capture(player, second) != InteractionResult.SUCCESS && !second.isRemoved(), "con el amuleto lleno no se guarda otro");
		second.discard();
		remove(player);
	}

	private static void ownerOnly(int dx) {
		BlockPos floor = platform(dx);
		ServerPlayer owner = player("owner");
		ServerPlayer other = player("other");
		Sniffer sniffer = sniffer(floor.above());
		ItemStack amulet = give(owner);
		check(capture(owner, sniffer) == InteractionResult.SUCCESS, "no se guardo");
		owner.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		other.setItemInHand(InteractionHand.MAIN_HAND, amulet);
		check(release(other, floor) != InteractionResult.SUCCESS && SnifferAmuletItem.isFilled(amulet), "otro jugador no puede soltarlo");
		SnifferAmulet.Config.get().ownerOnlyRelease = false;
		check(release(other, floor) == InteractionResult.SUCCESS, "con ownerOnlyRelease=false si puede");
		SnifferAmulet.Config.get().ownerOnlyRelease = true;
		killSniffersNear(floor);
		remove(owner, other);
	}

	/** Se hace clic en un bloque cuya cara da a otro bloque sólido: debe buscar el hueco libre más cercano. */
	private static void insideSolid(int dx) {
		BlockPos floor = platform(dx);
		for (int y = 1; y <= 2; y++) {
			for (int x = -1; x <= 1; x++) {
				for (int z = -1; z <= 1; z++) {
					level.setBlockAndUpdate(floor.offset(x, y, z), Blocks.STONE.defaultBlockState());
				}
			}
		}
		ServerPlayer player = player("owner");
		Sniffer sniffer = sniffer(floor.above(5));
		give(player);
		check(capture(player, sniffer) == InteractionResult.SUCCESS, "no se guardo");
		check(release(player, floor) == InteractionResult.SUCCESS, "debe encontrar sitio cerca");
		Sniffer back = nearestSniffer(floor);
		check(back != null && level.noCollision(back, back.getBoundingBox()), "no debe quedar dentro de un bloque");
		back.discard();
		remove(player);
	}

	private static void water(int dx) {
		BlockPos floor = platform(dx);
		for (int y = 1; y <= 3; y++) {
			for (int x = -2; x <= 2; x++) {
				for (int z = -2; z <= 2; z++) {
					level.setBlockAndUpdate(floor.offset(x, y, z), Blocks.WATER.defaultBlockState());
				}
			}
		}
		ServerPlayer player = player("owner");
		Sniffer sniffer = sniffer(floor.above(8));
		sniffer.setCustomName(Component.literal("Nadador"));
		UUID uuid = sniffer.getUUID();
		give(player);
		check(capture(player, sniffer) == InteractionResult.SUCCESS, "no se guardo");
		check(release(player, floor) == InteractionResult.SUCCESS, "no se solto en el agua");
		Sniffer back = (Sniffer) level.getEntity(uuid);
		// isInWater() solo se actualiza en el tick de la entidad: se mira el fluido del bloque donde ha aparecido.
		check(back != null && level.getFluidState(back.blockPosition()).is(net.minecraft.tags.FluidTags.WATER), "debe aparecer en el agua; esta en "
				+ (back == null ? "-" : back.blockPosition() + " bloque=" + level.getBlockState(back.blockPosition()) + " suelo=" + floor));
		back.tick();
		check(back.isInWater(), "tras un tick el juego tambien lo ve en el agua");
		check("Nadador".equals(back.getCustomName().getString()), "conserva el nombre");
		check(back.getY() < floor.getY() + 2, "debe aparecer en el punto del clic (dentro del agua), y=" + back.getY());
		back.discard();
		remove(player);
	}

	/** Clic en el lateral de un bloque suelto en el aire: el sniffer aparece en el aire junto a él. */
	private static void air(int dx) {
		BlockPos block = spot(dx).offset(0, 10, 0);
		level.setBlockAndUpdate(block, Blocks.STONE.defaultBlockState());
		ServerPlayer player = player("owner");
		Sniffer sniffer = sniffer(platform(dx).above());
		UUID uuid = sniffer.getUUID();
		give(player);
		check(capture(player, sniffer) == InteractionResult.SUCCESS, "no se guardo");
		check(release(player, block, Direction.EAST) == InteractionResult.SUCCESS, "no se solto en el aire");
		Sniffer back = (Sniffer) level.getEntity(uuid);
		check(back != null && back.getY() >= block.getY() && !back.onGround(), "debe aparecer en el aire junto al bloque, y=" + (back == null ? "-" : back.getY()));
		back.discard();
		remove(player);
	}

	private static void noSpace(int dx) {
		BlockPos floor = platform(dx);
		for (int y = 1; y <= 6; y++) {
			for (int x = -5; x <= 5; x++) {
				for (int z = -5; z <= 5; z++) {
					level.setBlockAndUpdate(floor.offset(x, y, z), Blocks.STONE.defaultBlockState());
				}
			}
		}
		ServerPlayer player = player("owner");
		Sniffer sniffer = sniffer(spot(dx).offset(0, 20, 0));
		ItemStack amulet = give(player);
		check(capture(player, sniffer) == InteractionResult.SUCCESS, "no se guardo");
		check(release(player, floor.above()) != InteractionResult.SUCCESS, "sin sitio no debe soltar");
		check(SnifferAmuletItem.isFilled(amulet), "el amuleto debe seguir lleno");
		remove(player);
	}

	private static void cooldown(int dx) {
		BlockPos floor = platform(dx);
		ServerPlayer player = player("owner");
		Sniffer sniffer = sniffer(floor.above());
		ItemStack amulet = give(player);
		check(capture(player, sniffer) == InteractionResult.SUCCESS, "no se guardo");
		check(release(player, floor) == InteractionResult.SUCCESS, "no se solto");
		check(player.getCooldowns().isOnCooldown(amulet.getItem()), "debe quedar en cooldown tras soltar");
		killSniffersNear(floor);
		remove(player);
	}

	/** Amuleto lleno tirado: explosiones, cactus, fuego y lava no lo dañan, no caduca y vuelve si cae al vacío. */
	private static void indestructible(int dx) {
		BlockPos floor = platform(dx);
		ServerPlayer player = player("owner");
		Sniffer sniffer = sniffer(floor.above());
		ItemStack amulet = give(player);
		check(capture(player, sniffer) == InteractionResult.SUCCESS, "no se guardo");
		ItemEntity item = new ItemEntity(level, floor.getX() + 0.5, floor.getY() + 1, floor.getZ() + 0.5, amulet.copy());
		level.addFreshEntity(item);
		var sources = level.damageSources();
		check(!item.hurt(sources.explosion(null, null), 100) && !item.hurt(sources.cactus(), 100)
				&& !item.hurt(sources.lava(), 100) && !item.hurt(sources.inFire(), 100), "no debe aceptar daño");
		check(item.fireImmune(), "debe ser inmune al fuego (flota en la lava)");
		item.tick();
		check(item.getAge() < 0, "no debe caducar (vida infinita)");
		item.setPos(item.getX(), level.getMinBuildHeight() - 100, item.getZ());
		item.checkBelowWorld();
		check(!item.isRemoved() && item.getY() > level.getMinBuildHeight(), "debe volver del vacio, y=" + item.getY());
		check(item.isAlive(), "debe seguir vivo");
		// Vacío: el mismo objeto sin la protección sí se pierde (comprobación de la prueba).
		SnifferAmulet.Config.get().indestructible = false;
		ItemEntity normal = new ItemEntity(level, item.getX(), level.getMinBuildHeight() - 100, item.getZ(), amulet.copy());
		level.addFreshEntity(normal);
		normal.checkBelowWorld();
		check(normal.isRemoved(), "control: sin indestructible el vacio lo borra");
		SnifferAmulet.Config.get().indestructible = true;
		item.discard();
		remove(player);
	}

	// --- ayudas --------------------------------------------------------------------------------------

	private static CompoundTag clean(CompoundTag tag) {
		CompoundTag copy = tag.copy();
		VOLATILE.forEach(copy::remove);
		return copy;
	}

	/**
	 * Parcela de cada prueba en una cuadrícula de 5x5 alrededor del spawn: en 1.21.1 solo los chunks de spawn (radio 2)
	 * siguen cargados con entidades activas sin jugadores cerca; fuera, una entidad recién añadida no se puede buscar.
	 */
	private static BlockPos spot(int dx) {
		int i = dx / 16;
		return base.offset(-24 + (i % 5) * 16, 0, -24 + (i / 5) * 16);
	}

	/** Suelo de piedra de 11x11 (con aire encima) en una franja propia de la prueba. */
	private static BlockPos platform(int dx) {
		BlockPos floor = spot(dx).offset(0, 0, 0);
		for (int x = -5; x <= 5; x++) {
			for (int z = -5; z <= 5; z++) {
				level.setBlockAndUpdate(floor.offset(x, 0, z), Blocks.STONE.defaultBlockState());
				for (int y = 1; y <= 12; y++) {
					level.setBlockAndUpdate(floor.offset(x, y, z), Blocks.AIR.defaultBlockState());
				}
			}
		}
		return floor;
	}

	/** Amuleto lleno con un sniffer que nunca estuvo en el mundo: al soltar, o aparece o sigue en el amuleto. */
	private static void neverLost(int dx) {
		BlockPos floor = platform(dx);
		ServerPlayer player = player("owner");
		ItemStack amulet = give(player);
		Sniffer stored = EntityType.SNIFFER.create(level);
		stored.setCustomName(Component.literal("Guardado"));
		CompoundTag tag = new CompoundTag();
		check(stored.save(tag), "save");
		SnifferAmuletItem.fill(amulet, tag, stored, player);
		InteractionResult result = release(player, floor);
		boolean appeared = level.getEntity(stored.getUUID()) != null;
		SnifferAmulet.LOGGER.info("SFSNIFFER SELFTEST soltarNuncaPierdeElSniffer: result={} aparecio={} lleno={}", result, appeared, SnifferAmuletItem.isFilled(amulet));
		if (result == InteractionResult.SUCCESS) {
			check(appeared && !SnifferAmuletItem.isFilled(amulet), "soltado: debe estar en el mundo y el amuleto vacio");
		} else {
			check(!appeared && SnifferAmuletItem.isFilled(amulet), "no soltado: el amuleto debe seguir lleno");
		}
		killSniffersNear(floor);
	}

	private static Sniffer sniffer(BlockPos pos) {
		Sniffer sniffer = EntityType.SNIFFER.create(level);
		sniffer.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
		level.addFreshEntity(sniffer);
		return sniffer;
	}

	private static Sniffer nearestSniffer(BlockPos pos) {
		return level.getEntitiesOfClass(Sniffer.class, new AABB(pos).inflate(8)).stream().findFirst().orElse(null);
	}

	private static void killSniffersNear(BlockPos pos) {
		level.getEntitiesOfClass(Sniffer.class, new AABB(pos).inflate(8)).forEach(Sniffer::discard);
	}

	private static ItemStack give(ServerPlayer player) {
		ItemStack amulet = new ItemStack(SnifferAmulet.AMULET);
		player.setItemInHand(InteractionHand.MAIN_HAND, amulet);
		player.getCooldowns().removeCooldown(SnifferAmulet.AMULET);
		return player.getMainHandItem();
	}

	private static InteractionResult capture(ServerPlayer player, Sniffer sniffer) {
		InteractionResult result = player.getMainHandItem().interactLivingEntity(player, sniffer, InteractionHand.MAIN_HAND);
		if (result != InteractionResult.SUCCESS) {
			SnifferAmulet.LOGGER.warn("SFSNIFFER SELFTEST diag captura: result={} alive={} removed={} enMundo={} claves={}", result,
					sniffer.isAlive(), sniffer.isRemoved(), level.getEntity(sniffer.getUUID()) != null,
					sniffer.saveWithoutId(new CompoundTag()).getAllKeys());
		}
		return result;
	}

	private static InteractionResult release(ServerPlayer player, BlockPos clicked) {
		return release(player, clicked, Direction.UP);
	}

	private static InteractionResult release(ServerPlayer player, BlockPos clicked, Direction face) {
		player.getCooldowns().removeCooldown(SnifferAmulet.AMULET);
		BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(clicked).relative(face, 0.5), face, clicked, false);
		return player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
	}

	private static ServerPlayer player(String name) {
		MinecraftServer server = level.getServer();
		CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), name), false);
		ServerPlayer player = new ServerPlayer(server, level, cookie.gameProfile(), cookie.clientInformation());
		Connection connection = new Connection(PacketFlow.SERVERBOUND);
		new EmbeddedChannel(connection);
		server.getPlayerList().placeNewPlayer(connection, player, cookie);
		player.setGameMode(GameType.SURVIVAL);
		player.teleportTo(base.getX() + 0.5, base.getY() + 1, base.getZ() - 8.5);
		return player;
	}

	private static void remove(ServerPlayer... players) {
		for (ServerPlayer player : players) {
			level.getServer().getPlayerList().remove(player);
		}
	}
}
