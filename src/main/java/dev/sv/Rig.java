package dev.sv;

import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;

/** The player owns the chip rack. Changing hardware only changes the number of powered sockets. */
enum Rig {
    RELAY(10,100,7,100), RAVEN(13,90,9,110), TETRA(12,82,8,75),
    NETWATCH(15,110,10,120), ARASAKA(11,135,8,90);
    final int ram,regen,slots,delay;
    Rig(int ram,int regen,int slots,int delay){
        this.ram=ram;
        this.regen=regen;
        this.slots=slots;
        this.delay=delay;
    }
    static Rig of(int kind){return values()[Math.clamp(kind-1,0,4)];}
    static Rig of(ServerPlayer p){return of(BodySlot.DECK.kind(p));}
    int capacity(Set<String> skills){return ram+(Skill.RAM.owned(skills)?4:0);}
    int ticks(Deck.Program pr,Set<String> skills){return Math.max(1,pr.delay(skills)*delay/100);}
    int range(Deck.Program pr,boolean optics,EyeStats eyes){
        int base=optics?Math.min(pr.range,eyes.range()):Tuning.LOCAL_RANGE;
        return base+(this==NETWATCH && pr.block()?10:0);
    }
    static final int WIRE=10, BASE=10000;
    static final String ROUTE="wire_route";
    static boolean routable(ServerPlayer p,int code){
        return code>=0 && code<Deck.ALL.length && !Deck.ALL[code].block()
            && (program(p,WIRE)==code || powered(p,code));
    }
    static int route(ServerPlayer p){
        var d=Sv.data(p);
        if(d.contains(ROUTE) && routable(p,d.getInt(ROUTE)))return d.getInt(ROUTE);
        return program(p,WIRE);
    }
    static String key(int slot){return "socket"+slot;}
    static CompoundTag rack(ServerPlayer p){
        var data=Sv.data(p);
        if(!data.contains("chips") && BodySlot.DECK.occupied(p)){
            var rack=new CompoundTag();
            // One starter set for old saves and first-time users, never awarded twice.
            for(int i=0;i<7;i++)rack.put(key(i),Sv.CHIPS.get(i).get().getDefaultInstance().save(p.registryAccess()));
            data.put("chips",rack);
        }
        return data.getCompound("chips");
    }
    static int program(ServerPlayer p,int slot){
        String id=rack(p).getCompound(key(slot)).getString("id");
        for(var pr:Deck.ALL)if(pr.chip.equals(id))return pr.ordinal();
        return -1;
    }
    static boolean powered(ServerPlayer p,int code){
        int count=of(p).slots;
        for(int i=0;i<count;i++)if(program(p,i)==code)return true;
        return false;
    }
    static void snapshot(ServerPlayer p,Map<String,Integer> out,boolean viewing){
        if(!BodySlot.DECK.occupied(p))return;
        for(int i=0;i<=WIRE;i++)out.put(key(i),program(p,i));
        out.put(ROUTE,route(p));
        if(viewing)for(var pr:Deck.ALL)if(p.getInventory().countItem(Sv.CHIPS.get(pr.ordinal()).get())>0)out.put(pr.chip,1);
    }
    // 0..16 install, 17 remove, 18..28 exchange two sockets
    static boolean edit(ServerPlayer p,int op){
        int slot=op/32,choice=op%32;
        if(!BodySlot.DECK.occupied(p)||slot<0||slot>WIRE||Sv.user(p).deck.busy())return false;
        int count=of(p).slots;
        var rack=rack(p);
        var inv=p.getInventory();
        int old=program(p,slot);
        if(choice>=18){
            int other=choice-18;
            if(other>WIRE || other==slot || old<0 || (other>=count && other!=WIRE))return false;
            if(other==WIRE && Deck.ALL[old].block())return false;
            if(slot==WIRE && program(p,other)>=0 && Deck.ALL[program(p,other)].block())return false;
            var first=rack.getCompound(key(slot));
            var second=rack.get(key(other));
            if(second==null)rack.remove(key(slot));else rack.put(key(slot),second);
            rack.put(key(other),first);
        }else{
            int index=inv.getFreeSlot();
            if(choice==17){
                if(old<0 || index<0)return false;
            }else{
                if(slot>=count && slot!=WIRE || old==choice)return false;
                if(slot==WIRE && Deck.ALL[choice].block())return false;
                index=-1;
                for(int i=0;i<inv.items.size();i++){
                    var stack=inv.getItem(i);
                    if(stack.is(Sv.CHIPS.get(choice).get()) && stack.getCount()==1){index=i;break;}
                }
                if(index<0)return false;
            }
            var prev=ItemStack.parseOptional(p.registryAccess(),rack.getCompound(key(slot)));
            if(rack.contains(key(slot)) && prev.isEmpty())return false;
            if(choice==17)rack.remove(key(slot));
            else rack.put(key(slot),inv.getItem(index).save(p.registryAccess()));
            inv.setItem(index,prev);
            inv.setChanged();
            p.inventoryMenu.broadcastChanges();
        }
        return true;
    }
}
