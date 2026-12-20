package dev.sv;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import dev.sv.mixin.SingleTemplateAccess;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.server.level.*;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import static net.minecraft.commands.Commands.*;

/** Clinics are village pieces and memorials are features, neither has a standalone StructureStart. */
@EventBusSubscriber(modid="sandevistan")
final class Landmarks {
    private static final String ALL="sandevistan:clinic", GRAVE="sandevistan:memorial";
    private static final int DEFAULT=8192, MAX=16384;
    private static final Map<Object,Search> jobs=new LinkedHashMap<>();
    private static final TicketType<Long> TICKET=TicketType.create("sandevistan:locate",Long::compare,1200);
    private static long serial;
    static void register(RegisterCommandsEvent event){
        var structures=literal("structure");
        var names=new ArrayList<>(List.of(ALL,GRAVE));
        for(String style:VillageClinics.STYLES)names.add("sandevistan:village/"+style+"/clinic");
        for(String id:names)structures.then(literal(id)
            .executes(c->start(c.getSource(),id,DEFAULT))
            .then(argument("radius",IntegerArgumentType.integer(16,MAX))
                .executes(c->start(c.getSource(),id,IntegerArgumentType.getInteger(c,"radius")))));
        event.getDispatcher().register(literal("locate").requires(s->s.hasPermission(2)).then(structures));
    }
    private static int start(CommandSourceStack src,String id,int radius){
        Object key=src.getEntity()==null?src.getTextName():src.getEntity();
        if(!jobs.containsKey(key) && jobs.size()>=4){
            src.sendFailure(Component.translatable("sv.find.busy"));return 0;
        }
        Search previous=jobs.remove(key);
        if(previous!=null)previous.release();
        Search job=new Search(src,id,radius);
        jobs.put(key,job);
        src.sendSuccess(()->Component.translatable("sv.find.start",id,radius),false);
        return 1;
    }
    @SubscribeEvent public static void stop(ServerStoppingEvent e){
        jobs.values().forEach(Search::release);jobs.clear();
    }
    @SubscribeEvent public static void tick(ServerTickEvent.Post e){
        var it=jobs.values().iterator();
        while(it.hasNext()){
            Search s=it.next();
            try{
                if(s.level.getServer()==e.getServer() && (s.src.getEntity()==null || !s.src.getEntity().isRemoved()
                    && s.src.getEntity().level()==s.level) && !s.step())continue;
            }catch(RuntimeException ex){
                com.mojang.logging.LogUtils.getLogger().warn("Landmark search failed",ex);
                s.src.sendFailure(Component.translatable("sv.find.error"));
            }
            s.release();it.remove();
        }
    }

    private record Candidate(ChunkPos pos,double distance,RandomSpreadStructurePlacement placement){}
    private static final class Search {
        final long token=++serial;
        final CommandSourceStack src;
        final ServerLevel level;
        final BlockPos origin;
        final String id;
        final int radius;
        final boolean memorial;
        final ArrayList<Holder<Structure>> villageTypes=new ArrayList<>();
        final PriorityQueue<Candidate> queue=new PriorityQueue<>(Comparator.comparingDouble(Candidate::distance));
        final ArrayDeque<ChunkPos> graves=new ArrayDeque<>();
        BlockPos result;
        String found;
        double best;
        ChunkPos pending;
        ChunkStatus status;
        CompletableFuture<ChunkResult<ChunkAccess>> future;
        int wait,ticks;
        Search(CommandSourceStack source,String name,int range){
            src=source;level=src.getLevel();origin=BlockPos.containing(src.getPosition());
            id=name;radius=range;best=radius;memorial=GRAVE.equals(id);
            if(!level.structureManager().shouldGenerateStructures())return;
            var state=level.getChunkSource().getGeneratorState();
            var placements=new HashSet<RandomSpreadStructurePlacement>();
            for(var h:level.registryAccess().registryOrThrow(Registries.STRUCTURE).getTagOrEmpty(StructureTags.VILLAGE)){
                villageTypes.add(h);
                for(var p:state.getPlacementsForStructure(h))
                    if(p instanceof RandomSpreadStructurePlacement grid)placements.add(grid);
            }
            // One potential start per vanilla village spacing cell. Bound work for custom data packs.
            int pad=256;
            for(var grid:placements){
                int stride=grid.spacing()*16;
                int x0=Math.floorDiv(origin.getX()-range-pad,stride),x1=Math.floorDiv(origin.getX()+range+pad,stride);
                int z0=Math.floorDiv(origin.getZ()-range-pad,stride),z1=Math.floorDiv(origin.getZ()+range+pad,stride);
                if((long)(x1-x0+1)*(z1-z0+1)>32768)continue;
                for(int x=x0;x<=x1;x++)for(int z=z0;z<=z1;z++){
                    var cp=grid.getPotentialStructureChunk(state.getLevelSeed(),x*grid.spacing(),z*grid.spacing());
                    double distance=Math.max(0,dist(cp.getMiddleBlockX(),cp.getMiddleBlockZ())-pad);
                    if(distance>range || !level.getWorldBorder().isWithinBounds(cp))continue;
                    if(memorial && Memorial.random(level.getSeed(),cp).nextInt(5)!=0)continue;
                    queue.add(new Candidate(cp,distance,grid));
                }
            }
        }
        double dist(int x,int z){return Math.hypot((double)x-origin.getX(),(double)z-origin.getZ());}
        void consider(BlockPos p,String name){
            double distance=dist(p.getX(),p.getZ());
            if(distance>best || !level.getWorldBorder().isWithinBounds(p))return;
            best=distance;result=p;found=name;
        }
        void inspect(ChunkAccess chunk){
            if(status==ChunkStatus.FEATURES){
                for(BlockPos chest:chunk.getBlockEntitiesPos()){
                    if(!chunk.getBlockState(chest).is(Blocks.CHEST) || !chunk.getBlockState(chest.above()).is(Blocks.COARSE_DIRT))continue;
                    for(var dir:Direction.Plane.HORIZONTAL){
                        var stone=chest.above().relative(dir);
                        if(chunk.getBlockState(stone).is(Blocks.COBBLESTONE) && chunk.getBlockState(stone.above()).is(Blocks.ANDESITE)
                            && chunk.getBlockState(chest.above().relative(dir.getOpposite())).is(Blocks.COARSE_DIRT)){
                            consider(chest.above(2),GRAVE);break;
                        }
                    }
                }
                return;
            }
            for(var h:villageTypes){
                StructureStart start=chunk.getStartForStructure(h.value());
                if(start==null || !start.isValid())continue;
                if(memorial){
                    var cp=Memorial.candidate(start,Memorial.random(level.getSeed(),start.getChunkPos()));
                    if(cp!=null && dist(cp.getMiddleBlockX(),cp.getMiddleBlockZ())<=best+12)graves.add(cp);
                }else for(var piece:start.getPieces()){
                    if(!(piece instanceof PoolElementStructurePiece pool) || !(pool.getElement() instanceof SingleTemplateAccess single))continue;
                    var template=single.sv$template().left().orElse(null);
                    if(template==null || !template.getNamespace().equals("sandevistan") ||
                        !template.getPath().endsWith("/clinic") || !template.getPath().startsWith("village/"))continue;
                    if(ALL.equals(id) || id.equals(template.toString()))
                        consider(pool.getPosition().offset(new BlockPos(4,1,2).rotate(pool.getRotation())),template.toString());
                }
            }
        }
        int ticketDistance(){return ChunkLevel.byStatus(ChunkStatus.FULL)-ChunkLevel.byStatus(status);}
        void request(ChunkPos cp,ChunkStatus target){
            pending=cp;status=target;wait=0;
            var chunks=level.getChunkSource();
            chunks.addRegionTicket(TICKET,cp,ticketDistance(),token);
            future=((dev.sv.mixin.LocateChunks)chunks).sv$enqueue(cp.x,cp.z,status,true);
        }
        void release(){
            if(pending!=null)level.getChunkSource().removeRegionTicket(TICKET,pending,ticketDistance(),token);
            pending=null;future=null;
        }
        boolean step(){
            if(++ticks%300==0)src.sendSuccess(()->Component.translatable("sv.find.progress",id,queue.size()),false);
            long until=System.nanoTime()+2_000_000;
            do{
                if(future!=null){
                    if(!future.isDone()){
                        if(++wait>1100)throw new IllegalStateException("Timed out reading "+pending);
                        return false;
                    }
                    var chunk=future.join().orElse(null);
                    if(chunk==null)throw new IllegalStateException("Unavailable chunk "+pending);
                    inspect(chunk);release();
                }
                if(!graves.isEmpty()){request(graves.removeFirst(),ChunkStatus.FEATURES);return false;}
                if(queue.isEmpty() || queue.peek().distance>best){finish();return true;}
                Candidate c=queue.remove();
                // checkStructurePresence can synchronously reconstruct five jigsaws per cell.
                // Ask the chunk scheduler once, stopping before terrain generation for village pieces.
                if(c.placement.isStructureChunk(level.getChunkSource().getGeneratorState(),c.pos.x,c.pos.z)){
                    request(c.pos,ChunkStatus.STRUCTURE_STARTS);
                    return false;
                }
            }while(System.nanoTime()<until);
            return false;
        }
        void finish(){
            if(result==null){src.sendFailure(Component.translatable("sv.find.missing",id,radius));return;}
            int x=result.getX(),y=result.getY(),z=result.getZ();
            var link=Component.literal("["+x+", "+y+", "+z+"]").withStyle(s->s.withColor(ChatFormatting.GREEN)
                .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND,"/tp @s "+x+" "+y+" "+z))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,Component.translatable("chat.coordinates.tooltip"))));
            src.sendSuccess(()->Component.translatable("sv.find.hit",found,link,(int)best),false);
        }
    }
}
