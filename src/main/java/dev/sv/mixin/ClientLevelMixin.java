package dev.sv.mixin;

import dev.sv.Sv;
import dev.sv.RemoteMotion;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;


@Mixin(ClientLevel.class)
abstract class ClientLevelMixin {
    @Inject(method="tickNonPassenger",at=@At("HEAD"),cancellable=true)
    private void sv$entity(Entity e,CallbackInfo ci){
        if(Sv.blocked(e)){
            e.setOldPosAndRot();
            if(e instanceof RemoteMotion remote)remote.sv$advanceNetworkMotion();
            ci.cancel();
        }
    }
    @Inject(method="tickPassenger",at=@At("HEAD"),cancellable=true)
    private void sv$rider(Entity mount,Entity e,CallbackInfo ci){
        if(!e.isRemoved() && e.getVehicle()==mount && Sv.blocked(e)){
            e.setOldPosAndRot();
            if(e instanceof RemoteMotion remote)remote.sv$advanceNetworkMotion();
            ci.cancel();
        }
    }

}
