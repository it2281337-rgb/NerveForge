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
    static void apply(LivingEntity e,int ticks){
        end.put(e,e.level().getGameTime()+ticks);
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
