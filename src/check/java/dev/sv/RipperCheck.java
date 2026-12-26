package dev.sv;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;

final class RipperCheck {
    static BlockPos pos=new BlockPos(25,120,2);
    static Villager doc;
    static void test(boolean b,String id){if(!b)throw new AssertionError(id);System.out.println("SV PASS ripper "+id);}
    static void order(ServerPlayer p,int op){
        var s=Sv.user(p).practice;
        s.order(p,new Practice.Order(s.revision(),op));
    }
    static void visit(ServerPlayer p){
        var l=p.serverLevel();
        var origin=new BlockPos(21,119,4);
        var settings=new net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings()
            .setKnownShape(true).addProcessor(net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor.STRUCTURE_BLOCK);
        var model=l.getStructureManager().get(Sv.id("village/plains/clinic")).orElseThrow();
        test(model.placeInWorld(l,origin,origin,settings,l.random,2),"plains template placed");
        test(Clinic.intact(l,origin.offset(2,1,5)) && l.getBlockState(origin.offset(7,1,3)).is(Ripper.TERMINAL.get())
            && l.getBlockState(origin.offset(7,1,5)).is(Ripper.STATION.get()),"furniture intact");
        test(l.getBlockEntity(origin.offset(7,1,6)) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity chest &&
            chest.getLootTable()!=null && chest.getLootTable().location().equals(Sv.id("chests/clinic")),"clinic chest");
        p.teleportTo(l,25.5,120,-4.5,0,-11);
        l.setDayTime(1000);
        l.setBlock(pos,Blocks.AIR.defaultBlockState(),3);
        doc.moveTo(23.5,120,4.35,180,0);
    }
    static void station(ServerPlayer p){
        var l=p.serverLevel();
        p.teleportTo(l,25.5,120,.5,0,10);
        l.setBlock(pos,Ripper.STATION.get().defaultBlockState(),3);
        var inv=p.getInventory();
        inv.clearContent();inv.selected=0;
        var item=Sv.IMPLANT.get().getDefaultInstance();
        item.set(DataComponents.CUSTOM_NAME,Component.literal("DELTA"));
        CustomData.update(DataComponents.CUSTOM_DATA,item,t->t.putInt("third_party",17));
        inv.setItem(0,item);
        inv.setItem(1,new ItemStack(Ripper.ALLOY.get(),24));
        inv.setItem(2,new ItemStack(Clinic.PROCESSOR.get(),10));
        inv.setItem(3,new ItemStack(Clinic.COOLANT.get(),5));
        inv.setItem(4,new ItemStack(Items.EMERALD,64));
        inv.setItem(5,new ItemStack(Clinic.CIRCUIT.get(),2));
        inv.setItem(6,new ItemStack(Items.REDSTONE,2));
        var s=Sv.user(p).practice;
        s.open(p,pos,null);
        var old=new Practice.Order(s.revision(),0);
        s.order(p,old);s.order(p,old);
        test(inv.countItem(Ripper.ALLOY.get())==22 && Practice.tuning(item).getInt(Practice.QUALITY)==1,"one charge per revision");
        order(p,0);
        test(inv.countItem(Ripper.ALLOY.get())==22,"no blueprint no debit");
        inv.setItem(7,new ItemStack(Ripper.PRINT.get(),2));
        order(p,0);order(p,2);
        test(item.getHoverName().getString().equals("DELTA") && Practice.tuning(item).getInt("third_party")==17 &&
            Practice.tuning(item).getInt(Practice.QUALITY)==2 && Practice.tuning(item).getInt(Practice.MOD)==2,"upgrade components");
        int cap=Chrome.capacity(p);
        var d=Sv.data(p);
        var saved=d.getCompound("slot_spine").copy();
        d.put("slot_spine",item.save(p.registryAccess()));
        test(Chrome.capacity(p)==cap+3 && Math.abs(Practice.stimulus(p,BodySlot.SPINE)-.76)<.001,"installed buffer and tier");
        if(saved.isEmpty())d.remove("slot_spine");else d.put("slot_spine",saved);
        order(p,Practice.CHIP);
        test(inv.countItem(Sv.CHIPS.getFirst().get())==1,"chip output");
        l.setBlock(pos,Blocks.AIR.defaultBlockState(),3);
        order(p,3);
        test(!item.isEmpty(),"broken station blocked");
        l.setBlock(pos,Ripper.STATION.get().defaultBlockState(),3);
        s.open(p,pos,null);
        Ripper.once(p,"clinic",8);
        double xp=Progress.xp(p);
        Ripper.once(p,"clinic",8);
        test(xp==Progress.xp(p),"discovery paid once");
    }
    static void doctor(ServerPlayer p){
        var s=Sv.user(p).practice;
        var l=p.serverLevel();
        l.setBlock(pos,Ripper.TERMINAL.get().defaultBlockState(),3);
        doc=EntityType.VILLAGER.create(l);
        doc.setVillagerData(doc.getVillagerData().setProfession(Ripper.JOB.get()).setLevel(5));
        doc.setNoAi(true);doc.moveTo(26.55,120,2.7,150,0);
        l.addFreshEntity(doc);
        s.open(p,null,doc);
        var d=Sv.data(p);
        d.putInt("cd_second_heart",777);
        d.putDouble(Neural.STRESS,90);
        d.putInt(Neural.EPISODES,4);
        d.putInt(Neural.RESIDUE,Settings.episodeRecovery.get()+1);
        int funds=p.getInventory().countItem(Items.EMERALD);
        int doses=p.getInventory().countItem(Clinic.COOLANT.get());
        order(p,1);order(p,1);
        test(p.getInventory().countItem(Items.EMERALD)==funds-Settings.serviceFee.get()
            && p.getInventory().countItem(Clinic.COOLANT.get())==doses-1,"single therapy payment");
        test(Neural.residue(p)==0 && d.getInt(Neural.EPISODES)==4,"therapy preserves history");
        test(Neural.stress(p)==45 && d.getInt("cd_second_heart")==777 && d.getInt(Practice.TIMER)>0,"therapy isolation");
        order(p,3);
        test(Practice.tuning(p.getMainHandItem()).getInt(Practice.MOD)==3,"expert hybrid");
        int n=Progress.points(p)+Practice.refund(p);
        order(p,2);order(p,2);
        test(Progress.mask(p).isEmpty() && Progress.points(p)==n,"respec once");
        order(p,0);
    }
    static void finishContract(ServerPlayer p){
        var d=Sv.data(p);
        test(d.getInt("contract_active")==1,"accepted via doctor UI");
        Contracts.objective(p,1);
        var s=Sv.user(p).practice;
        var request=new Practice.Order(s.revision(),Practice.CLAIM);
        int before=p.getInventory().countItem(Items.EMERALD);
        s.order(p,request);s.order(p,request);order(p,Practice.CLAIM);
        test(d.getInt("contract_count")==1 && p.getInventory().countItem(Items.EMERALD)==before+Settings.bounty.get(),"one payout despite replay");
    }
    static void terminal(ServerPlayer p){
        Sv.user(p).practice.open(p,pos,null);
        order(p,Practice.ACCEPT);
        test(Sv.data(p).getInt("contract_active")==0,"terminal cannot accept contracts");
    }
    static void recycle(ServerPlayer p){
        var l=p.serverLevel();
        l.setBlock(pos,Ripper.STATION.get().defaultBlockState(),3);
        var s=Sv.user(p).practice;
        s.open(p,pos,null);
        order(p,3);order(p,3);
        test(p.getInventory().countItem(Items.COPPER_INGOT)==1 && p.getInventory().countItem(Sv.IMPLANT.get())==0,"recycle once");
    }
}
