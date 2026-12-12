package com.skyframework.snifferamulet.forge;

import com.skyframework.snifferamulet.SelfTestHook;
import com.skyframework.snifferamulet.SnifferAmulet;
import com.skyframework.snifferamulet.SnifferAmuletItem;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.RegisterEvent;

@Mod(SnifferAmulet.MOD_ID)
public class SnifferAmuletForge {
	public SnifferAmuletForge(FMLJavaModLoadingContext context) {
		IEventBus modBus = context.getModEventBus();
		SnifferAmulet.Config.load(FMLPaths.CONFIGDIR.get());
		modBus.addListener((RegisterEvent event) -> event.register(Registries.ITEM, helper -> {
			SnifferAmulet.AMULET = new SnifferAmuletItem(new Item.Properties().stacksTo(1));
			helper.register(new ResourceLocation(SnifferAmulet.MOD_ID, "sniffer_amulet"), SnifferAmulet.AMULET);
		}));
		modBus.addListener((BuildCreativeModeTabContentsEvent event) -> {
			if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
				event.accept(SnifferAmulet.AMULET);
			}
		});
		MinecraftForge.EVENT_BUS.addListener((ServerStartingEvent event) -> SnifferAmulet.Config.load(FMLPaths.CONFIGDIR.get()));
		MinecraftForge.EVENT_BUS.addListener((ServerStartedEvent event) -> SelfTestHook.onServerStarted(event.getServer()));
	}
}
