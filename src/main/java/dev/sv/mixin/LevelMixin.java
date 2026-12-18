package dev.sv.mixin;

import dev.sv.Sv;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.TickingBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Level.class)
abstract class LevelMixin {
    @WrapWithCondition(method="tickBlockEntities",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/level/block/entity/TickingBlockEntity;tick()V"))
    private boolean sv$allow(TickingBlockEntity ticker){
        return !Sv.blocked((Level)(Object)this,ticker.getPos());
    }
}