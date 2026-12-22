package dev.sv;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.server.level.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.placement.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.*;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import com.mojang.serialization.*;
import com.mojang.serialization.codecs.RecordCodecBuilder;

@EventBusSubscriber(modid="sandevistan")
public final class Corporations {
    static final String[] NAMES={"arasaka","militech","biotechnica","zetatech","kiroshi","netwatch"};
    static final String[] SITES={"abandoned_lab","militech_bunker","arasaka_servers","biotechnica_research","netrunner_cache","tech_workshop","netwatch_outpost"};
    static final int[] BRAND={4,1,0,2,3,3,5};
    static final List<DeferredItem<Part>> cores=new ArrayList<>(),plans=new ArrayList<>();
    static final DeferredRegister<StructurePlacementType<?>> PLACEMENTS=DeferredRegister.create(Registries.STRUCTURE_PLACEMENT,"sandevistan");
    static final DeferredHolder<StructurePlacementType<?>,StructurePlacementType<Spread>> TYPE=PLACEMENTS.register("corporate",()->()->Spread.CODEC);
    static class Spread extends RandomSpreadStructurePlacement {
        final int site;
        static final MapCodec<Spread> CODEC=RecordCodecBuilder.mapCodec(i->i.group(
            Codec.intRange(0,6).fieldOf("site").forGetter(s->s.site),
            Codec.intRange(16,512).fieldOf("spacing").forGetter(Spread::spacing),
            Codec.intRange(1,Integer.MAX_VALUE).fieldOf("salt").forGetter(Spread::salt)
        ).apply(i,Spread::new));
        Spread(int site,int spacing,int salt){super(spacing,spacing/2,RandomSpreadType.LINEAR,salt);this.site=site;}
        @Override public StructurePlacementType<?> type(){return TYPE.get();}
        @Override protected boolean isPlacementChunk(ChunkGeneratorStructureState state,int x,int z){
            if(!super.isPlacementChunk(state,x,z))return false;
            long h=state.getLevelSeed() ^ salt() ^ x*341873128712L ^ z*132897987541L;
            h=(h^(h>>>32))*0x9E3779B97F4A7C15L;
            return Math.floorMod(h^(h>>>29),100)<Settings.siteRates.get(site).get();
        }
    }
    static void register(IEventBus bus){
        PLACEMENTS.register(bus);
        for(int i=0;i<NAMES.length;i++){
            int id=i;
            cores.add(Sv.ITEMS.registerItem(NAMES[i]+"_core",p->new Part(p,id,false),new Item.Properties().rarity(Rarity.UNCOMMON)));
            plans.add(Sv.ITEMS.registerItem(NAMES[i]+"_plan",p->new Part(p,id,true),new Item.Properties().rarity(Rarity.RARE)));
        }
        for(String name:List.of("alarm","override","contract","cyberpsycho","corporate_soldier","hostile_netrunner","combat_drone"))
            Sv.sounds.put(name,Sv.AUDIO.register(name,()->net.minecraft.sounds.SoundEvent.createVariableRangeEvent(Sv.id(name))));
        Security.register(bus);Agent.register(bus);
    }
    static void catalog(CreativeModeTab.Output out){
        for(int i=0;i<6;i++){out.accept(cores.get(i).get());out.accept(plans.get(i).get());}
        out.accept(Security.ITEM.get());
        Agent.eggs.forEach(e->out.accept(e.get()));
    }
    static net.minecraft.network.chat.MutableComponent tr(String id,Object... a){return Component.translatable("corp."+id,a);}
    static void say(ServerPlayer p,String id,Object... a){p.displayClientMessage(tr(id,a).withColor(0x60ece9),true);}
    static int brand(Chrome c){
        if(c==null)return -1;
        return switch(c){
            case DECK,DECK_RAVEN,DECK_TETRATRONIC,DECK_NETWATCH,DECK_ARASAKA ->0;
            case BLADES,GORILLA_ARMS,WIRE ->1;
            case BIOMONITOR,SECOND_HEART ->2;
            case SPRINGS,RUNNERS ->3;
            case EYES ->4;
            case SELF_ICE,KERENZIKOV ->5;
            default ->-1;
        };
    }
    static boolean fitted(ServerPlayer p,BodySlot slot,int k){
        return Practice.fitted(p,slot).getInt("nf_series")==k+1 && !Neural.offline(p,slot);
    }
    static final class Part extends Item {
        final int k;final boolean plan;
        Part(Properties props,int k,boolean plan){super(props);this.k=k;this.plan=plan;}
        @Override public void appendHoverText(ItemStack s,TooltipContext ctx,List<Component> lines,TooltipFlag f){
            lines.add(tr("bonus"+k).withColor(0x5ce8ee));
            lines.add(tr(plan?"read":"fit").withColor(0xd4adbf));
        }
        @Override public InteractionResultHolder<ItemStack> use(Level l,Player player,InteractionHand hand){
            var s=player.getItemInHand(hand);
            if(hand!=InteractionHand.MAIN_HAND)return InteractionResultHolder.pass(s);
            if(player instanceof ServerPlayer p && !p.isSpectator()){
                var d=Sv.data(p);String key="corp_"+NAMES[k];
                var gear=p.getOffhandItem();
                String error=null;
                if(plan){
                    if(d.getBoolean(key))error="known";else d.putBoolean(key,true);
                }else if(!d.getBoolean(key))error="need";
                else if(gear.getCount()!=1 || brand(Chrome.of(gear.getItem()))!=k)error="wrong";
                else if(Practice.tuning(gear).contains("nf_series"))error="known";
                else CustomData.update(DataComponents.CUSTOM_DATA,gear,t->t.putInt("nf_series",k+1));
                if(error!=null){say(p,error);return InteractionResultHolder.fail(s);}
                if(!plan)award(p,"decrypt");
                if(!p.isCreative())s.shrink(1);
                say(p,plan?"learned":"modded",tr("brand"+k));
                p.playNotifySound(Sv.sounds.get("contract").get(),net.minecraft.sounds.SoundSource.PLAYERS,.65f,1);
            }
            return InteractionResultHolder.sidedSuccess(s,l.isClientSide);
        }
    }
    @SubscribeEvent public static void passive(PlayerTickEvent.Post e){
        if(!(e.getEntity() instanceof ServerPlayer p) || p.tickCount%20!=0 || !p.isAlive() || Sv.jammed(p))return;
        if(p.isSprinting() && fitted(p,BodySlot.LEGS,3))Sv.effect(p,MobEffects.MOVEMENT_SPEED,1,29);
        if(p.tickCount%100==0 && p.getHealth()<p.getMaxHealth()*.5 && fitted(p,BodySlot.BLOOD,2))p.heal(1);
    }
    @SubscribeEvent public static void damage(LivingIncomingDamageEvent e){
        if(e.getSource().getEntity() instanceof ServerPlayer p && e.getEntity() instanceof Agent && !Sv.jammed(p) &&
           e.getSource().getDirectEntity()==p && fitted(p,BodySlot.ARMS,1))e.setAmount(e.getAmount()*1.25f);
    }
    // A personal ledger per player. Each accepted job has exactly one settlement.
    static void award(ServerPlayer p,String id){
        var advancement=p.server.getAdvancements().get(Sv.id("corp/"+id));
        if(advancement!=null)p.getAdvancements().award(advancement,"done");
    }
    static void board(ServerPlayer p){
        var d=Sv.data(p);
        if(d.getBoolean("contract_ready")){
            d.remove("contract_ready");d.remove("contract_active");
            int n=d.getInt("contract_count");
            d.putInt("contract_count",n+1);
            p.getInventory().placeItemBackInInventory(new ItemStack(Items.EMERALD,Settings.bounty.get()));
            p.getInventory().placeItemBackInInventory(new ItemStack(cores.get(n%6).get()));
            Progress.addXp(p,5);award(p,"bounty");
            say(p,"paid",Settings.bounty.get());
        }else{
            int task=d.getInt("contract_count")%4+1;
            d.putInt("contract_active",task);
            say(p,"job"+task);
        }
        p.playNotifySound(Sv.sounds.get("contract").get(),net.minecraft.sounds.SoundSource.PLAYERS,.65f,1);
    }
    static void objective(ServerPlayer p,int task){
        var d=Sv.data(p);
        if(!p.isSpectator() && p.isAlive() && d.getInt("contract_active")==task && !d.getBoolean("contract_ready")){
            d.putBoolean("contract_ready",true);say(p,"return");
            p.playNotifySound(Sv.sounds.get("contract").get(),net.minecraft.sounds.SoundSource.PLAYERS,.6f,1.3f);
        }
    }
}
