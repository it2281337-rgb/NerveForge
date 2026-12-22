package dev.sv;

import com.google.common.collect.ImmutableSet;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.*;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.npc.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.trading.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.*;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.village.VillagerTradesEvent;
import net.neoforged.neoforge.registries.*;

@EventBusSubscriber(modid="sandevistan")
public final class Ripper {
    static final DeferredBlock<Console> TERMINAL=console("medical_terminal"), STATION=console("upgrade_station");
    static final DeferredItem<BlockItem> TERMINAL_ITEM=Sv.ITEMS.registerSimpleBlockItem(TERMINAL),
        STATION_ITEM=Sv.ITEMS.registerSimpleBlockItem(STATION);
    static final DeferredItem<Item> ALLOY=Sv.ITEMS.registerSimpleItem("alloy"),
        PRINT=Sv.ITEMS.registerSimpleItem("blueprint",new Item.Properties().rarity(Rarity.EPIC));
    private static final DeferredRegister<PoiType> POINTS=DeferredRegister.create(Registries.POINT_OF_INTEREST_TYPE,"sandevistan");
    private static final DeferredRegister<VillagerProfession> JOBS=DeferredRegister.create(Registries.VILLAGER_PROFESSION,"sandevistan");
    // Keep the 3.4 POI key in saved sections and datapacks. One ticket per two-block couch.
    static final DeferredHolder<PoiType,PoiType> POI=POINTS.register("medical_terminal",()->new PoiType(
        Clinic.COUCH.get().getStateDefinition().getPossibleStates().stream()
            .filter(s->s.getValue(Clinic.Couch.PART)==net.minecraft.world.level.block.state.properties.BedPart.FOOT)
            .collect(ImmutableSet.toImmutableSet()),1,1));
    static final DeferredHolder<VillagerProfession,VillagerProfession> JOB=JOBS.register("ripperdoc",()->
        new VillagerProfession("sandevistan:ripperdoc",h->h.is(POI.getKey()),h->h.is(POI.getKey()),
            ImmutableSet.of(),ImmutableSet.of(),Sv.sounds.get("ripper_work").get()));
    private static DeferredBlock<Console> console(String id){
        return Clinic.BLOCKS.registerBlock(id,Console::new,BlockBehaviour.Properties.of().strength(3,6)
            .noOcclusion().sound(SoundType.COPPER).lightLevel(s->7));
    }
    static void register(IEventBus bus){POINTS.register(bus);JOBS.register(bus);}
    static void catalog(CreativeModeTab.Output out){
        out.accept(TERMINAL.get());out.accept(STATION.get());out.accept(ALLOY.get());out.accept(PRINT.get());
    }
    static final class Console extends Block {
        Console(Properties props){super(props);registerDefaultState(defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,Direction.NORTH));}
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(BlockStateProperties.HORIZONTAL_FACING);}
        @Override public BlockState getStateForPlacement(BlockPlaceContext c){
            return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,c.getHorizontalDirection().getOpposite());
        }
        @Override protected BlockState rotate(BlockState s,Rotation r){
            return s.setValue(BlockStateProperties.HORIZONTAL_FACING,r.rotate(s.getValue(BlockStateProperties.HORIZONTAL_FACING)));
        }
        @Override protected BlockState mirror(BlockState s,Mirror m){return rotate(s,m.getRotation(s.getValue(BlockStateProperties.HORIZONTAL_FACING)));}
        @Override protected InteractionResult useWithoutItem(BlockState s,Level level,BlockPos pos,Player player,BlockHitResult hit){
            if(player instanceof ServerPlayer p){
                if(s.is(TERMINAL.get()) && p.isShiftKeyDown() && !p.isSpectator())Corporations.board(p);
                else Sv.user(p).practice.open(p,pos,null);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
    }
    // Previously validated POI sections aren't automatically rescanned after an upgrade.
    @SubscribeEvent public static void restoreSites(net.neoforged.neoforge.event.level.ChunkEvent.Load e){
        if(e.isNewChunk() || !(e.getLevel() instanceof net.minecraft.server.level.ServerLevel level)
                || !(e.getChunk() instanceof net.minecraft.world.level.chunk.LevelChunk chunk))return;
        var sites=level.getPoiManager();
        chunk.findBlocks(s->s.is(TERMINAL.get()) || POI.get().is(s),(p,s)->{
            boolean registered=sites.existsAtPosition(POI.getKey(),p);
            if(s.is(TERMINAL.get())){
                if(registered)sites.remove(p.immutable());
            }else if(!registered)sites.add(p.immutable(),net.minecraft.world.entity.ai.village.poi.PoiTypes.forState(s).orElseThrow());
        });
    }
    static boolean doctor(Villager v){return v.isAlive() && !v.isBaby() && !v.isSleeping() && v.getVillagerData().getProfession()==JOB.get();}
    @SubscribeEvent public static void consult(PlayerInteractEvent.EntityInteract e){
        if(!e.getEntity().isShiftKeyDown() || e.getHand()!=InteractionHand.MAIN_HAND || !(e.getTarget() instanceof Villager v) || !doctor(v))return;
        if(e.getEntity() instanceof ServerPlayer p)Sv.user(p).practice.open(p,null,v);
        e.setCanceled(true);e.setCancellationResult(InteractionResult.sidedSuccess(e.getLevel().isClientSide));
    }
    static void scan(ServerPlayer p,Villager v){
        v.getLookControl().setLookAt(p,40,40);
        v.swing(InteractionHand.MAIN_HAND,true);
        p.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK,v.getX(),v.getY()+1.25,v.getZ(),9,.24,.13,.24,.01);
    }
    private static void sell(VillagerTradesEvent e,int tier,int emeralds,Item part,int units,Item result,int count,int stock){
        e.getTrades().get(tier).add((v,r)->new MerchantOffer(new ItemCost(Items.EMERALD,emeralds),
            part==null?java.util.Optional.empty():java.util.Optional.of(new ItemCost(part,units)),
            new ItemStack(result,count),stock,2*tier*tier,.08f));
    }
    @SubscribeEvent public static void trades(VillagerTradesEvent e){
        if(e.getType()!=JOB.get())return;
        var board=Clinic.CIRCUIT.get();var cpu=Clinic.PROCESSOR.get();
        sell(e,1,4,null,0,board,2,12);
        sell(e,1,9,null,0,Clinic.COOLANT.get(),2,8);
        sell(e,2,15,board,1,Clinic.COUCH_ITEM.get(),1,3);
        sell(e,2,12,board,2,Sv.EYES.get(),1,3);
        sell(e,3,18,board,2,Sv.SPRINGS.get(),1,4);
        sell(e,3,8,board,1,ALLOY.get(),2,6);
        sell(e,4,22,cpu,1,Sv.DECK.get(),1,2);
        e.getTrades().get(4).add((v,r)->new MerchantOffer(new ItemCost(Items.EMERALD,14),
            java.util.Optional.of(new ItemCost(board,2)),Sv.CHIPS.get(r.nextInt(Sv.CHIPS.size())).get().getDefaultInstance(),4,25,.1f));
        sell(e,5,36,cpu,2,PRINT.get(),1,1);
        sell(e,5,30,ALLOY.get(),3,STATION_ITEM.get(),1,2);
    }
    static void grant(ServerPlayer p,String id){
        var a=p.getServer().getAdvancements().get(Sv.id("ripper/"+id));
        if(a!=null)p.getAdvancements().award(a,"done");
    }
    static void awardBuild(ServerPlayer p){
        int n=0;
        for(var s:BodySlot.values())if(s.occupied(p))n++;
        if(n>=5 && Chrome.load(p)<=Chrome.capacity(p))grant(p,"build");
    }
    static void once(ServerPlayer p,String id,int xp){
        var d=Sv.data(p);
        if(d.getBoolean("first_"+id))return;
        d.putBoolean("first_"+id,true);
        Progress.addXp(p,xp*Settings.discovery.get());
        grant(p,id);
    }
    @SubscribeEvent public static void craft(PlayerEvent.ItemCraftedEvent e){
        if(!(e.getEntity() instanceof ServerPlayer p))return;
        var item=e.getCrafting();
        if(item.is(Clinic.CIRCUIT.get()) || item.is(ALLOY.get()))grant(p,"start");
        Chrome spec=Chrome.of(item.getItem());
        if(spec!=null && spec.load>0)once(p,"craft",6);
    }
    @SubscribeEvent public static void explore(PlayerInteractEvent.RightClickBlock e){
        if(!(e.getEntity() instanceof ServerPlayer p) || !p.canInteractWithBlock(e.getPos(),0) || p.isSpectator())return;
        if(p.level().getBlockEntity(e.getPos()) instanceof net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity box){
            var key=box.getLootTable();
            if(Memorial.LOOT.equals(key))once(p,"memorial",10);
            if(key!=null && Sv.id("chests/clinic").equals(key.location()))once(p,"clinic",8);
        }
    }
    @SubscribeEvent public static void defeat(LivingDeathEvent e){
        if(e.getSource().getEntity() instanceof ServerPlayer p){
            if(e.getEntity() instanceof net.minecraft.world.entity.monster.warden.Warden)once(p,"warden",20);
            if(e.getEntity() instanceof net.minecraft.world.entity.boss.wither.WitherBoss)once(p,"wither",16);
        }
    }
}
