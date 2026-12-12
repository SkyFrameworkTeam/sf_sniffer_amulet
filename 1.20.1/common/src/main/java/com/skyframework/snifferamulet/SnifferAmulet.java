package com.skyframework.snifferamulet;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;

import net.minecraft.world.item.Item;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Común a Fabric y Forge (1.20.1). El objeto lo registra la clase de entrada de cada loader. */
public final class SnifferAmulet {
	public static final String MOD_ID = "sf_sniffer_amulet";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public static Item AMULET;

	private SnifferAmulet() {
	}

	/** config/sf_sniffer_amulet.json — claves "//..." son comentarios. La receta se cambia por datapack. */
	public static final class Config {
		private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
		private static Config instance = new Config();

		/** Solo el dueño (quien lo guardó) puede soltar al sniffer. */
		public boolean ownerOnlyRelease = true;
		/** El amuleto lleno no se destruye (fuego, lava, cactus, explosiones), no desaparece en el suelo ni en el vacío. */
		public boolean indestructible = true;
		/** Permite guardar sniffers que tienen otro dueño (mods que los domestican, p. ej. Sniffer Overhaul). */
		public boolean allowCaptureOthers = false;
		/** Permite guardar crías. */
		public boolean allowCaptureBabies = true;
		/** Ticks de espera tras soltar antes de volver a usar el amuleto (20 = 1 s). */
		public int cooldownTicks = 40;

		public static Config get() {
			return instance;
		}

		public static void load(Path configDir) {
			Path file = configDir.resolve(MOD_ID + ".json");
			JsonObject root = null;
			if (Files.exists(file)) {
				try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
					root = GSON.fromJson(reader, JsonObject.class);
				} catch (IOException | RuntimeException e) {
					LOGGER.error("No se pudo leer {}, valores por defecto", file, e);
				}
			}
			Config loaded = root == null ? null : GSON.fromJson(root, Config.class);
			instance = loaded != null ? loaded : new Config();
			instance.cooldownTicks = Math.max(0, instance.cooldownTicks);
			JsonObject out = new JsonObject();
			out.addProperty("//ownerOnlyRelease", "true = solo quien guardó al sniffer puede soltarlo.");
			out.addProperty("ownerOnlyRelease", instance.ownerOnlyRelease);
			out.addProperty("//indestructible", "true = el amuleto lleno no se destruye (fuego, lava, cactus, explosiones), no desaparece al estar en el suelo y vuelve si cae al vacío.");
			out.addProperty("indestructible", instance.indestructible);
			out.addProperty("//allowCaptureOthers", "true = se pueden guardar sniffers con otro dueño (mods que los domestican).");
			out.addProperty("allowCaptureOthers", instance.allowCaptureOthers);
			out.addProperty("//allowCaptureBabies", "true = se pueden guardar crías.");
			out.addProperty("allowCaptureBabies", instance.allowCaptureBabies);
			out.addProperty("//cooldownTicks", "Espera tras soltar al sniffer (20 = 1 segundo).");
			out.addProperty("cooldownTicks", instance.cooldownTicks);
			out.addProperty("//recipe", "La receta está en data/sf_sniffer_amulet/recipe/sniffer_amulet.json: se cambia o se quita con un datapack.");
			try {
				Files.createDirectories(configDir);
				Files.writeString(file, GSON.toJson(out), StandardCharsets.UTF_8);
			} catch (IOException e) {
				LOGGER.error("No se pudo escribir {}", file, e);
			}
		}
	}
}
