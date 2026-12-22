package dev.sv;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

// Dedicated verification only, using the coordinates returned by /locate on seed 341.
@EventBusSubscriber(modid="sandevistan")
public final class CorpProbe {
    @SubscribeEvent public static void verify(ServerStartedEvent e){
        if(!Boolean.getBoolean("sv.corpProbe"))return;
        var l=e.getServer().overworld();
        int[][] coords={{-1328,1664},{-1616,-880},{-1568,2112},{944,1984},{272,784},{304,-384},{-2432,-784}};
        try{
            for(int i=0;i<coords.length;i++){
                String key=Corporations.SITES[i];
                var type=l.registryAccess().registryOrThrow(Registries.STRUCTURE).get(Sv.id(key));
                var chunk=l.getChunk(coords[i][0]>>4,coords[i][1]>>4,ChunkStatus.STRUCTURE_STARTS);
                var start=chunk.getStartForStructure(type);
                if(start==null || !start.isValid())throw new AssertionError(key);
                int sites=0,loot=0;
                for(var piece:start.getPieces()){
                    var box=piece.getBoundingBox();
                    for(var pos:BlockPos.betweenClosed(box.minX(),box.minY(),box.minZ(),box.maxX(),box.maxY(),box.maxZ())){
                        var tile=l.getBlockEntity(pos);
                        if(tile instanceof Security sec && sec.site==i)sites++;
                        if(tile instanceof ChestBlockEntity chest && chest.getLootTable()!=null &&
                           chest.getLootTable().location().equals(Sv.id("chests/corp/"+key)))loot++;
                    }
                }
                System.out.println("SV SITE "+key+" pieces="+start.getPieces().size()+" sites="+sites+" loot="+loot);
                if(sites!=1 || loot<1 || loot+1!=start.getPieces().size())throw new AssertionError(key);
            }
            System.out.println("SV FACILITIES PASS");
        }finally{e.getServer().halt(false);}
    }
}
