package dev.sv.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel.ArmPose;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.InteractionHand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Reuse the game's item-use poses and swimming, flying and spin transforms. */
@Mixin(PlayerRenderer.class)
public interface EchoRendererAccess {
    @Invoker("getArmPose")
    static ArmPose sv$arm(AbstractClientPlayer player, InteractionHand hand) {
        throw new AssertionError();
    }

    @Invoker("setupRotations")
    void sv$rotate(AbstractClientPlayer player, PoseStack stack, float age, float yaw, float partial, float scale);

    @Invoker("scale")
    void sv$scale(AbstractClientPlayer player, PoseStack stack, float partial);
}
