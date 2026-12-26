package dev.sv;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import dev.sv.Deck.Program;

@EventBusSubscriber(modid="sandevistan")
final class Network extends SavedData {
    private final Map<BlockPos,UUID> owners=new HashMap<>();
    private static Network data(ServerLevel world){
        return world.getDataStorage().computeIfAbsent(new Factory<>(Network::new,Network::load),"sandevistan_network");
    }
    private static Network load(CompoundTag tag,HolderLookup.Provider lookup){
        Network network=new Network();
        for(Tag raw:tag.getList("restore",Tag.TAG_COMPOUND)){
            CompoundTag t=(CompoundTag)raw;
            var blocks=lookup.lookupOrThrow(net.minecraft.core.registries.Registries.BLOCK);
            var expected=NbtUtils.readBlockState(blocks,t.getCompound("off"));
            var restore=NbtUtils.readBlockState(blocks,t.getCompound("on"));
            if(device(expected.getBlock()) && expected.is(restore.getBlock()))
                network.delayed.add(new Action(t.getUUID("owner"),BlockPos.of(t.getLong("pos")),expected,restore,t.getLong("due")));
        }
        for(String key:tag.getAllKeys())if(!key.equals("restore"))network.owners.put(BlockPos.of(Long.parseLong(key)),tag.getUUID(key));
        return network;
    }
    @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider lookup){
        owners.forEach((pos,owner)->tag.putUUID(Long.toString(pos.asLong()),owner));
        ListTag jobs=new ListTag();
        for(Action a:delayed)if(a.restore!=null){
            CompoundTag t=new CompoundTag();
            t.putUUID("owner",a.player);
            t.putLong("pos",a.pos.asLong());
            t.putLong("due",a.due);
            t.put("off",NbtUtils.writeBlockState(a.expected));
            t.put("on",NbtUtils.writeBlockState(a.restore));
            jobs.add(t);
        }
        tag.put("restore",jobs);
        return tag;
    }
    @SubscribeEvent public static void place(BlockEvent.EntityPlaceEvent event){
        if(event.getLevel() instanceof ServerLevel level && event.getEntity() instanceof ServerPlayer p &&
            device(event.getPlacedBlock().getBlock())){
            var data=data(level);
            data.owners.put(event.getPos().immutable(),p.getUUID());
            data.setDirty();
        }
    }
    @SubscribeEvent public static void broken(BlockEvent.BreakEvent event){
        if(event.getLevel() instanceof ServerLevel level && device(event.getState().getBlock())){
            var data=data(level);
            if(data.owners.remove(event.getPos())!=null)data.setDirty();
        }
    }
    private static boolean device(Block b){
        return b==Clinic.NODE.get() || b instanceof LeverBlock || b instanceof ButtonBlock ||
            b instanceof TrapDoorBlock || b instanceof FenceGateBlock || b instanceof DoorBlock ||
            b instanceof PistonBaseBlock || b instanceof DispenserBlock;
    }
    private static boolean conductor(Block b){
        return device(b)||b instanceof RedStoneWireBlock||b instanceof DiodeBlock||b instanceof RedstoneTorchBlock||
            b instanceof ObserverBlock||b instanceof RedstoneLampBlock;
    }
    static boolean valid(ServerPlayer p,BlockPos pos,Program program){return valid(p,pos,program,true);}
    static boolean valid(ServerPlayer p,BlockPos pos,Program program,boolean authorize){
        ServerLevel world=p.serverLevel();
        if(!world.hasChunkAt(pos) || !world.getWorldBorder().isWithinBounds(pos) || !p.getAbilities().mayBuild ||
            !world.mayInteract(p,pos) || !p.mayInteract(world,pos))return false;
        Block block=world.getBlockState(pos).getBlock();
        if(program==Program.LURE || program==Program.PING)return true;
        boolean security=block==Security.CORE.get();
        if(security && (!(world.getBlockEntity(pos) instanceof Security node) || node.off || node.site<0))return false;
        if(security && program!=Program.SWITCH && program!=Program.DISABLE && program!=Program.TRACE)return false;
        if(!security && !conductor(block))return false;
        if(program==Program.TRACE)return true;
        if(!security && !device(block))return false;
        if(block==Clinic.NODE.get() && !p.getUUID().equals(data(world).owners.get(pos)))return false;
        if(!authorize)return true;
        var hit=new BlockHitResult(pos.getCenter(),Direction.UP,pos,false);
        var interaction=new PlayerInteractEvent.RightClickBlock(p,InteractionHand.MAIN_HAND,pos,hit);
        NeoForge.EVENT_BUS.post(interaction);
        return !interaction.isCanceled() && interaction.getUseBlock()!=net.neoforged.neoforge.common.util.TriState.FALSE;
    }
    private static void mark(ServerPlayer p,BlockPos pos){
        p.serverLevel().sendParticles(p,ParticleTypes.END_ROD,true,pos.getX()+.5,pos.getY()+1.1,pos.getZ()+.5,6,.12,.17,.12,.01);
    }
    private static void trace(ServerPlayer p,BlockPos root,boolean ping){
        var level=p.serverLevel();
        var seen=new HashSet<BlockPos>();
        var queue=new ArrayDeque<BlockPos>();
        queue.add(root);
        seen.add(root);
        int limit=Settings.traceLimit.get();
        while(!queue.isEmpty() && limit-->0){
            BlockPos pos=queue.remove();
            if(!level.hasChunkAt(pos))continue;
            boolean found=conductor(level.getBlockState(pos).getBlock());
            if(found)mark(p,pos);
            if(found || ping)for(var dir:Direction.values()){
                var next=pos.relative(dir);
                if(seen.add(next))queue.add(next);
            }
        }
        if(ping)level.getEntitiesOfClass(LivingEntity.class,new net.minecraft.world.phys.AABB(root).inflate(9),
            e->e!=p && !e.isSpectator() && !e.isInvisibleTo(p) && p.hasLineOfSight(e)).stream().limit(16).forEach(e->mark(p,e.blockPosition()));
    }
    private record Action(UUID player,BlockPos pos,BlockState expected,BlockState restore,long due){}
    private final List<Action> delayed=new ArrayList<>();
    private record Control(UUID controller,UUID mob,UUID victim,UUID previous,long end){}
    private final Map<UUID,Control> controls=new HashMap<>();
    static boolean redirect(ServerPlayer p,Mob mob,boolean hijack){
        var world=p.serverLevel();
        var state=data(world);
        if(state.controls.containsKey(mob.getUUID()))return false;
        var target=world.getEntitiesOfClass(Mob.class,mob.getBoundingBox().inflate(12),
            e->e!=mob && e instanceof Enemy && Deck.resistance(e)<100 && e.isAlive() &&
                !e.isAlliedTo(p) && !p.isAlliedTo(e) && mob.canAttack(e) && mob.hasLineOfSight(e))
            .stream().min(Comparator.comparingDouble(p::distanceToSqr)).orElse(null);
        if(target==null)return false;
        var previous=mob.getTarget();
        state.controls.put(mob.getUUID(),new Control(p.getUUID(),mob.getUUID(),target.getUUID(),
            previous==null?null:previous.getUUID(),world.getGameTime()+(hijack?120:80)));
        mob.setTarget(target);
        return true;
    }
    @SubscribeEvent public static void tick(LevelTickEvent.Post event){
        if(!(event.getLevel() instanceof ServerLevel world))return;
        var state=data(world);
        long now=world.getGameTime();
        if(now%5==0)state.controls.values().removeIf(c->{
            if(!(world.getEntity(c.mob) instanceof Mob mob))return true;
            var target=world.getEntity(c.victim);
            var owner=world.getPlayerByUUID(c.controller);
            if(now<c.end && owner!=null && owner.isAlive() && target instanceof Mob enemy && enemy.isAlive()
                && !owner.isAlliedTo(enemy) && mob.canAttack(enemy)){
                mob.setTarget(enemy);
                return false;
            }
            if(mob.getTarget()==target)mob.setTarget(c.previous!=null && world.getEntity(c.previous) instanceof LivingEntity prev &&
                prev.isAlive() && mob.canAttack(prev)?prev:null);
            return true;
        });
        state.delayed.removeIf(job->{
            if(job.due>now)return false;
            if(!world.hasChunkAt(job.pos))return job.restore==null;
            var current=world.getBlockState(job.pos);
            if(job.restore!=null){
                state.setDirty();
                if(current!=job.expected)return true;
                world.setBlock(job.pos,job.restore,3);
                if(job.restore.getBlock() instanceof LeverBlock)
                    world.updateNeighborsAt(job.pos.relative(leverDirection(job.restore)),job.restore.getBlock());
            }
            else if(!current.is(job.expected.getBlock()))return true;
            else if(world.getPlayerByUUID(job.player) instanceof ServerPlayer p && p.isAlive() &&
                p.distanceToSqr(job.pos.getCenter())<48*48 && valid(p,job.pos,Program.REPEAT))
                Deck.pulse(p,job.pos,job.expected.getBlock());
            return true;
        });
    }
    static boolean execute(ServerPlayer p,BlockPos pos,Program pr){
        var level=p.serverLevel();
        if(pr!=Program.PING && pr!=Program.LURE && level.getBlockState(pos).is(Security.CORE.get()))
            return Security.hack(p,pos,pr);
        if(pr==Program.PING || pr==Program.TRACE){trace(p,pos,pr==Program.PING);return true;}
        if(pr==Program.LURE){
            level.playSound(null,pos,Sv.sounds.get("lure").get(),net.minecraft.sounds.SoundSource.BLOCKS,1,1);
            level.getEntitiesOfClass(Mob.class,new net.minecraft.world.phys.AABB(pos).inflate(10),
                m->m instanceof Enemy && Deck.resistance(m)<100 && m.getTarget()==null && !m.isNoAi())
                .stream().limit(8).forEach(m->m.getNavigation().moveTo(pos.getX()+.5,pos.getY()+1,pos.getZ()+.5,1.1));
            return true;
        }
        if(!level.getBlockState(pos).is(Clinic.NODE.get()))return trigger(p,pos,pr);
        var state=data(level);
        int activated=0;
        // Fixed local volume. Never walk the world's entire ownership table.
        for(BlockPos cursor:BlockPos.betweenClosed(pos.offset(-5,-3,-5),pos.offset(5,3,5))){
            if(activated>=8)break;
            if(!p.getUUID().equals(state.owners.get(cursor)) || !level.hasChunkAt(cursor))continue;
            BlockPos next=cursor.immutable();
            if(!level.getBlockState(next).is(Clinic.NODE.get()) && valid(p,next,pr) && trigger(p,next,pr))activated++;
        }
        return activated>0;
    }
    private static boolean trigger(ServerPlayer p,BlockPos pos,Program pr){
        var world=p.serverLevel();
        var state=world.getBlockState(pos);
        var block=state.getBlock();
        if(pr==Program.DISABLE){
            if(block instanceof PistonBaseBlock)return state.getValue(PistonBaseBlock.EXTENDED) && Deck.pulse(p,pos,block,60);
            var property=block instanceof LeverBlock?BlockStateProperties.POWERED:BlockStateProperties.OPEN;
            if(!state.hasProperty(property)||!state.getValue(property))return false;
            var off=state.setValue(property,false);
            if(!world.setBlock(pos,off,3))return false;
            if(block instanceof LeverBlock lever)world.updateNeighborsAt(pos.relative(leverDirection(state)),block);
            data(world).setDirty();
            data(world).delayed.add(new Action(p.getUUID(),pos,off,state,world.getGameTime()+60));
            return true;
        }
        if(!Deck.pulse(p,pos,block))return false;
        if(pr==Program.REPEAT)data(world).delayed.add(new Action(p.getUUID(),pos,world.getBlockState(pos),null,world.getGameTime()+32));
        return true;
    }
    private static Direction leverDirection(BlockState s){
        return switch(s.getValue(BlockStateProperties.ATTACH_FACE)){
            case CEILING -> Direction.UP;
            case FLOOR -> Direction.DOWN;
            case WALL -> s.getValue(BlockStateProperties.HORIZONTAL_FACING).getOpposite();
        };
    }
}
