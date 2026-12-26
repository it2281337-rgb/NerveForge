package dev.sv;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import static dev.sv.OpticsCheck.check;

final class CorpCheck {
    static final BlockPos origin=new BlockPos(25,119,24),pos=origin.offset(5,1,5);
    static void start(ServerPlayer p){
        var l=p.serverLevel();
        var st=new StructurePlaceSettings().setKnownShape(true);
        var manager=l.getStructureManager();
        manager.get(Sv.id("corp/arasaka_servers/hub0")).orElseThrow().placeInWorld(l,origin,origin,st,l.random,2);
        var wing=origin.offset(0,0,11);
        manager.get(Sv.id("corp/arasaka_servers/server0")).orElseThrow().placeInWorld(l,wing,wing,st,l.random,2);
        var sec=(Security)l.getBlockEntity(pos);
        check(sec!=null && sec.site==2,"Arasaka hub");
        sec.raise(2);
        var tag=sec.saveWithoutMetadata(l.registryAccess());
        var copy=new Security(pos,l.getBlockState(pos));
        copy.loadWithComponents(tag,l.registryAccess());
        check(copy.alarm==2,"alarm saved");
        check(!l.getBlockState(pos.south(8)).getValue(net.minecraft.world.level.block.DoorBlock.OPEN),"security door locked");
        p.teleportTo(l,pos.getX()+.5,120,pos.getZ()-2.5,0,0);
        Contracts.accept(p);Contracts.objective(p,1);Contracts.claim(p);
        int pay=p.getInventory().countItem(Items.EMERALD);
        Contracts.accept(p);
        check(Sv.data(p).getInt("contract_active")==2 && pay==p.getInventory().countItem(Items.EMERALD),"single payment");
        check(Network.valid(p,pos,Deck.Program.TRACE) && Network.execute(p,pos,Deck.Program.TRACE)
            && sec.alarm==2 && !sec.off,"read security status");
        check(Network.valid(p,pos,Deck.Program.DISABLE) && Network.execute(p,pos,Deck.Program.DISABLE),"remote disable");
        check(sec.off && sec.alarm==0 && Sv.data(p).getBoolean("contract_ready"),"shutdown participation");
        check(!Network.valid(p,pos,Deck.Program.TRACE) && !Network.execute(p,pos,Deck.Program.TRACE),"offline TRACE rejected");
        check(!Security.hack(p,pos,Deck.Program.DISABLE),"no double disable");
        check(l.getBlockState(pos.south(8)).getValue(net.minecraft.world.level.block.DoorBlock.OPEN),"security door opens");
        for(int i=0;i<6;i++){
            Item gear=new Item[]{Sv.DECK.get(),Sv.BLADES.get(),Sv.BIOMONITOR.get(),Sv.RUNNERS.get(),Sv.EYES.get(),BodySlot.NERVES.item(1)}[i];
            p.setItemInHand(InteractionHand.OFF_HAND,gear.getDefaultInstance());
            var plan=Corporations.plans.get(i).get();var core=Corporations.cores.get(i).get();
            p.setItemInHand(InteractionHand.MAIN_HAND,core.getDefaultInstance());
            core.use(l,p,InteractionHand.MAIN_HAND);
            check(!Practice.tuning(p.getOffhandItem()).contains("nf_series"),"plan required "+i);
            p.setItemInHand(InteractionHand.MAIN_HAND,plan.getDefaultInstance());plan.use(l,p,InteractionHand.MAIN_HAND);
            p.setItemInHand(InteractionHand.MAIN_HAND,core.getDefaultInstance());core.use(l,p,InteractionHand.MAIN_HAND);
            check(Practice.tuning(p.getOffhandItem()).getInt("nf_series")==i+1,"series "+i);
        }
        p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);p.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);
    }
    static void attack(ServerPlayer p){
        var l=p.serverLevel();
        var agents=l.getEntitiesOfClass(Agent.class,p.getBoundingBox().inflate(10));
        var hacker=agents.stream().filter(a->a.kind()==3).findFirst().orElseThrow();
        p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        p.getServer().setDifficulty(net.minecraft.world.Difficulty.NORMAL,true);
        Sv.data(p).put("slot_nerves",BodySlot.NERVES.item(1).getDefaultInstance().save(p.registryAccess()));
        Sv.data(p).remove("cd_self_ice");
        var rival=Agent.TYPES.get(3).get().create(l);
        rival.moveTo(hacker.position());rival.setNoAi(true);l.addFreshEntity(rival);
        check(rival.prepare(p) && !hacker.prepare(p),"single wind-up per target");
        rival.discard();
        check(Sv.user(p).attacker==null,"removed runner releases target");
        hacker.setNoAi(false);hacker.setTarget(p);
        hacker.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).setBaseValue(0);
    }
    static void checkIce(ServerPlayer p){
        check(Sv.user(p).attacker==null,"completed upload releases target");
        check(Sv.data(p).getInt("cd_self_ice")>0 && Sv.data(p).getInt("net_silence")==0,"hostile upload blocked");
    }
    static void spine(ServerPlayer p,int index){
        var level=p.serverLevel();
        if(index==0){
            p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
            level.getEntitiesOfClass(Agent.class,p.getBoundingBox().inflate(20)).forEach(a->a.discard());
            p.teleportTo(level,44,120,26,0,9);
            Sv.data(p).remove("slot_deck");
            Sv.data(p).put("slot_arms",Sv.WIRE.get().getDefaultInstance().save(p.registryAccess()));
        }
        Sv.data(p).put("slot_spine",BodySlot.SPINE.item(Math.min(6,index+1)).getDefaultInstance().save(p.registryAccess()));
        if(index==6)p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST,Items.IRON_CHESTPLATE.getDefaultInstance());
        if(index==7)p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST,Sv.SIGNAL_JACKET.get().getDefaultInstance());
    }
    static void models(ServerPlayer p){
        var l=p.serverLevel();
        for(int x=36;x<54;x++)for(int z=20;z<33;z++)l.setBlock(new BlockPos(x,119,z),Blocks.SMOOTH_STONE.defaultBlockState(),2);
        p.teleportTo(l,44,120,21,0,5);
        for(int i=0;i<4;i++){
            Agent a=Agent.TYPES.get(i).get().create(l);
            a.moveTo(41+2*i,i==2?121:120,27,180,0);
            a.setYRot(180);a.yBodyRot=180;a.setYHeadRot(180);a.yHeadRotO=180;a.yRotO=180;a.yBodyRotO=180;a.setNoAi(true);a.setPersistenceRequired();l.addFreshEntity(a);
        }
    }
}
