package dev.sv;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;

final class CapacityShard extends Item {
    CapacityShard(Properties props){super(props);}
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
        ItemStack stack=player.getItemInHand(hand);
        if(player instanceof ServerPlayer p){
            var data=Sv.data(p);
            int n=Math.max(0,data.getInt("shards"));
            if(n>=10){
                p.displayClientMessage(Component.translatable("edge.max"),true);
                return InteractionResultHolder.fail(stack);
            }
            data.putInt("shards",n+1);
            if(!p.isCreative())stack.shrink(1);
            Sv.user(p).menu.sync(p,false,false);
            p.displayClientMessage(Component.translatable("edge.add",Chrome.capacity(p)),true);
        }
        return InteractionResultHolder.sidedSuccess(stack,level.isClientSide);
    }
}
