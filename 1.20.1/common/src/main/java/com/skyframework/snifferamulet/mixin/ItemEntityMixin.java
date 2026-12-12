package com.skyframework.snifferamulet.mixin;

import com.skyframework.snifferamulet.AmuletProtection;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.item.ItemEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Amuleto lleno en el suelo: no recibe daño (cactus, explosiones, fuego), flota en la lava y no caduca. */
@Mixin(ItemEntity.class)
public abstract class ItemEntityMixin {
	@Inject(method = "hurt", at = @At("HEAD"), cancellable = true)
	private void sfsa$noDamage(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
		if (AmuletProtection.isProtected((ItemEntity) (Object) this)) {
			cir.setReturnValue(false);
		}
	}

	@Inject(method = "fireImmune", at = @At("HEAD"), cancellable = true)
	private void sfsa$fireImmune(CallbackInfoReturnable<Boolean> cir) {
		if (AmuletProtection.isProtected((ItemEntity) (Object) this)) {
			cir.setReturnValue(true);
		}
	}

	@Inject(method = "tick", at = @At("HEAD"))
	private void sfsa$keepAlive(CallbackInfo ci) {
		AmuletProtection.tick((ItemEntity) (Object) this);
	}
}
