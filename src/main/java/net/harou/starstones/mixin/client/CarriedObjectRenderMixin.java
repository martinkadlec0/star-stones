package net.harou.starstones.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.vertex.PoseStack;

import net.harou.starstones.client.compat.CarryOnClientSupport;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.entity.player.Player;

/**
 * Remembers which player Carry On draws a carried block for (see {@link CarryOnClientSupport}). Skipped when Carry On
 * is not installed.
 */
@Pseudo
@Mixin(targets = "tschipp.carryon.client.render.CarriedObjectRender")
public class CarriedObjectRenderMixin {

	@Inject(method = "drawBlock", at = @At("HEAD"))
	private static void star_stones$startDrawing(Player player, PoseStack poseStack, int light,
		SubmitNodeCollector collector, boolean firstPerson, float partialTicks, CallbackInfo ci) {
		CarryOnClientSupport.setDrawing(player);
	}

	@Inject(method = "drawBlock", at = @At("RETURN"))
	private static void star_stones$stopDrawing(Player player, PoseStack poseStack, int light,
		SubmitNodeCollector collector, boolean firstPerson, float partialTicks, CallbackInfo ci) {
		CarryOnClientSupport.setDrawing(null);
	}

}
