package dev.sv;

import java.util.List;
import java.util.ArrayList;
import java.util.Comparator;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** Only an on/off switch travels upstream. The server chooses and validates the target. */
final class Scan {
    record Toggle(boolean active) implements CustomPacketPayload {
        static final Type<Toggle> ID=new Type<>(Sv.id("scanner"));
        public Type<Toggle> type(){return ID;}
    }
    record Result(int entity,BlockPos pos,float health,float maxHealth,int armor,List<String> effects,int implants,int resist,int upload,List<String> modules)
            implements CustomPacketPayload {
        Result(int entity,BlockPos pos,float hp,float max,int armor,List<String> effects,int implants){
            this(entity,pos,hp,max,armor,effects,implants,0,-1,List.of());
        }
        static final Type<Result> ID=new Type<>(Sv.id("analysis"));
        public Type<Result> type(){return ID;}
        Result(FriendlyByteBuf b){
            this(b.readInt(),b.readBlockPos(),b.readFloat(),b.readFloat(),b.readVarInt(),b.readList(buf->buf.readUtf()),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readList(buf->buf.readUtf()));
        }
        void write(FriendlyByteBuf b){
            b.writeInt(entity); b.writeBlockPos(pos); b.writeFloat(health); b.writeFloat(maxHealth);
            b.writeVarInt(armor); b.writeCollection(effects,(buf,s)->buf.writeUtf(s)); b.writeVarInt(implants);
            b.writeVarInt(resist);b.writeVarInt(upload);b.writeCollection(modules,(buf,id)->buf.writeUtf(id));
        }
    }

    static void register(PayloadRegistrar r){
        r.playToServer(Toggle.ID,StreamCodec.of((buf,t)->buf.writeBoolean(t.active()),buf->new Toggle(buf.readBoolean())),
            (t,c)->{
                ServerPlayer p=(ServerPlayer)c.player();
                var user=Sv.user(p);
                user.scanning=t.active() && enabled(p);
                if(!user.scanning)user.focus.id=-1;
            });
        r.playToClient(Result.ID,StreamCodec.ofMember(Result::write,Result::new),(data,c)->EyeClient.receive(data));
    }
    static boolean enabled(ServerPlayer p){
        return !Neural.offline(p,BodySlot.EYES) && !Sv.jammed(p) && p.isAlive() && !p.isRemoved() && !p.isSpectator() && BodySlot.EYES.occupied(p);
    }
    static void tick(ServerPlayer p,Sv.User u){
        if(!u.scanning || !enabled(p)){u.scanning=false;u.focus.id=-1;return;}
        if((p.getServer().getTickCount()+p.getId())%4!=0)return;
        var upload=u.deck.locked();
        // Keep the scanner on the same host until the deck releases it.
        var result=upload==null?acquire(p,u.focus):choose(p,u.focus,(EyeStats.of(Progress.mask(p)).range()+(Corporations.fitted(p,BodySlot.EYES,4)?8:0)),
            e->e==upload,upload,true);
        PacketDistributor.sendToPlayer(p,result);
    }

    static final class Focus {
        private int id=-1, lastSeen;
        void seed(Focus other){
            id=other.id;
            lastSeen=other.lastSeen;
        }
        void reset(){id=-1;lastSeen=0;}
    }
    private record Candidate(Entity entity,double score,Vec3 sight,boolean grace){}
    private static boolean eligible(Entity e,Player p){
        return e.isAlive() && !e.isSpectator() && !e.isInvisibleTo(p) &&
            (e instanceof LivingEntity && e.isPickable() ||
             e instanceof ItemEntity item && !item.getItem().isEmpty());
    }
    // Keep an old lock briefly, but never bypass the range, visibility or occlusion tests.
    static Result acquire(ServerPlayer p,Focus focus){
        return choose(p,focus,(EyeStats.of(Progress.mask(p)).range()+(Corporations.fitted(p,BodySlot.EYES,4)?8:0)),e->true,null,true);
    }
    static int host(ServerPlayer p,Focus focus,int range,java.util.function.Predicate<Entity> allowed,LivingEntity pinned){
        return choose(p,focus,range,allowed,pinned,false).entity();
    }
    private static Result choose(ServerPlayer p,Focus focus,int range,java.util.function.Predicate<Entity> allowed,
                                 LivingEntity pinned,boolean details){
        int now=p.getServer().getTickCount();
        var eye=p.getEyePosition();
        var direction=p.getViewVector(1);
        var ray=direction.scale(range);
        var end=eye.add(ray);
        var world=p.serverLevel();
        var block=world.clip(new ClipContext(eye,end,ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
        var prior=focus.id<0?null:world.getEntity(focus.id);
        List<Entity> nearby;
        if(pinned!=null){
            // Do not search for or substitute a neighbour during an upload.
            nearby=eligible(pinned,p) && allowed.test(pinned)?List.of(pinned):List.of();
        }else{
            nearby=world.getEntities(p,p.getBoundingBox().expandTowards(ray).inflate(2),e->eligible(e,p) && allowed.test(e));
            if(prior!=null && prior!=p && eligible(prior,p) && allowed.test(prior) && !nearby.contains(prior))nearby.add(prior);
        }
        var candidates=new ArrayList<Candidate>();
        for(var e:nearby){
            var box=e.getBoundingBox();
            var center=box.getCenter();
            var offset=center.subtract(eye);
            double along=offset.dot(direction);
            if(along<=0 || box.distanceToSqr(eye)>range*range)continue;
            var direct=box.clip(eye,block.getLocation());
            if(direct.isPresent() || box.contains(eye)){
                var contact=direct.orElse(eye);
                candidates.add(new Candidate(e,eye.distanceToSqr(contact),contact,false));
                continue;
            }
            boolean sticky=e==prior;
            // Distance-dependent cone with a wider retention region and extra lift for bobbing loot.
            double pad=Math.min(1.3,.19+along*.029)*(sticky?1.52:1);
            var outline=e instanceof ItemEntity?box.expandTowards(0,.32,0):box;
            double error=outline.distanceToSqr(eye.add(direction.scale(along)));
            boolean grace=error>pad*pad;
            if(grace && (!sticky || now-focus.lastSeen>7))continue;
            if(offset.lengthSqr()>range*range)continue;
            double score=(grace?5000:2500)+error/(pad*pad)+along*.006-(sticky?.36:0);
            candidates.add(new Candidate(e,score,center,grace));
        }
        candidates.sort(Comparator.comparingDouble(Candidate::score).thenComparingInt(c->c.entity().getId()));
        for(int i=0;i<Math.min(8,candidates.size());i++){
            var candidate=candidates.get(i);
            if(world.clip(new ClipContext(eye,candidate.sight(),ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p))
                    .getType()!=HitResult.Type.MISS)continue;
            var chosen=candidate.entity();
            focus.id=chosen.getId();
            if(!candidate.grace())focus.lastSeen=now;
            if(details && chosen instanceof LivingEntity living)return describe(living);
            // Minecraft already synchronizes the item stack and its custom components to tracking clients.
            return new Result(chosen.getId(),chosen.blockPosition(),0,0,0,List.of(),0);
        }
        focus.id=-1;
        return new Result(block.getType()==HitResult.Type.MISS?-2:-1,block.getBlockPos(),0,0,0,List.of(),0);
    }

    // Redstone remains strictly ray-targeted. Scanning loot never steals a block activation.
    static Result trace(ServerPlayer p){
        return trace(p,(EyeStats.of(Progress.mask(p)).range()+(Corporations.fitted(p,BodySlot.EYES,4)?8:0)));
    }
    static Result trace(ServerPlayer p,int range){
        var from=p.getEyePosition();
        var end=from.add(p.getViewVector(1).scale(range));
        var world=p.serverLevel();
        var hit=world.clip(new ClipContext(from,end,ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
        var to=hit.getLocation();
        var target=ProjectileUtil.getEntityHitResult(p,from,to,p.getBoundingBox().expandTowards(to.subtract(from)).inflate(1),
            e->e instanceof LivingEntity && e.isAlive() && e.isPickable() && !e.isSpectator() && !e.isInvisibleTo(p),
            from.distanceToSqr(to));
        if(target!=null && target.getEntity() instanceof LivingEntity living)return describe(living);
        return new Result(hit.getType()==HitResult.Type.MISS?-2:-1,hit.getBlockPos(),0,0,0,List.of(),0);
    }

    private static Result describe(LivingEntity living){
            var modules=new java.util.ArrayList<String>();
            int implants=0;
            if(living instanceof Player other){
                for(var slot:BodySlot.values()){
                    int kind=slot.kind(other);
                    if(kind>0)modules.add(slot.item(kind).getDescriptionId());
                }
                if(BodySlot.SPINE.occupied(other))implants|=1;
                if(BodySlot.EYES.occupied(other))implants|=2;
                if(BodySlot.DECK.occupied(other))implants|=4;
                if(BodySlot.ARMS.occupied(other))implants|=8;
                if(BodySlot.LEGS.occupied(other))implants|=16;
                if(BodySlot.BERSERK.occupied(other))implants|=32;
                if(BodySlot.BLOOD.occupied(other))implants|=64;
                if(BodySlot.SKIN.occupied(other))implants|=128;
                if(BodySlot.SKELETON.occupied(other))implants|=256;
                if(BodySlot.NERVES.occupied(other))implants|=512;
            }
            return new Result(living.getId(),living.blockPosition(),living.getHealth(),living.getMaxHealth(),
                living.getArmorValue(),living.getActiveEffects().stream().map(e->e.getEffect().value().getDescriptionId())
                    .sorted().limit(32).toList(),implants,Deck.resistance(living),
                living instanceof ServerPlayer player?Sv.user(player).deck.uploading():-1,List.copyOf(modules));
    }
}
