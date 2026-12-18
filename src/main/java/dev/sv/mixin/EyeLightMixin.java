package dev.sv.mixin;

import dev.sv.EyeClient;
import net.minecraft.client.renderer.LightTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

// The merged night-vision / conduit power is local 9 in 1.21.1.
// Blend with the original power instead of assigning potion effects to the player.
@Mixin(LightTexture.class)
abstract class EyeLightMixin {
    @ModifyVariable(method="updateLightTexture", at=@At("LOAD"), index=9)
    private float sv$night(float vanilla) {
        return Math.max(vanilla,EyeClient.nightPower);
    }
}