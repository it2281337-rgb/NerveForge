package dev.sv;

import dev.sv.mixin.VillagePoolAccess;
import java.util.ArrayList;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;

/** Merge data-pack entries before new village starts are computed. Never edit existing chunks. */
@EventBusSubscriber(modid="sandevistan")
final class VillageClinics {
    static final java.util.List<String> STYLES=java.util.List.of("plains","desert","savanna","taiga","snowy");
    @SubscribeEvent
    public static void register(ServerAboutToStartEvent event){
        var pools=event.getServer().registryAccess().registryOrThrow(Registries.TEMPLATE_POOL);
        for(String style:STYLES){
            String path="village/"+style+"/";
            var houses=pools.get(ResourceLocation.withDefaultNamespace(path+"houses"));
            var clinics=pools.get(Sv.id(path+"clinics"));
            if(houses==null || clinics==null || clinics.size()==0)continue;
            var target=(VillagePoolAccess)houses;
            var weights=new ArrayList<>(target.sv$weights());
            for(var pair:((VillagePoolAccess)clinics).sv$weights()){
                if(weights.contains(pair))continue;
                weights.add(pair);
                for(int i=0;i<pair.getSecond();i++)target.sv$entries().add(pair.getFirst());
            }
            target.sv$weights(weights);
            target.sv$maxSize(Integer.MIN_VALUE);
        }
    }
}
