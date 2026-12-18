package dev.sv.mixin;

import dev.sv.ArmsClient;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerModel.class)
abstract class CombatPose {
    // At this point the arm bones drive the skin, armor, cuffs and captured echoes together.
    @Inject(method="setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at=@At("TAIL"))
    private void sv$pose(LivingEntity who,float walk,float speed,float age,float yaw,float pitch,CallbackInfo info){
        // PlayerRenderer.renderHand calls setupAnim with zero age on the same model.
        if(age>0 && who instanceof AbstractClientPlayer player)
            ArmsClient.pose(player,(PlayerModel<?>)(Object)this,age);
    }
}
