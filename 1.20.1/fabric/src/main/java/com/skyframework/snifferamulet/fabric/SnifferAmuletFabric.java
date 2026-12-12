package com.skyframework.snifferamulet.fabric;

import com.skyframework.snifferamulet.SelfTestHook;
import com.skyframework.snifferamulet.SnifferAmulet;
import com.skyframework.snifferamulet.SnifferAmuletItem;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;

public class SnifferAmuletFabric implements ModInitializer {
	@Override
	public void onInitialize() {
		SnifferAmulet.Config.load(FabricLoader.getInstance().getConfigDir());
		SnifferAmulet.AMULET = Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(SnifferAmulet.MOD_ID, "sniffer_amulet"),
				new SnifferAmuletItem(new Item.Properties().stacksTo(1)));
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(entries -> entries.accept(SnifferAmulet.AMULET));
		ServerLifecycleEvents.SERVER_STARTING.register(server -> SnifferAmulet.Config.load(FabricLoader.getInstance().getConfigDir()));
		ServerLifecycleEvents.SERVER_STARTED.register(SelfTestHook::onServerStarted);
	}
}
