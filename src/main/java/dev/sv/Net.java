package dev.sv;

import java.util.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

final class Net {
    record Toggle() implements CustomPacketPayload {
        static final Type<Toggle> ID=new Type<>(Sv.id("toggle"));
        public Type<Toggle> type(){return ID;}
    }
    record Field(int owner, Vec3 point, int radius, boolean pulse, boolean active, double speed) {
        Field(FriendlyByteBuf b) {
            this(b.readVarInt(),b.readVec3(),b.readVarInt(),b.readBoolean(),b.readBoolean(),b.readDouble());
        }
        void write(FriendlyByteBuf b) {
            b.writeVarInt(owner); b.writeVec3(point); b.writeVarInt(radius);
            b.writeBoolean(pulse); b.writeBoolean(active); b.writeDouble(speed);
        }
    }
    record Frame(int state,float heat,int remaining,float progress,int cooldown,int lock,int shock,List<Field> fields)
        implements CustomPacketPayload {
        static final Type<Frame> ID=new Type<>(Sv.id("frame"));
        Frame(FriendlyByteBuf b){
            this(b.readByte(),b.readFloat(),b.readVarInt(),b.readFloat(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readList(Field::new));
        }
        void write(FriendlyByteBuf b){
            b.writeByte(state); b.writeFloat(heat); b.writeVarInt(remaining);
            b.writeFloat(progress); b.writeVarInt(cooldown); b.writeVarInt(lock); b.writeVarInt(shock); b.writeCollection(fields,(buf,f)->f.write(buf));
        }
        public Type<Frame> type(){return ID;}
    }
    record Action(int operation,long revision) implements CustomPacketPayload {
        static final Type<Action> ID=new Type<>(Sv.id("action"));
        Action(FriendlyByteBuf b){this(b.readInt(),b.readLong());}
        void write(FriendlyByteBuf b){b.writeInt(operation); b.writeLong(revision);}
        public Type<Action> type(){return ID;}
    }
    record Appearance(UUID player, int gear,int motion) implements CustomPacketPayload {
        static final Type<Appearance> ID=new Type<>(Sv.id("appearance"));
        Appearance(FriendlyByteBuf b){this(b.readUUID(),b.readVarInt(),b.readUnsignedByte());}
        void write(FriendlyByteBuf b){b.writeUUID(player); b.writeVarInt(gear); b.writeByte(motion);}
        public Type<Appearance> type(){return ID;}
    }
    record Notice(String key) implements CustomPacketPayload {
        static final Type<Notice> ID=new Type<>(Sv.id("notice"));
        Notice(FriendlyByteBuf b){this(b.readUtf());}
        void write(FriendlyByteBuf b){b.writeUtf(key);}
        public Type<Notice> type(){return ID;}
    }
    record Profile(int level,int points,java.util.Set<String> mask,double xp,double need,boolean installed,
                   boolean eyes,int lenses,boolean deck,int arms,int legs,int jam,Map<String,Integer> inventory,boolean clinic,int available,Stats baseStats,long revision,boolean open,boolean operated)
            implements CustomPacketPayload {
        static final Type<Profile> ID=new Type<>(Sv.id("profile"));
        EyeStats optics(){return EyeStats.of(mask,inventory.containsKey("kiroshi"));}
        Stats stats(){return forSpine(kind(BodySlot.SPINE));}
        Stats forSpine(int k){return k>0?Chrome.of(BodySlot.SPINE.item(k)).tune(baseStats):baseStats;}
        int kind(BodySlot slot){return inventory.getOrDefault("slot_"+slot.id(),0);}
        int stock(BodySlot slot,int k){
            if(slot==BodySlot.SPINE && k==1)return available;
            if(slot==BodySlot.EYES)return lenses;
            return inventory.getOrDefault(slot.variant(k),0);
        }
        Profile(FriendlyByteBuf b){
            this(b.readVarInt(),b.readVarInt(),Set.copyOf(b.readList(buf->buf.readUtf())),b.readDouble(),b.readDouble(),
                b.readBoolean(),b.readBoolean(),b.readVarInt(),b.readBoolean(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readMap(buf->buf.readUtf(),buf->buf.readVarInt()),b.readBoolean(),b.readVarInt(),
                new Stats(b.readVarInt(),b.readDouble(),b.readVarInt(),b.readVarInt(),b.readDouble(),
                    b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt()),
                b.readLong(),b.readBoolean(),b.readBoolean());
        }
        void write(FriendlyByteBuf b){
            b.writeVarInt(level); b.writeVarInt(points); b.writeCollection(mask,(buf,id)->buf.writeUtf(id));
            b.writeDouble(xp); b.writeDouble(need);
            b.writeBoolean(installed); b.writeBoolean(eyes); b.writeVarInt(lenses);
            b.writeBoolean(deck); b.writeVarInt(arms); b.writeVarInt(legs); b.writeVarInt(jam); b.writeMap(inventory,(buf,id)->buf.writeUtf(id),(buf,n)->buf.writeVarInt(n)); b.writeBoolean(clinic); b.writeVarInt(available);
            b.writeVarInt(baseStats.duration()); b.writeDouble(baseStats.gain()); b.writeVarInt(baseStats.cooldown());
            b.writeVarInt(baseStats.radius()); b.writeDouble(baseStats.speed()); b.writeVarInt(baseStats.fade());
            b.writeVarInt(baseStats.penalty()); b.writeVarInt(baseStats.weak()); b.writeVarInt(baseStats.nausea());
            b.writeVarInt(baseStats.slow()); b.writeVarInt(baseStats.lock());
            b.writeLong(revision); b.writeBoolean(open); b.writeBoolean(operated);
        }
        public Type<Profile> type(){return ID;}
    }
    static void register(RegisterPayloadHandlersEvent event){
        var r=event.registrar("17");
        Practice.register(r); Arms.register(r); Deck.register(r); Legs.register(r);
        Scan.register(r); Physiology.network(r);
        r.playToServer(Action.ID,StreamCodec.ofMember(Action::write,Action::new),(p,c)->Surgery.handle((ServerPlayer)c.player(),p));
        r.playToClient(Profile.ID,StreamCodec.ofMember(Profile::write,Profile::new),(p,c)->Client.receive(p));
        r.playToClient(Appearance.ID,StreamCodec.ofMember(Appearance::write,Appearance::new),(p,c)->Client.appearance(p));
        r.playToClient(Notice.ID,StreamCodec.ofMember(Notice::write,Notice::new),(p,c)->Client.notifyError(p.key()));
        r.playToServer(Toggle.ID,StreamCodec.unit(new Toggle()),(p,c)->Sv.toggle((ServerPlayer)c.player()));
        r.playToClient(Frame.ID,StreamCodec.ofMember(Frame::write,Frame::new),(p,c)->Client.receive(p));
    }
}
