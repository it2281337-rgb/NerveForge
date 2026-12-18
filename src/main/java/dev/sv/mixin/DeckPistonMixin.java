package dev.sv.mixin;

import dev.sv.Deck;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.SignalGetter;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A pulse only changes the input signal. All piston motion and push rules remain vanilla. */
@Mixin(PistonBaseBlock.class)
abstract class DeckPistonMixin extends DirectionalBlock {
    protected DeckPistonMixin(Properties props){super(props);}

    @Inject(method="getNeighborSignal", at=@At("HEAD"), cancellable=true)
    private void sv$signal(SignalGetter level, BlockPos pos, Direction d, CallbackInfoReturnable<Boolean> ci){
        if(level instanceof ServerLevel world){
            Boolean forced=Deck.signal(world,pos);
            if(forced!=null)ci.setReturnValue(forced);
        }
    }

    // Scheduled block ticks survive unloading and world saves, including a restart during a pulse.
    @Override protected void tick(BlockState state,ServerLevel world,BlockPos pos,RandomSource random){
        super.tick(state,world,pos,random);
        world.neighborChanged(pos,state.getBlock(),pos);
    }
}