package dev.sv;

import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.phys.*;
import net.minecraft.sounds.SoundSource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.*;
import java.util.*;

final class Security extends BlockEntity {
    static final DeferredBlock<Core> CORE=Clinic.BLOCKS.registerBlock("security_core",Core::new,
        BlockBehaviour.Properties.of().strength(4,8).lightLevel(s->8).noOcclusion());
    static final DeferredItem<BlockItem> ITEM=Sv.ITEMS.registerSimpleBlockItem(CORE);
    private static final DeferredRegister<BlockEntityType<?>> TYPES=DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE,"sandevistan");
    static final DeferredHolder<BlockEntityType<?>,BlockEntityType<Security>> TYPE=TYPES.register("security_core",()->
        BlockEntityType.Builder.of(Security::new,CORE.get()).build(null));
    static void register(IEventBus bus){TYPES.register(bus);}
    static final class Core extends Block implements EntityBlock {
        Core(Properties p){super(p);}
        @Override public BlockEntity newBlockEntity(BlockPos pos,BlockState s){return new Security(pos,s);}
        @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l,BlockState s,BlockEntityType<T> type){
            return l.isClientSide || type!=TYPE.get()?null:(level,pos,state,be)->{
                var sensor=(Security)be;
                if(sensor.off || sensor.site<0)return;
                // LevelMixin admits only local time pulses. Never sample world time modulo a second.
                sensor.clock=advanceClock(sensor.clock);
                if(sensor.clock%10==0)sensor.update((ServerLevel)level);
            };
        }
        @Override protected InteractionResult useWithoutItem(BlockState s,Level level,BlockPos pos,Player player,BlockHitResult hit){
            if(player instanceof ServerPlayer p && level.getBlockEntity(pos) instanceof Security sec && p.mayBuild() && level.mayInteract(p,pos)){
                if(sec.off || sec.site<0)Corporations.say(p,"offline");
                else if(p.isShiftKeyDown()){
                    if(sec.operator==null || sec.operator.equals(p.getUUID())){
                        if(sec.operator==null){sec.operator=p.getUUID();sec.start=level.getGameTime();sec.raise(2);}
                        Corporations.say(p,"hold",(Settings.bypassTime.get()+19)/20);
                    }else Corporations.say(p,"busy");
                }else Corporations.say(p,"info",Corporations.tr("site"+sec.site),sec.alarm);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
    }
    int site=-1,alarm;
    // One bit per successfully spawned guard. Failed locations retry at most every 5 s.
    private int guards;
    private long retryAt,nextMark;
    boolean off;
    private UUID operator;
    private long start,lastContact;
    private int clock;
    static int advanceClock(int value){return (value+1)%20;}
    Security(BlockPos pos,BlockState state){
        super(TYPE.get(),pos,state);
        clock=Math.floorMod(pos.asLong(),20);
    }
    @Override protected void saveAdditional(CompoundTag t,HolderLookup.Provider r){
        super.saveAdditional(t,r);
        t.putInt("site",site);t.putInt("alarm",alarm);t.putInt("guards",guards);
        t.putLong("retryAt",retryAt);
        t.putBoolean("off",off);t.putLong("last",lastContact);
    }
    @Override protected void loadAdditional(CompoundTag t,HolderLookup.Provider r){
        super.loadAdditional(t,r);
        site=t.contains("site")?Math.clamp(t.getInt("site"),-1,6):-1;
        alarm=Math.clamp(t.getInt("alarm"),0,3);
        int legacy=t.getInt("waves");
        guards=t.contains("guards")?t.getInt("guards")&7:((legacy&1)*3 | (legacy&2)*2);
        retryAt=t.getLong("retryAt");
        off=t.getBoolean("off");lastContact=t.getLong("last");
    }
    private void sound(String id){
        level.playSound(null,worldPosition,Sv.sounds.get(id).get(),SoundSource.BLOCKS,.7f,1);
    }
    void raise(int by){
        if(off || site<0)return;
        int previous=alarm;alarm=Math.min(3,alarm+by);lastContact=level.getGameTime();
        if(alarm!=previous)sound("alarm");
        setChanged();
    }
    private List<ServerPlayer> local(ServerLevel l){
        return l.getEntitiesOfClass(ServerPlayer.class,new AABB(worldPosition).inflate(Math.max(16,Settings.detectRadius.get()+1)),p->!p.isSpectator() && p.isAlive());
    }
    static boolean hack(ServerPlayer p,BlockPos pos,Deck.Program program){
        if(!(p.serverLevel().getBlockEntity(pos) instanceof Security s) || s.off || s.site<0)return false;
        if(program==Deck.Program.TRACE){
            Corporations.say(p,"info",Corporations.tr("site"+s.site),s.alarm);
            return true;
        }
        if(program==Deck.Program.DISABLE){s.shutdown(p);return true;}
        if(program==Deck.Program.SWITCH){s.raise(1);s.unlock(p);return true;}
        return false;
    }
    private void unlock(ServerPlayer player){
        var l=player.serverLevel();
        for(Direction dir:Direction.Plane.HORIZONTAL){
            var door=worldPosition.relative(dir,8);
            if(!l.hasChunkAt(door) || !l.getBlockState(door).is(Blocks.IRON_DOOR))continue;
            var lever=door.relative(dir);
            for(Direction side:List.of(dir.getClockWise(),dir.getCounterClockWise())){
                var at=lever.relative(side).above();
                if(l.hasChunkAt(at) && l.getBlockState(at).is(Blocks.LEVER) && !l.getBlockState(at).getValue(LeverBlock.POWERED)){
                    ((LeverBlock)Blocks.LEVER).pull(l.getBlockState(at),l,at,player);
                }
            }
        }
    }
    private void shutdown(ServerPlayer p){
        operator=null;off=true;alarm=0;setChanged();sound("override");
        var l=p.serverLevel();unlock(p);
        Corporations.say(p,"offline");
        Contracts.objective(p,2);
        for(var member:local(l))if(member!=p && member.distanceToSqr(p)<144)Contracts.objective(member,2);
    }
    private boolean sees(ServerPlayer p){
        Vec3 origin=worldPosition.getCenter().add(0,.64,0);
        int radius=Settings.detectRadius.get();
        return p.distanceToSqr(origin)<radius*radius && level.clip(new ClipContext(origin,p.getEyePosition(),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getType()==HitResult.Type.MISS;
    }
    private void update(ServerLevel l){
        if(off || site<0)return;
        long now=l.getGameTime();
        if(operator!=null){
            var p=l.getPlayerByUUID(operator);
            if(!(p instanceof ServerPlayer user) || !p.isAlive() || p.isSpectator() || !p.isShiftKeyDown() ||
                !p.mayBuild() || !l.mayInteract(p,worldPosition) || !worldPosition.closerToCenterThan(p.position(),3) || !sees(user))operator=null;
            else if(now-start>=Settings.bypassTime.get()){shutdown(user);return;}
            else Corporations.say(user,"progress",(now-start)*100/Settings.bypassTime.get());
        }
        if(clock!=0)return;
        var players=local(l);
        boolean alert=false;
        for(var p:players){
            if(!sees(p))continue;
            if(!Sv.data(p).getBoolean("corp_discovered")){
                Corporations.award(p,"discover");
                Sv.data(p).putBoolean("corp_discovered",true);
            }
            Contracts.objective(p,1);
            if(p.isCreative() || p.isInvisible() || p.isShiftKeyDown() && p.distanceToSqr(worldPosition.getCenter())>9)continue;
            alert=true;
        }
        if(alert){
            if(alarm==0 || alarm<3 && now-lastContact>=60)raise(1);
            if(alarm==3 && now-lastContact>100){lastContact=now;setChanged();}
        }else if(alarm>0 && now-lastContact>=Settings.alarmReset.get()){alarm=0;setChanged();}
        if(alarm==0 || !alert && players.stream().noneMatch(p->!p.isCreative()))return;
        reinforce(l);
        if(alert && alarm>=3 && now>=nextMark){
            nextMark=now+60;
            for(var p:players)if(!p.isCreative() && !p.isInvisible() && sees(p)){
                Sv.effect(p,net.minecraft.world.effect.MobEffects.GLOWING,1,70);
                Corporations.say(p,"alarm",alarm);
            }
        }
    }
    void reinforce(ServerLevel l){
        if(off || alarm==0 || site<0 || l.getDifficulty()==Difficulty.PEACEFUL || l.getGameTime()<retryAt)return;
        int required=(site==4?1:3) | (alarm>=3?4:0);
        int missing=required & ~guards;
        if(missing==0)return;
        if((missing&1)!=0 && spawn(l,site==0?0:site==4?3:1,-2,1))guards|=1;
        if((missing&2)!=0 && spawn(l,site==2||site==6?3:2,2,-1))guards|=2;
        if((missing&4)!=0 && spawn(l,site==1||site==4?0:2,1,2))guards|=4;
        retryAt=(guards&required)==required?0:l.getGameTime()+100;
        setChanged();
    }
    private boolean spawn(ServerLevel l,int kind,int dx,int dz){
        var pos=worldPosition.offset(dx,kind==2?2:0,dz);
        if(!l.hasChunkAt(pos))return false;
        var mob=Agent.TYPES.get(kind).get().create(l);
        if(mob==null)return false;
        mob.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,l.random.nextFloat()*360,0);
        mob.home(worldPosition);
        return l.noCollision(mob) && l.addFreshEntity(mob);
    }
}
