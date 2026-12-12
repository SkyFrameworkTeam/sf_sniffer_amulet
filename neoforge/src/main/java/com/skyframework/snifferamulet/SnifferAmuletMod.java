package com.skyframework.snifferamulet;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

@Mod(SnifferAmulet.MOD_ID)
public class SnifferAmuletMod {
	public SnifferAmuletMod(IEventBus modBus) {
		SnifferAmulet.Config.load(FMLPaths.CONFIGDIR.get());
		modBus.addListener((RegisterEvent event) -> event.register(Registries.ITEM, helper -> {
			SnifferAmulet.AMULET = new SnifferAmuletItem(new Item.Properties().stacksTo(1));
			helper.register(ResourceLocation.fromNamespaceAndPath(SnifferAmulet.MOD_ID, "sniffer_amulet"), SnifferAmulet.AMULET);
		}));
		modBus.addListener((BuildCreativeModeTabContentsEvent event) -> {
			if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
				event.accept(SnifferAmulet.AMULET);
			}
		});
		NeoForge.EVENT_BUS.addListener((ServerStartingEvent event) -> SnifferAmulet.Config.load(FMLPaths.CONFIGDIR.get()));
		NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStartedEvent event) -> SelfTestHook.onServerStarted(event.getServer()));
	}
}
