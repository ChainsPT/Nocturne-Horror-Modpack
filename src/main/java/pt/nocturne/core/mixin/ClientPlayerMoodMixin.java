package pt.nocturne.core.mixin;

import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pt.nocturne.core.client.TensionEngine;

@Mixin(LocalPlayer.class)
public class ClientPlayerMoodMixin {
	@Inject(method = "getCurrentMood", at = @At("HEAD"), cancellable = true)
	private void nocturne$injectTensionMood(CallbackInfoReturnable<Float> cir) {
		cir.setReturnValue(TensionEngine.getEffectiveTension());
	}
}
