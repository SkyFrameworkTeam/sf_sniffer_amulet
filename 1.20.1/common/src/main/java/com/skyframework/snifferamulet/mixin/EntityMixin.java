package com.skyframework.snifferamulet.mixin;

import com.skyframework.snifferamulet.AmuletProtection;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Amuleto lleno que cae al vacío: en vez de borrarse, vuelve a un sitio seguro. */
@Mixin(Entity.class)
public abstract class EntityMixin {
	@Inject(method = "onBelowWorld", at = @At("HEAD"), cancellable = true)
	private void sfsa$rescueFromVoid(CallbackInfo ci) {
		if ((Object) this instanceof ItemEntity item && AmuletProtection.isProtected(item)) {
			AmuletProtection.rescue(item);
			ci.cancel();
		}
	}
}
