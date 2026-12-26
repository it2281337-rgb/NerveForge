package dev.sv;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

@EventBusSubscriber(modid="sandevistan")
public final class GorillaStun {
    private static final java.util.Map<LivingEntity,Long> end=new java.util.WeakHashMap<>();
    static boolean apply(LivingEntity e,int ticks){
        if(!(e instanceof net.minecraft.world.entity.monster.Enemy) || !e.isAlive())return false;
        long now=e.level().getGameTime();
        if(e.getPersistentData().getLong("nf_control_ready")>now)return false;
        e.getPersistentData().putLong("nf_control_ready",now+ticks+CombatConfig.immune.get());
        end.put(e,now+ticks);
        return true;
    }
    @SubscribeEvent public static void tick(EntityTickEvent.Pre event){
        if(!(event.getEntity() instanceof LivingEntity e) || !(e.level() instanceof ServerLevel world) || end.isEmpty())return;
        Long until=end.get(e);
        if(until==null)return;
        long remaining=until-world.getGameTime();
        if(remaining<=0 || !e.isAlive()){end.remove(e);return;}
        if(remaining%4==0)world.sendParticles(ParticleTypes.ELECTRIC_SPARK,e.getX(),e.getEyeY()+.2,e.getZ(),3,.2,.08,.2,.01);
        event.setCanceled(true);
    }
}
