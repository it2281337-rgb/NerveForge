package dev.sv.mixin;

import dev.sv.Sv;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;

@Mixin(ServerGamePacketListenerImpl.class)
abstract class ConnectionMixin {
    @Shadow public ServerPlayer player;
    @Shadow private boolean clientIsFloating;
    @Shadow private boolean clientVehicleIsFloating;

    // A suspended jump must not accumulate real-time floating ticks.
    @Inject(method="tick",at=@At("HEAD"))
    private void sv$held(org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci){
        if(Sv.blocked(player)){
            clientIsFloating=false;
            clientVehicleIsFloating=false;
        }
    }

    @WrapWithCondition(method="tick",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerPlayer;doTick()V"))
    private boolean sv$simulate(ServerPlayer p){return !Sv.blocked(p);}
}