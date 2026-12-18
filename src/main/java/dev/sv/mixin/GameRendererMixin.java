package dev.sv.mixin;

import dev.sv.Visual;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
    @Inject(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/LevelRenderer;doEntityOutline()V",
            shift = At.Shift.AFTER), require = 0)
    private void sv$filterWorld(DeltaTracker delta, boolean level, CallbackInfo ci) {
        Visual.filter(delta);
    }

    @Inject(method = {"close", "reloadShaders"}, at = @At("HEAD"))
    private void sv$dispose(CallbackInfo ci) {
        Visual.dispose();
    }
}
