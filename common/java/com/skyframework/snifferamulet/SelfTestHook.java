package com.skyframework.snifferamulet;

import net.minecraft.server.MinecraftServer;

/**
 * Solo desarrollo: con -Dsfsniffer.selftest=true y un jar compilado con -Pselftest=true, lanza la autoprueba al arrancar
 * el servidor. En un jar normal la clase de la prueba no existe y esto no hace nada.
 */
public final class SelfTestHook {
	private SelfTestHook() {
	}

	public static void onServerStarted(MinecraftServer server) {
		if (!Boolean.getBoolean("sfsniffer.selftest")) {
			return;
		}
		try {
			Class.forName("com.skyframework.snifferamulet.selftest.SnifferSelfTest").getMethod("run", MinecraftServer.class).invoke(null, server);
		} catch (ReflectiveOperationException e) {
			SnifferAmulet.LOGGER.warn("Autoprueba pedida pero no incluida en este jar (compilar con -Pselftest=true)", e);
		}
	}
}
