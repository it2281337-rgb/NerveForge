package dev.sv;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.nbt.CompoundTag;

final class CombatCheck {
    private static void test(boolean condition,String name) {
        if(!condition)throw new AssertionError(name);
        System.out.println("SV PASS "+name);
    }
    static void run(ServerPlayer p){
        var old=Sv.data(p).copy();
        var original=p.getMainHandItem();
        var level=p.serverLevel();
        var mob=new Husk(EntityType.HUSK,level);
        float pitch=p.getXRot();
        try{
            p.setXRot(0);
            p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
            p.getPersistentData().put(Sv.DATA,new CompoundTag());
            var tag=Sv.data(p);
            tag.put("slot_arms",Sv.GORILLA_ARMS.get().getDefaultInstance().save(p.registryAccess()));
            tag.put("slot_berserk",Sv.BERSERK.get().getDefaultInstance().save(p.registryAccess()));
            var a=new Arms();
            a.handle(p,Arms.TOGGLE);
            test(a.kind==3,"gorilla deployed");
            for(int i=0;i<8;i++)a.tick(p);
            var position=p.position().add(p.getLookAngle().scale(1.7));
            mob.moveTo(position.x,position.y,position.z,0,0);
            mob.setNoAi(true);
            level.addFreshEntity(mob);
            a.handle(p,Arms.HIT);
            test(mob.getHealth()==mob.getMaxHealth(),"reject release without charging");
            a.handle(p,Arms.CHARGE);
            for(int i=0;i<Arms.required(p);i++)a.tick(p);
            a.handle(p,Arms.HIT);
            test(mob.getHealth()<mob.getMaxHealth()-8 && mob.getDeltaMovement().horizontalDistance()>.3,"charged punch damage and knockback");
            tag.put("slot_deck",Sv.DECK.get().getDefaultInstance().save(p.registryAccess()));
            Berserk.activate(p);
            test(!Berserk.active(p),"conflicting OS rejected");
            tag.remove("slot_deck");
            Sv.toggle(p);
            test(Berserk.active(p),"Berserk activated via G");
            tag.putInt(Berserk.ACTIVE,1);
            a.tick(p);
            Sv.toggle(p);
            test(tag.getInt(Berserk.REST)==CombatConfig.rest.get() && !Berserk.active(p),"Berserk recovery cannot be skipped");
        }finally{
            mob.discard();
            p.setXRot(pitch);
            p.setItemInHand(InteractionHand.MAIN_HAND,original);
            p.getPersistentData().put(Sv.DATA,old);
            Sv.user(p).arms.update(p);
        }
    }
}
