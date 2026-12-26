package dev.sv;

import java.util.List;
import java.util.function.Supplier;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;

/** Persistent keys are independent of protocol ordering. Kind zero always means empty. */
enum BodySlot {
    SPINE("spine",Sv.IMPLANT,Sv.DYNALAR,Sv.ZETATECH,Sv.QIANT,Sv.FALCON,Sv.APOGEE), EYES("eyes",Sv.EYES), DECK("deck",Sv.DECK,Sv.RAVEN,Sv.TETRA,Sv.WATCH,Sv.ARASAKA),
    ARMS("arms",Sv.BLADES,Sv.WIRE,Sv.GORILLA_ARMS), LEGS("legs",Sv.SPRINGS,Sv.RUNNERS),
    BERSERK("berserk",Sv.BERSERK), BLOOD("blood",Sv.BIOMONITOR,Sv.SECOND_HEART),
    SKIN("skin",Sv.SUBDERMAL_ARMOR,Sv.OPTICAL_CAMO), SKELETON("skeleton",Sv.TITANIUM_BONES),
    NERVES("nerves",Sv.SELF_ICE,Sv.KERENZIKOV), EDGE("edge");

    private final String key;
    private final List<Supplier<? extends Item>> items;
    @SafeVarargs BodySlot(String id,Supplier<? extends Item>... variants) {
        key="slot_"+id;
        items=List.of(variants);
    }
    boolean occupied(Player p){return Sv.data(p).contains(key,Tag.TAG_COMPOUND);}
    int size(){return items.size();}
    Item item(int kind){return items.get(kind-1).get();}
    int kind(Player p){
        if(!occupied(p))return 0;
        if(size()==1)return 1;
        String id=Sv.data(p).getCompound(key).getString("id");
        if(this==LEGS && id.equals("sandevistan:dampers"))return 1;
        return VariantIndex.IDS.get(this).getOrDefault(id,0);
    }
    // Resolve only after deferred registrations finish. Never retain player data here.
    private static final class VariantIndex {
        static final java.util.EnumMap<BodySlot,java.util.Map<String,Integer>> IDS=new java.util.EnumMap<>(BodySlot.class);
        static {
            for(var slot:BodySlot.values()){
                var byId=new java.util.HashMap<String,Integer>();
                for(int i=1;i<=slot.size();i++)byId.put(slot.variant(i),i);
                IDS.put(slot,java.util.Map.copyOf(byId));
            }
        }
    }
    private boolean accepts(ItemStack stack,int k){return k>0 && k<=size() && (stack.is(item(k)) || this==LEGS && k==1 && stack.is(Sv.DAMPERS.get())) && stack.getCount()==1;}
    int count(ServerPlayer p){return count(p,1);}
    int count(ServerPlayer p,int k){
        int n=0;
        for(var stack:p.getInventory().items)if(accepts(stack,k))n++;
        return n;
    }
    boolean os(){return this==SPINE || this==DECK || this==BERSERK;}
    String id(){return key.substring(5);}
    String variant(int kind){return net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item(kind)).toString();}
    static java.util.Map<String,Integer> stock(ServerPlayer p,boolean viewing){
        var result=new java.util.HashMap<String,Integer>();
        for(var slot:values()){
            int k=slot.kind(p);
            if(k!=0)result.put(slot.key,k);
            if(viewing && k!=0 && Practice.fitted(p,slot).getInt(Practice.MOD)>=2)
                result.put("buffer."+slot.id(),3);
            if(viewing)for(int i=1;i<=slot.size();i++){
                int count=0;
                for(var item:p.getInventory().items)if(slot.accepts(item,i)){
                    if(count++==0 && Practice.tuning(item).getInt(Practice.MOD)>=2)
                        result.put("buffer."+slot.variant(i),3);
                }
                if(count>0)result.put(slot.variant(i),count);
            }
        }
        if(Corporations.fitted(p,EYES,4))result.put("kiroshi",1);
        if(viewing){
            var b=Chrome.breakdown(p);
            result.put("base",b.base());result.put("levelBonus",b.level());
            result.put("shards",b.shards());result.put("training",b.training());result.put("modules",b.modules());
            for(int delta=-3;delta<=3;delta+=3)
                result.put("bonus."+delta,Chrome.Capacity.effective(b.raw()+delta,Settings.fullBonus.get(),Settings.bonusRate.get()));
            result.put("faultRate",(int)Math.round(Settings.failureChance.get()*(1+Neural.stacks(p)*Settings.episodePenalty.get())*1000000));
        }
        Rig.snapshot(p,result,viewing);
        Neural.snapshot(p,result);
        return java.util.Map.copyOf(result);
    }

    // Rewrite the identifier only, preserving count, custom name and data components.
    static void migrateLegs(Player p){
        var stack=Sv.data(p).getCompound(LEGS.key);
        if("sandevistan:dampers".equals(stack.getString("id")))stack.putString("id","sandevistan:springs");
    }
    boolean change(ServerPlayer p,int action){return change(p,action,action==Surgery.REMOVE?kind(p):1);}
    boolean change(ServerPlayer p,int action,int k){
        if(k<1 || k>size() || (action!=Surgery.INSTALL && action!=Surgery.REMOVE && action!=Surgery.SWAP))return false;
        if(action!=Surgery.REMOVE && !Chrome.accepts(p,this,k))return false;
        // These operating systems are mutually exclusive, including inventory swaps.
        if(action!=Surgery.REMOVE && os())for(var other:values())
            if(other!=this && other.os() && other.occupied(p))return false;
        var inv=p.getInventory();
        var data=Sv.data(p);
        boolean installed=occupied(p);
        if(action==Surgery.INSTALL ? installed : !installed)return false;
        int previous=kind(p);
        if(action==Surgery.REMOVE && previous!=k)return false;
        ItemStack old=installed ? ItemStack.parseOptional(p.registryAccess(),data.getCompound(key)) : ItemStack.EMPTY;
        if(installed && !accepts(old,previous))return false;
        int target=-1;
        if(action==Surgery.REMOVE)target=inv.getFreeSlot();
        else for(int i=0;i<inv.items.size();i++){
            if(accepts(inv.getItem(i),k)){target=i;break;}
        }
        if(target<0)return false;
        if(action==Surgery.REMOVE)data.remove(key);
        else {
            data.put(key,inv.getItem(target).save(p.registryAccess()));
            migrateLegs(p);
        }
        inv.setItem(target,old);
        inv.setChanged();
        p.inventoryMenu.broadcastChanges();
        return true;
    }
}