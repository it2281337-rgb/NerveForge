package dev.sv.mixin;

import dev.sv.Sv;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.*;
import net.minecraft.util.RandomSource;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;

@Mixin(ServerLevel.class)
abstract class ServerLevelMixin {
    @Inject(method="tickNonPassenger",at=@At("HEAD"),cancellable=true)
    private void sv$entity(Entity e,CallbackInfo ci){
        if(Sv.blocked(e)){
            if(e.invulnerableTime>0)e.invulnerableTime--;
            e.setOldPosAndRot();
            ci.cancel();
        }
    }
    @Inject(method="tickPassenger",at=@At("HEAD"),cancellable=true)
    private void sv$rider(Entity mount,Entity e,CallbackInfo ci){
        if(!e.isRemoved() && e.getVehicle()==mount && Sv.blocked(e)){
            if(e.invulnerableTime>0)e.invulnerableTime--;
            e.setOldPosAndRot();
            ci.cancel();
        }
    }
    @Inject(method="tickBlock",at=@At("HEAD"),cancellable=true)
    private void sv$block(BlockPos pos,Block block,CallbackInfo ci){
        ServerLevel l=(ServerLevel)(Object)this;
        if(Sv.blocked(l,pos)){l.scheduleTick(pos,block,1);ci.cancel();}
    }
    @Inject(method="tickFluid",at=@At("HEAD"),cancellable=true)
    private void sv$fluid(BlockPos pos,Fluid fluid,CallbackInfo ci){
        ServerLevel l=(ServerLevel)(Object)this;
        if(Sv.blocked(l,pos)){l.scheduleTick(pos,fluid,1);ci.cancel();}
    }
    @WrapWithCondition(method="tickChunk",at=@At(value="INVOKE",
      target="Lnet/minecraft/world/level/block/state/BlockState;randomTick(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/util/RandomSource;)V"))
    private boolean sv$random(BlockState state,ServerLevel l,BlockPos pos,RandomSource random){return !Sv.blocked(l,pos);}
    @WrapWithCondition(method="tickChunk",at=@At(value="INVOKE",
      target="Lnet/minecraft/world/level/material/FluidState;randomTick(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/util/RandomSource;)V"))
    private boolean sv$randomFluid(FluidState state,net.minecraft.world.level.Level l,BlockPos pos,RandomSource random){return !Sv.blocked(l,pos);}
}
