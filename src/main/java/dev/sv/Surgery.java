package dev.sv;

import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/** A clinic session exists only for a server-confirmed interaction with a live block. */
final class Surgery {
    static final int INSTALL=-1, REMOVE=-2, SWAP=-3, CLOSE=-4, VIEW=-5;
    static final int EYE_INSTALL=-6, EYE_REMOVE=-7, EYE_SWAP=-8;
    static int operation(BodySlot slot,int kind,int action){
        return -100-slot.ordinal()*256-kind*4+action;
    }
    private static final AtomicLong ids=new AtomicLong();
    private BlockPos couch;
    private long revision,openedAt;
    private boolean viewing;
    private Net.Profile last;

    private static boolean canReach(ServerPlayer p, BlockPos pos) {
        return p.isAlive() && !p.isRemoved() && !p.isSpectator() && p.containerMenu==p.inventoryMenu
            && pos!=null && p.canInteractWithBlock(pos,0) && p.serverLevel().hasChunkAt(pos)
            && p.serverLevel().getBlockState(pos).is(Clinic.COUCH.get()) && Clinic.intact(p.serverLevel(),pos);
    }
    static void open(ServerPlayer p,BlockPos pos){
        if(!canReach(p,pos))return;
        var u=Sv.user(p);
        u.menu.begin(p,pos.immutable());
    }
    private void begin(ServerPlayer p,BlockPos pos) {
        Sv.user(p).practice.close();
        viewing=true;
        couch=pos;
        revision=openedAt=ids.incrementAndGet();
        sync(p,true,false);
    }
    boolean viewing(){return viewing;}
    void close(){
        viewing=false;
        couch=null;
        revision=0;
        last=null;
    }
    static void handle(ServerPlayer p,Net.Action request){
        if(!p.isAlive() || p.isRemoved())return;
        var u=Sv.user(p);
        var menu=u.menu;
        int op=request.operation();
        if(op==VIEW){
            if(p.containerMenu==p.inventoryMenu)menu.begin(p,null);
            return;
        }
        if(!menu.viewing)return;
        // A close can arrive before the client receives an operation's new revision.
        // Accept it only within the session in which that revision was issued.
        if(op==CLOSE){
            if(request.revision()>=menu.openedAt && request.revision()<=menu.revision)menu.close();
            return;
        }
        if(request.revision()!=menu.revision)return;
        if(!canReach(p,menu.couch) || p.isSleeping() || p.isPassenger()){
            menu.couch=null;
            menu.sync(p,false,false);
            return;
        }
        if(Sv.jammed(p) || u.cycle.running || u.cycle.lock>0)return;
        boolean changed=false;
        if(op>=Rig.BASE)changed=Rig.edit(p,op-Rig.BASE);
        else if(op>=0 && op<Skill.values().length){
            Skill skill=Skill.values()[op];
            changed=(skill.slot()==BodySlot.SPINE || skill.slot()==BodySlot.DECK?skill.slot().kind(p)>0:skill.slot().kind(p)==skill.kind()) && Progress.buy(p,skill);
        } else if(op==EYE_INSTALL || op==EYE_REMOVE || op==EYE_SWAP){
            changed=BodySlot.EYES.change(p,op==EYE_INSTALL?INSTALL:op==EYE_REMOVE?REMOVE:SWAP);
            if(changed && op==EYE_REMOVE)u.scanning=false;
        } else if(op==INSTALL || op==REMOVE || op==SWAP){
            changed=BodySlot.SPINE.change(p,op);
            if(changed && op==REMOVE)u.cycle.recovery=0;
        } else if(op<=-100 && op>-100-BodySlot.values().length*256){
            int code=-op-100;
            var slot=BodySlot.values()[code/256];
            if(slot==BodySlot.EYES || slot==BodySlot.EDGE)return;
            int k=(code%256)/4;
            op=-(code%4);
            if(slot==BodySlot.DECK && u.deck.busy())return;
            changed=slot.change(p,op,k);
        }
        if(!changed){
            PacketDistributor.sendToPlayer(p,new Net.Notice((op==REMOVE || op==EYE_REMOVE)?"sv.space":"sv.denied"));
            return;
        }
        // A successful operation consumes its revision, including identical swaps.
        menu.revision=ids.incrementAndGet();
        menu.sync(p,false,true);
        Ripper.awardBuild(p);
        var pos=menu.couch;
        var level=p.serverLevel();
        level.playSound(null,pos,op>=0?Sv.sounds.get("unlock").get():Clinic.INSTALL.get(),SoundSource.BLOCKS,.84f,1f);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK,pos.getX()+.5,pos.getY()+1.1,pos.getZ()+.5,18,.28,.18,.28,.04);
    }
    void sync(ServerPlayer p,boolean open,boolean operated){
        if(couch!=null && !canReach(p,couch))couch=null;
        java.util.Set<String> mask=Progress.mask(p);
        var state=new Net.Profile(Progress.level(p),Progress.points(p),mask,Progress.xp(p),Progress.need(p),
            Sv.equipped(p),BodySlot.EYES.occupied(p),viewing?BodySlot.EYES.count(p):0,
            BodySlot.DECK.occupied(p),BodySlot.ARMS.kind(p),BodySlot.LEGS.kind(p),
            Sv.data(p).getInt("jam"),BodySlot.stock(p,viewing),
            couch!=null,viewing?BodySlot.SPINE.count(p):0,Stats.of(mask),revision,open,operated);
        if(open || operated || !state.equals(last) || (state.installed() && p.getServer().getTickCount()%40==0))PacketDistributor.sendToPlayer(p,state);
        last=state;
    }
    // A legacy chest item is returned intact. It never grants powers in an armor slot.
    static void migrate(ServerPlayer p){
        Progress.read(Sv.data(p));
        BodySlot.migrateLegs(p);
        ItemStack previous=p.getItemBySlot(EquipmentSlot.CHEST);
        if(!previous.is(Sv.IMPLANT.get()))return;
        int free=p.getInventory().getFreeSlot();
        if(free<0){
            p.displayClientMessage(Component.translatable("sv.legacy_full"),false);
            return;
        }
        p.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);
        p.getInventory().setItem(free,previous);
        p.displayClientMessage(Component.translatable("sv.migrated"),false);
    }
}
