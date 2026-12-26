package dev.sv;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.gametest.framework.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("sandevistan")
@PrefixGameTestTemplate(false)
public class BalanceChecks {
    // Deterministic tick replay. No movement, potions, armor wear or random faults.
    @GameTest(template="room",batch="balance")
    public static void bench(GameTestHelper h){
        var level=h.getLevel();
        var pos=h.absolutePos(new net.minecraft.core.BlockPos(4,2,3));
        for(int z=0;z<=3;z++)for(int y=0;y<3;y++)level.removeBlock(pos.offset(0,y,z),false);
        for(int k=1;k<=3;k++){
            var p=new FakePlayer(level,new GameProfile(UUID.randomUUID(),"NF_bench"));
            p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            var mob=Agent.TYPES.get(1).get().create(level);
            try{
                p.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,0,0);
                p.setYRot(0);p.setXRot(0);
                var d=Sv.data(p);
                d.put("slot_arms",BodySlot.ARMS.item(k).getDefaultInstance().save(p.registryAccess()));
                var a=Sv.user(p).arms;
                a.handle(p,Arms.TOGGLE);
                mob.moveTo(p.getX(),p.getY(),p.getZ()+2,180,0);
                mob.setNoAi(true);
                mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
                mob.setHealth(200);
                h.assertTrue(level.addFreshEntity(mob),"spawn guard");
                h.assertTrue(p.hasLineOfSight(mob),"unobstructed test lane");
                int hits=0,kill=0;
                for(int t=1;t<=300;t++){
                    a.tick(p);
                    if(k==3 && (t-7)%30==0)a.handle(p,Arms.CHARGE);
                    if(t<7 || (k==3?(t-27)%30!=0:(t-7)%(k==1?12:16)!=0))continue;
                    mob.invulnerableTime=0;
                    a.handle(p,Arms.HIT);hits++;
                    if(200-mob.getHealth()>=60){kill=t;break;}
                }
                h.assertTrue(kill>0,"arm benchmark "+k);
                System.out.println("ARM_BENCH "+k+" hits="+hits+" ticks="+kill);
            }finally{mob.discard();Sv.remove(p);}
        }
        for(int model=1;model<=6;model++){
            var p=new FakePlayer(level,new GameProfile(UUID.randomUUID(),"NF_thermal"));
            try{
                var d=Sv.data(p);
                d.putInt("level",60);
                d.put("slot_spine",BodySlot.SPINE.item(model).getDefaultInstance().save(p.registryAccess()));
                var c=Sv.user(p).cycle;
                var stats=Chrome.stats(p);
                int active=0,uses=0;
                for(int t=1;t<=1200;t++){
                    if(!c.running && c.heat==0 && c.start()){Neural.use(p,BodySlot.SPINE,10);uses++;}
                    if(c.running)active++;
                    c.advance(stats);
                    if(c.running && c.heat>=70)c.stop(stats);
                    neural(p,c,t);
                }
                if(c.running)c.stop(stats);
                double stress=Neural.stress(p);
                int elapsed=0;
                while((Neural.stress(p)>0 || c.heat>0) && elapsed<4000){
                    c.advance(stats);neural(p,c,1200+(++elapsed));
                }
                h.assertTrue(elapsed<4000 && uses>0,"thermal benchmark "+model);
                System.out.printf(java.util.Locale.ROOT,"FIELD_BENCH %d %.4f %d %d %.2f %d%n",model,stats.speed(),active,uses,stress,elapsed);
            }finally{Sv.remove(p);}
        }
        h.succeed();
    }
    private static void neural(ServerPlayer p,Cycle c,int t){Neural.tick(p,c,t);}
}
