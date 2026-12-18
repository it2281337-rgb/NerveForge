package dev.sv.mixin;

import com.mojang.authlib.GameProfile;
import dev.sv.RemoteMotion;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.RemotePlayer;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(RemotePlayer.class)
abstract class RemotePlayerMixin extends AbstractClientPlayer implements RemoteMotion {
    protected RemotePlayerMixin(ClientLevel level, GameProfile profile) {
        super(level, profile);
    }

    // Only on skipped simulation ticks. On normal ticks RemotePlayer.aiStep handles this.
    // Positions already reflect the field on the sender. Delaying interpolation again
    // would leave an observer looking at stale coordinates, especially across the edge.
    @Override public void sv$advanceNetworkMotion() {
        yHeadRotO = yHeadRot;
        yBodyRotO = yBodyRot;
        if (lerpSteps > 0) {
            // A teleport can otherwise be retargeted mid-blend by the next movement packet.
            // Finish a large correction now instead of dragging the avatar across the field.
            if (distanceToSqr(lerpX, lerpY, lerpZ) > 64.0) lerpSteps = 1;
            lerpPositionAndRotationStep(lerpSteps, lerpX, lerpY, lerpZ, lerpYRot, lerpXRot);
            --lerpSteps;
        }
        if (lerpHeadSteps > 0) {
            lerpHeadRotationStep(lerpHeadSteps, lerpYHeadRot);
            --lerpHeadSteps;
        }
    }
}
