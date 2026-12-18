package dev.sv.mixin;

import dev.sv.Sv;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(Minecraft.class)
abstract class InputMixin {
    @Inject(method="startAttack",at=@At("HEAD"),cancellable=true)
    private void sv$attack(CallbackInfoReturnable<Boolean> ci){
        var p=Minecraft.getInstance().player;
        if(p!=null && Sv.blocked(p))ci.setReturnValue(false);
    }
    @Inject(method={"startUseItem","continueAttack"},at=@At("HEAD"),cancellable=true)
    private void sv$use(CallbackInfo ci){
        var p=Minecraft.getInstance().player;
        if(p!=null && Sv.blocked(p))ci.cancel();
    }
}