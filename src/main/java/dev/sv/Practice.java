package dev.sv;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

final class Practice {
    static final int TERMINAL=0,STATION=1,DOC=2,ACCEPT=4,CLAIM=5,CHIP=10;
    static final String QUALITY="nf_quality", MOD="nf_mod", TIMER="therapy_wait";
    private BlockPos pos;
    private Villager doc;
    private int mode;
    private boolean readyShown;
    private long revision,expires,monitorUntil;
    long revision(){return revision;}
    private ItemStack held=ItemStack.EMPTY;
    private static final java.util.concurrent.atomic.AtomicLong sequence=new java.util.concurrent.atomic.AtomicLong();
    private net.minecraft.server.level.ServerLevel world;
    record Order(long revision,int operation) implements CustomPacketPayload{
        static final Type<Order> ID=new Type<>(Sv.id("service"));
        public Type<Order> type(){return ID;}
    }
    record Panel(long revision,int mode,int fee,int feedback,int load,int capacity,int stress,int severity,
                 int timer,int fault,int duration,int refund,int rank,int doctorId,int completed,int active,boolean ready,int bounty,int episodes,int residue,int stacks,int penalty,int[] slots) implements CustomPacketPayload{
        static final Type<Panel> ID=new Type<>(Sv.id("panel"));
        public Type<Panel> type(){return ID;}
        Panel(FriendlyByteBuf b){this(b.readLong(),b.readInt(),b.readInt(),b.readInt(),b.readInt(),b.readInt(),
            b.readInt(),b.readInt(),b.readInt(),b.readInt(),b.readInt(),b.readInt(),b.readInt(),b.readInt(),b.readVarInt(),b.readVarInt(),b.readBoolean(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarIntArray(32));}
        void write(FriendlyByteBuf b){
            b.writeLong(revision);
            for(int i:new int[]{mode,fee,feedback,load,capacity,stress,severity,timer,fault,duration,refund,rank,doctorId})b.writeInt(i);
            b.writeVarInt(completed);b.writeVarInt(active);b.writeBoolean(ready);b.writeVarInt(bounty);
            b.writeVarInt(episodes);b.writeVarInt(residue);b.writeVarInt(stacks);b.writeVarInt(penalty);
            b.writeVarIntArray(slots);
        }
    }
    static void register(PayloadRegistrar r){
        r.playToClient(Panel.ID,StreamCodec.ofMember(Panel::write,Panel::new),(m,c)->PracticeScreen.show(m));
        r.playToServer(Order.ID,StreamCodec.of((b,o)->{b.writeLong(o.revision);b.writeInt(o.operation);},
            b->new Order(b.readLong(),b.readInt())),(m,c)->{var p=(ServerPlayer)c.player();Sv.user(p).practice.order(p,m);});
    }
    static CompoundTag tuning(ItemStack item){return item.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();}
    static CompoundTag fitted(Player p,BodySlot slot){
        return Sv.data(p).getCompound("slot_"+slot.id()).getCompound("components").getCompound("minecraft:custom_data");
    }
    static double stimulus(Player p,BodySlot slot){
        CompoundTag tag=fitted(p,slot);
        return (1-.12*Math.clamp(tag.getInt(QUALITY),0,2))*(tag.getInt(MOD)==1?.8:tag.getInt(MOD)==3?.72:1);
    }
    // Passive hardware generates no activation stress. Its filters improve recovery instead.
    static boolean passive(Chrome c){
        return c==Chrome.EYES || c==Chrome.TITANIUM_BONES || c==Chrome.SUBDERMAL_ARMOR;
    }
    static double recovery(Player p){
        double bonus=1;
        for(var slot:PASSIVES){
            if(!passive(Chrome.installed(p,slot)))continue;
            var t=fitted(p,slot);
            bonus+=.06*Math.clamp(t.getInt(QUALITY),0,2)+switch(t.getInt(MOD)){
                case 1->.10;case 3->.14;default->0;
            };
        }
        return bonus;
    }
    private static final BodySlot[] PASSIVES={BodySlot.EYES,BodySlot.SKELETON,BodySlot.SKIN};
    static int reserve(Player p){
        int extra=0;
        for(var slot:BodySlot.values())if(slot.occupied(p) && fitted(p,slot).getInt(MOD)>=2)extra+=3;
        return extra;
    }
    static void tick(ServerPlayer p){
        var d=Sv.data(p);
        if(d.getInt(TIMER)>0)d.putInt(TIMER,d.getInt(TIMER)-1);
        var s=Sv.user(p).practice;
        if(s.revision!=0 && p.serverLevel().getGameTime()%10==0){
            if(!s.valid(p)){s.send(p,14);s.close();return;}
            if(s.mode==DOC && s.readyShown!=d.getBoolean(Contracts.READY))s.send(p,15);
            if(s.mode==DOC && s.monitorUntil>s.world.getGameTime()){
                if(s.monitorUntil-s.world.getGameTime()>575){
                    double height=(s.monitorUntil-s.world.getGameTime()-575)/12.5;
                    s.world.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD,
                        p.getX(),p.getY()+height,p.getZ(),4,.3,.02,.3,0);
                    s.doc.getLookControl().setLookAt(p.getX(),p.getY()+height,p.getZ());
                }
                s.send(p,10);
                if(p.serverLevel().getGameTime()%20==0)s.doc.getLookControl().setLookAt(p,40,40);
            }
        }
    }
    void close(){revision=0;doc=null;world=null;held=ItemStack.EMPTY;}
    private boolean valid(ServerPlayer p){
        if(world!=p.level() || !p.isAlive() || p.isRemoved() || p.isSpectator() || p.isSleeping() ||
           p.isPassenger() || p.containerMenu!=p.inventoryMenu || world.getGameTime()>expires)return false;
        if(mode==DOC)return doc!=null && doc.level()==world && Ripper.doctor(doc) && !doc.isTrading()
            && p.distanceToSqr(doc)<=16 && p.hasLineOfSight(doc);
        return pos!=null && world.hasChunkAt(pos) && p.canInteractWithBlock(pos,0) &&
            world.getBlockState(pos).is(mode==STATION?Ripper.STATION.get():Ripper.TERMINAL.get());
    }
    void open(ServerPlayer p,BlockPos at,Villager v){
        world=p.serverLevel();pos=at==null?null:at.immutable();doc=v;
        mode=v!=null?DOC:world.getBlockState(pos).is(Ripper.STATION.get())?STATION:TERMINAL;
        monitorUntil=0;
        expires=world.getGameTime()+1200;
        if(!valid(p)){close();return;}
        Sv.user(p).menu.close();
        send(p,0);
    }
    static int refund(ServerPlayer p){
        var known=Progress.mask(p);
        int n=0;
        for(var skill:Skill.values())if(skill.owned(known))n+=skill.cost();
        return n;
    }
    private void send(ServerPlayer p,int result){
        if(result!=10 && result!=14 && result!=15)revision=sequence.incrementAndGet();
        readyShown=Sv.data(p).getBoolean(Contracts.READY);
        held=p.getMainHandItem().copy();
        var d=Sv.data(p);
        int load=Chrome.load(p),cap=Chrome.capacity(p),fault=-1;
        int[] slots=new int[BodySlot.values().length];
        for(var s:BodySlot.values()){
            slots[s.ordinal()]=s.kind(p);
            if(Neural.offline(p,s))fault=s.ordinal();
        }
        PacketDistributor.sendToPlayer(p,new Panel(revision,mode,Settings.serviceFee.get(),result,load,cap,
            (int)Math.round(Neural.stress(p)),Neural.stage(load/(double)cap,Neural.stress(p)),d.getInt(TIMER),
            fault,d.getInt(Neural.FAULT),refund(p),doc==null?0:doc.getVillagerData().getLevel(),doc==null?-1:doc.getId(),
            d.getInt(Contracts.COUNT),d.getInt(Contracts.ACTIVE),d.getBoolean(Contracts.READY),Settings.bounty.get(),
            Math.max(0,d.getInt(Neural.EPISODES)),Neural.residue(p),Neural.stacks(p),
            (int)Math.round(100*Settings.episodePenalty.get()*Neural.stacks(p)),slots));
    }
    static Map<Item,Integer> cost(int mode,int op,int fee,int quality){
        var result=new LinkedHashMap<Item,Integer>();
        if(mode==DOC){
            result.put(Items.EMERALD,op==0?Math.max(1,fee/3):op==1?fee:op==2?fee*3:fee*2);
            if(op==1)result.put(Clinic.COOLANT.get(),1);
            if(op==2)result.put(Clinic.PROCESSOR.get(),1);
            if(op==3)result.put(Ripper.ALLOY.get(),2);
        }else if(mode==STATION && op!=3){
            if(op>=CHIP){
                result.put(Clinic.CIRCUIT.get(),1);
                result.put(Ripper.ALLOY.get(),1);
                result.put(op-CHIP>=7?Items.DIAMOND:Items.REDSTONE,2);
            }else{
                result.put(Ripper.ALLOY.get(),op==0?2+quality:2);
                result.put(op==1?Clinic.COOLANT.get():Clinic.PROCESSOR.get(),1);
                if(op==2 || op==0 && quality==1)result.put(Ripper.PRINT.get(),1);
            }
        }
        return result;
    }
    // Debit only plain materials from main inventory. Named gear and offhand stacks are never consumed.
    static boolean pay(Player p,Map<Item,Integer> bill,boolean commit){
        for(var entry:bill.entrySet()){
            int need=entry.getValue();
            for(var stack:p.getInventory().items)if(stack.is(entry.getKey()) && stack.getComponentsPatch().isEmpty()){
                int n=Math.min(need,stack.getCount());
                if(commit)stack.shrink(n);
                if((need-=n)==0)break;
            }
            if(need>0)return false;
        }
        return true;
    }
    void order(ServerPlayer p,Order o){
        if(revision==0 || o.revision!=revision)return;
        if(o.operation==-1){close();return;}
        if(!valid(p)){send(p,14);close();return;}
        if(mode==DOC && (o.operation==ACCEPT || o.operation==CLAIM)){
            if(o.operation==CLAIM ? Contracts.claim(p) : Contracts.accept(p)){
                p.inventoryMenu.broadcastChanges();
                Sv.user(p).menu.sync(p,false,false);
                send(p,o.operation==CLAIM?13:12);
            }else send(p,3);
            return;
        }
        int result=perform(p,o.operation);
        if(result==1 || result==2){
            p.getInventory().setChanged();
            p.inventoryMenu.broadcastChanges();
            if(doc!=null)Ripper.scan(p,doc);
            world.playSound(null,doc==null?pos:doc.blockPosition(),Sv.sounds.get(mode==STATION?"ripper_forge":"ripper_scan").get(),
                SoundSource.BLOCKS,.64f,1);
            Sv.user(p).menu.sync(p,false,false);
        }
        send(p,result);
    }
    private int perform(ServerPlayer p,int op){
        if(mode==TERMINAL)return op==0?2:3;
        if(op<0 || op>3 && (mode!=STATION || op<CHIP || op>=CHIP+Sv.CHIPS.size()))return 3;
        var d=Sv.data(p);
        var item=p.getMainHandItem();
        int q=Math.clamp(tuning(item).getInt(QUALITY),0,2);
        if(mode==STATION && op<CHIP){
            var spec=Chrome.of(item.getItem());
            if(!ItemStack.matches(held,item) || spec==null || spec.load==0 || item.getCount()!=1)return 4;
            if(op==0 && q==2 || (op==1 || op==2) && tuning(item).getInt(MOD)==op)return 5;
        }
        if(mode==DOC){
            if(op==1 && ((Neural.stress(p)<1 && Neural.residue(p)==0) || d.getInt(TIMER)>0))return 6;
            if(op==2 && (refund(p)==0 || Sv.user(p).cycle.running || Berserk.active(p) || Sv.user(p).deck.busy()))return 7;
            if(op==3 && (doc.getVillagerData().getLevel()<4 || Chrome.of(item.getItem())==null ||
                Chrome.of(item.getItem()).load==0 || item.getCount()!=1 || !ItemStack.matches(held,item) || tuning(item).getInt(MOD)==3))return 8;
        }
        if(mode==DOC && op==0 && monitorUntil>world.getGameTime())return 10;
        var bill=cost(mode,op,Settings.serviceFee.get(),q);
        if(!pay(p,bill,false))return 9;
        pay(p,bill,true);
        if(mode==DOC && op==0){monitorUntil=world.getGameTime()+600;return 2;}
        if(mode==DOC && op==1){
            Neural.treat(p);
            d.putInt(TIMER,Settings.serviceCooldown.get());
        }else if(mode==DOC && op==2){
            int points=refund(p);
            Progress.write(d,Set.of());
            Progress.addPoints(p,points);
        }else if(mode==STATION && op>=CHIP){
            p.getInventory().placeItemBackInInventory(Sv.CHIPS.get(op-CHIP).get().getDefaultInstance());
        }else if(mode==STATION && op==3){
            item.shrink(1);
            p.getInventory().placeItemBackInInventory(new ItemStack(Items.COPPER_INGOT));
        }else{
            CustomData.update(DataComponents.CUSTOM_DATA,item,t->t.putInt(op==0?QUALITY:MOD,op==0?q+1:op));
            Ripper.grant(p,"upgrade");
        }
        return 1;
    }
}
