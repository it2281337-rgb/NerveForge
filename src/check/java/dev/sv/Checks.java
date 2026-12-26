package dev.sv;

import java.util.List;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("sandevistan")
@PrefixGameTestTemplate(false)
public class Checks {
    @GameTest(template="room")
    public static void thermal(GameTestHelper h){
        var models=List.of(Chrome.IMPLANT,Chrome.DYNALAR,Chrome.ZETATECH,Chrome.QIANT,Chrome.FALCON,Chrome.APOGEE);
        int[] percent={20,13,15,7,5,2};
        for(boolean trained:new boolean[]{false,true}){
            var mask=trained?java.util.Set.of("endurance","economy","capacity","coolant","restart","recovery","dilation","stability"):java.util.Set.<String>of();
            for(int i=0;i<models.size();i++){
                var model=models.get(i);
                Stats stats=model.tune(Stats.of(mask));
                h.assertTrue(Math.abs(stats.speed()*100-percent[i]*(trained?.7:1))<1e-6,"speed "+model);
                for(int start:new int[]{0,50,90}){
                    var cycle=new Cycle();
                    cycle.setHeat(start,stats);
                    h.assertTrue((cycle.reflexBlock()==null)==(start<=50),"heat gate "+start);
                    int expected=cycle.remaining(stats);
                    h.assertTrue(cycle.start() && cycle.reflexBlock()!=null,"mutual exclusion");
                    int ticks=0;
                    while(cycle.running && ticks<=expected){cycle.advance(stats);ticks++;}
                    h.assertTrue(!cycle.running && ticks==expected,"duration "+model+" "+start);
                    if(model==Chrome.ZETATECH)h.assertTrue(cycle.lock==0,"Zetatech safety");
                    System.out.printf(java.util.Locale.ROOT,"THERMAL %s %b %d %d %.2f %d %d%n",model,trained,start,ticks,cycle.heat,cycle.lock,cycle.left);
                    int cool=cycle.left;
                    for(int t=0;t<cool;t++)cycle.advance(stats);
                    h.assertTrue(cycle.heat==0 && cycle.left==0,"cooled "+model);
                    cycle.setHeat(start,stats);
                    cycle.start();cycle.advance(stats);cycle.stop(stats);
                    double heat=cycle.heat;
                    h.assertTrue(cycle.reflexBlock()!=null && cycle.start() && cycle.heat==heat,"warm restart");
                }
            }
        }
        var c=new Cycle();
        Stats original=Chrome.APOGEE.tune(Stats.of(java.util.Set.of()));
        Stats fast=Chrome.QIANT.tune(Stats.of(java.util.Set.of()));
        c.setHeat(75,original);
        int debt=c.left;
        c.start();c.advance(fast);c.stop(fast);
        h.assertTrue(c.left>=debt,"swapping OS cannot shorten existing heat debt");
        for(int i=0;i<original.cooldown() && c.left>0;i++)c.advance(fast);
        c.start();c.advance(fast);c.stop(fast);
        h.assertTrue(c.total==fast.cooldown(),"cold OS uses own cooling");
        c.lock=1;
        h.assertTrue(c.reflexBlock()!=null && !c.start(),"critical lock");
        c.lock=0;c.shock=1;
        h.assertTrue(c.reflexBlock()!=null,"shock lock");
        h.succeed();
    }

    @GameTest(template="room",batch="reinforcement",timeoutTicks=160)
    public static void guards(GameTestHelper h){
        var level=h.getLevel();
        var pos=h.absolutePos(new net.minecraft.core.BlockPos(4,1,4));
        var state=Security.CORE.get().defaultBlockState();
        level.setBlock(pos,state,2);
        var node=(Security)level.getBlockEntity(pos);
        node.site=2;
        var first=pos.offset(-2,0,1);
        for(int i=0;i<3;i++)level.removeBlock(first.above(i),false);
        node.alarm=1;
        var obstacle=pos.offset(2,0,-1);
        level.setBlock(obstacle,net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),2);
        node.reinforce(level);
        var tag=node.saveWithoutMetadata(level.registryAccess());
        h.assertTrue(tag.getInt("guards")==1,"only the unobstructed guard joined "+tag+" "+level.getDifficulty()+" "+level.hasChunkAt(first));
        level.removeBlock(obstacle,false);
        node.loadWithComponents(tag,level.registryAccess());
        node.reinforce(level);
        h.assertTrue(node.saveWithoutMetadata(level.registryAccess()).getInt("guards")==1,"retry delay");
        h.runAfterDelay(101,()->{
            node.reinforce(level);
            node.reinforce(level);
            h.assertTrue(node.saveWithoutMetadata(level.registryAccess()).getInt("guards")==3,"missing guard joined");
            tag.remove("guards");tag.putInt("waves",3);
            node.loadWithComponents(tag,level.registryAccess());
            h.assertTrue(node.saveWithoutMetadata(level.registryAccess()).getInt("guards")==7,"legacy waves");
            h.succeed();
        });
    }

    @GameTest(template="room",batch="clinic",timeoutTicks=500)
    public static void employment(GameTestHelper h){
        var level=h.getLevel();
        level.setDayTime(2000L);
        var origin=h.absolutePos(net.minecraft.core.BlockPos.ZERO);
        var settings=new net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings().setKnownShape(true);
        var model=level.getStructureManager().get(Sv.id("village/plains/clinic")).orElseThrow();
        h.assertTrue(model.placeInWorld(level,origin,origin,settings,level.random,2),"place clinic");
        var doc=h.spawn(EntityType.VILLAGER,4,1,5);
        doc.setNoAi(false);
        h.assertTrue(doc.getVillagerData().getProfession()==net.minecraft.world.entity.npc.VillagerProfession.NONE,"unemployed adult");
        h.succeedWhen(()->h.assertTrue(Ripper.doctor(doc) && doc.getBrain()
            .getMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.JOB_SITE)
            .filter(site->site.pos().equals(origin.offset(2,1,5))).isPresent(),"villager must claim couch unassisted"));
    }

    @GameTest(template="room")
    public static void upgradeSites(GameTestHelper h){
        var level=h.getLevel();
        var foot=h.absolutePos(new net.minecraft.core.BlockPos(1,1,1));
        var old=foot.east();
        var couch=Clinic.COUCH.get().defaultBlockState();
        level.setBlock(foot,couch,18);
        level.setBlock(foot.north(),couch.setValue(Clinic.Couch.PART,net.minecraft.world.level.block.state.properties.BedPart.HEAD),18);
        level.setBlock(old,Ripper.TERMINAL.get().defaultBlockState(),3);
        h.runAfterDelay(3,()->{
            var sites=level.getPoiManager();
            var site=sites.getType(foot).orElseThrow();
            sites.remove(foot);
            sites.add(old,site);
            Ripper.restoreSites(new net.neoforged.neoforge.event.level.ChunkEvent.Load(level.getChunkAt(old),false));
            Ripper.restoreSites(new net.neoforged.neoforge.event.level.ChunkEvent.Load(level.getChunkAt(foot),false));
            h.assertTrue(sites.getType(old).isEmpty() && sites.existsAtPosition(Ripper.POI.getKey(),foot),"repair old section");
            h.succeed();
        });
    }

    @GameTest(template="room")
    public static void locate(GameTestHelper h){
        var server=h.getLevel().getServer();
        var dispatcher=server.getCommands().getDispatcher();
        var src=server.createCommandSourceStack().withPermission(2);
        String prefix="locate structure ";
        var suggestions=dispatcher.getCompletionSuggestions(dispatcher.parse(prefix,src)).join().getList();
        var names=new java.util.ArrayList<>(List.of("sandevistan:memorial","sandevistan:clinic"));
        for(String style:VillageClinics.STYLES)names.add("sandevistan:village/"+style+"/clinic");
        for(String id:names){
            h.assertTrue(suggestions.stream().anyMatch(s->s.getText().equals(id)),"completion "+id);
            var parsed=dispatcher.parse(prefix+id+" 512",src);
            h.assertTrue(!parsed.getReader().canRead() && parsed.getContext().getCommand()!=null,"radius "+id);
            h.assertTrue(dispatcher.parse(prefix+id,src.withPermission(0)).getReader().canRead(),"operator permissions");
            h.assertTrue(dispatcher.parse(prefix+id+" 16385",src).getReader().canRead(),"radius cap");
        }
        h.assertTrue(!dispatcher.parse(prefix+"minecraft:stronghold",src).getReader().canRead(),"vanilla locate preserved");
        h.succeed();
    }
    @GameTest(template="room")
    public static void ripper(GameTestHelper h){
        var level=h.getLevel();
        var pools=level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.TEMPLATE_POOL);
        for(String style:new String[]{"plains","desert","savanna","taiga","snowy"}){
            String path="village/"+style+"/";
            var houses=pools.get(net.minecraft.resources.ResourceLocation.withDefaultNamespace(path+"houses"));
            var clinics=pools.get(Sv.id(path+"clinics"));
            h.assertTrue(clinics.size()>0 && ((dev.sv.mixin.VillagePoolAccess)houses).sv$weights()
                .containsAll(((dev.sv.mixin.VillagePoolAccess)clinics).sv$weights()),"pool "+style);
            h.assertTrue(level.getStructureManager().get(Sv.id(path+"clinic")).isPresent(),"template "+style);
        }
        for(var state:Clinic.COUCH.get().getStateDefinition().getPossibleStates()){
            boolean foot=state.getValue(Clinic.Couch.PART)==net.minecraft.world.level.block.state.properties.BedPart.FOOT;
            var site=net.minecraft.world.entity.ai.village.poi.PoiTypes.forState(state);
            h.assertTrue(foot==site.isPresent(),"one site per couch");
            if(foot)h.assertTrue(site.get().is(Ripper.POI.getKey()) && site.get().is(net.minecraft.tags.PoiTypeTags.ACQUIRABLE_JOB_SITE),"claimable couch");
        }
        h.assertTrue(net.minecraft.world.entity.ai.village.poi.PoiTypes.forState(Ripper.TERMINAL.get().defaultBlockState()).isEmpty(),"terminal is diagnostic only");
        var doc=h.spawn(EntityType.VILLAGER,1,1,1);
        doc.setVillagerData(doc.getVillagerData().setProfession(Ripper.JOB.get()));
        h.assertTrue(Ripper.doctor(doc) && doc.getOffers().size()==2,"ripper offers");
        var sample=doc.getOffers().getFirst();
        sample.setToOutOfStock();
        doc.restock();
        h.assertTrue(!sample.isOutOfStock(),"vanilla restock");
        for(int rank=2;rank<=5;rank++){
            var vendor=h.spawn(EntityType.VILLAGER,2,1,1);
            vendor.setVillagerData(vendor.getVillagerData().setProfession(Ripper.JOB.get()).setLevel(rank));
            h.assertTrue(vendor.getOffers().size()==2,"career "+rank);
            for(var offer:vendor.getOffers()){
                var spec=Chrome.of(offer.getResult().getItem());
                h.assertTrue(spec==null || spec.grade<4,"no direct legendary sale");
                h.assertTrue(!offer.getCostB().isEmpty(),"protected secondary cost");
            }
        }
        h.succeed();
    }
    @GameTest(template="room")
    public static void field(GameTestHelper h) {
        Cycle c=new Cycle();
        var eyes=EyeStats.of(java.util.Set.of(),true);
        h.assertTrue(eyes.range()==24 && Rig.RELAY.range(Deck.Program.SWITCH,true,eyes)==20,"Kiroshi program cap");
        var status=new Deck.Status(0,95,0,0,0,0,-1,List.of(0,1),List.of(),0,0,0);
        h.assertTrue(status.reserved()==5 && status.availableTenths()==45,"9.5 RAM minus 5 queued");
        Stats base=Stats.of(java.util.Set.of());
        h.assertTrue(c.start(),"start");
        int count=0;
        for(int i=1;i<=200;i++){
            if(c.pulse(.05))count++;
            boolean critical=c.advance(base);
            h.assertTrue(critical==(i==200),"threshold");
        }
        h.assertTrue(count==10 && c.state()==2 && !c.start(),"pulse and lockout");
        for(int i=0;i<400;i++)c.advance(base);
        h.assertTrue(c.heat==0 && c.start(),"recharge");
        c.advance(base);
        c.stop(base);
        h.assertTrue(c.state()==3 && c.start() && c.heat>0,"warm restart");
        for(int i=1;i<100;i++)c.advance(base);
        h.assertTrue(c.heat==50 && c.remaining(base)==100,"half cycle");
        c.stop(base);
        for(int i=0;i<20;i++)c.advance(base);
        h.assertTrue(c.heat==45 && c.start() && c.remaining(base)==110,"partial cooling");
        var saved=new net.minecraft.nbt.CompoundTag();
        c.save(saved);
        c.load(saved);
        h.assertTrue(c.heat==45 && !c.running && c.start(),"restore without field");
        for(int i=0;i<110;i++)c.advance(base);
        c.save(saved);
        c.load(saved);
        h.assertTrue(!c.start() && c.lock==base.lock(),"persist lock");
        for(int i=0;i<base.lock();i++)c.advance(base);
        h.assertTrue(c.start() && c.heat>0 && c.heat<100,"warm restart after lock");
        h.assertTrue(!Skill.CAPACITY.canBuy(Skill.legacy(0),40,40) && !Skill.ENDURANCE.canBuy(Skill.legacy(1),40,40),"requirements");
        h.assertTrue(Skill.DOUBLE_JUMP.canBuy(java.util.Set.of("spring"),8,3) &&
            Skill.AIR_DASH.canBuy(java.util.Set.of("parkour"),8,3) &&
            !Skill.AIR_DASH.canBuy(java.util.Set.of("parkour"),7,3),"movement skill gates");
        var all=new java.util.HashSet<String>();
        for(var skill:Skill.values())all.add(skill.id());
        var seen=new java.util.HashSet<String>();
        var legacy=new net.minecraft.nbt.CompoundTag();
        legacy.putInt("skills",(1<<30)-1);
        h.assertTrue(Progress.read(legacy).size()==30,"legacy int mask");
        legacy.putLong("skills",(1L<<42)-1);
        h.assertTrue(Progress.read(legacy).equals(Skill.legacy((1L<<42)-1)),"migration");
        Progress.write(legacy,all);
        h.assertTrue(Progress.read(legacy).equals(all) && all.size()>64,"wide skill set");
        for(var skill:Skill.values()){
            h.assertTrue(!skill.owned(seen) && skill.canBuy(skill.requires(),100,100),"unique bit and prerequisites "+skill);
            h.assertTrue(!skill.canBuy(all,100,100) && skill.kind()<=skill.slot().size(),"unique valid slot "+skill);
            if(!skill.requires().isEmpty())h.assertTrue(!skill.canBuy(java.util.Set.of(),100,100),"dependencies "+skill);
            seen.add(skill.id());var without=new java.util.HashSet<>(all);without.remove(skill.id());
            if(skill.ordinal()<18) h.assertTrue(skill.optical()?!EyeStats.of(all).equals(EyeStats.of(without)):!Stats.of(all).equals(Stats.of(without)),"skill impact "+skill);
            h.assertTrue(!skill.canBuy(without,0,40) && !skill.canBuy(without,40,0),"cost and level");
        }
        var unlocked=new java.util.HashSet<String>();
        int cost=0;
        for(int pass=0;pass<Skill.values().length;pass++)
            for(var skill:Skill.values())if(skill.canBuy(unlocked,100,100)){
                unlocked.add(skill.id());
                cost+=skill.cost();
            }
        h.assertTrue(unlocked.equals(all) && cost==java.util.Arrays.stream(Skill.values()).mapToInt(Skill::cost).sum(),"acyclic progression and point budget");
        var installed=Stats.of(all);
        h.assertTrue(installed.speed()<base.speed() && installed.duration()>base.duration() && installed.lock()<base.lock(),"branches");
        var l=h.getLevel();
        var owner=h.spawn(EntityType.PIG,1,1,1);
        var other=h.spawn(EntityType.COW,2,1,2);
        var shot=h.spawn(EntityType.SNOWBALL,1,2,2);
        var player=h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        player.setPos(owner.position());
        var field=new Net.Field(owner.getId(),owner.position(),4,false,true,.05);
        Sv.zones.put(l,List.of(field));
        try {
            h.assertTrue(!Sv.blocked(owner) && Sv.blocked(other),"immunity");
            h.assertTrue(Sv.blocked(player),"other player");
            var release=new Net.Field(owner.getId(),owner.position(),4,false,false,.09);
            Sv.zones.put(l,List.of(release));
            h.assertTrue(!Sv.blocked(owner) && Sv.blocked(player),"release immunity");
            var second=new Net.Field(player.getId(),owner.position(),4,true,true,.2);
            Sv.zones.put(l,List.of(release,second));
            h.assertTrue(!Sv.blocked(other) && !Sv.blocked(player),"overlap");
            for(int offset=0;offset<20;offset++){
                int clock=offset,scans=0;
                var slow=new Cycle();
                var fast=new Cycle();
                int advances=0;
                for(int tick=1;tick<=400;tick++){
                    boolean pulse=slow.pulse(.05);
                    int id=offset%2==0?1:2;
                    var a=new Net.Field(-id,owner.position(),4,pulse,true,.05);
                    var b=new Net.Field(id-3,owner.position(),4,fast.pulse(.2),true,.2);
                    Sv.zones.put(l,offset<10?List.of(a,b):List.of(b,a));
                    if(Sv.blocked(other))continue;
                    advances++;
                    clock=Security.advanceClock(clock);
                    if(clock==0)scans++;
                }
                h.assertTrue(advances==20 && scans==1,"overlap sensor phase "+offset);
                for(int tick=0;tick<20;tick++){
                    clock=Security.advanceClock(clock);
                    if(clock==0)scans++;
                }
                h.assertTrue(scans==2,"sensor recovery "+offset);
            }
            Sv.zones.put(l,List.of(field));
            int t=other.tickCount, s=shot.tickCount;
            l.tickNonPassenger(other); l.tickNonPassenger(shot);
            h.assertTrue(other.tickCount==t && shot.tickCount==s,"entity freeze");
            h.assertTrue(!Sv.blocked(l,owner.blockPosition().above(8)),"radius");
            Sv.zones.remove(l);
            l.tickNonPassenger(other);
            h.assertTrue(other.tickCount==t+1,"release");
        } finally { Sv.zones.remove(l); }
        h.succeed();
    }
}