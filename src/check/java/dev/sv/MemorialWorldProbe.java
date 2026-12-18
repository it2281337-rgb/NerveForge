package dev.sv;

import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.StructureTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.BuiltinStructureSets;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/** Optional dedicated dev-server test (-Pchecks, JVM property sv.probeVillage=true). Only use a fresh test world. */
@EventBusSubscriber(modid="sandevistan")
public final class MemorialWorldProbe {
    @SubscribeEvent public static void onStart(ServerStartedEvent event){
        if(!Boolean.getBoolean("sv.probeVillage") || !event.getServer().isDedicatedServer())return;
        var server=event.getServer();
        try { search(server.overworld()); }
        finally { server.halt(false); }
    }

    private static void search(ServerLevel level){
        var villages=level.registryAccess().registryOrThrow(Registries.STRUCTURE_SET)
            .getOrThrow(BuiltinStructureSets.VILLAGES);
        var placement=(RandomSpreadStructurePlacement)villages.placement();
        var structures=level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        int attempts=0;
        for(int i=0;i<500;i++){
            // Only generate plausible starts. Never call Feature.place or write any blocks here.
            var origin=placement.getPotentialStructureChunk(level.getSeed(),(i%21-10)*placement.spacing(),
                (i/21-10)*placement.spacing());
            var rng=RandomSource.create(level.getSeed() ^ origin.toLong() ^ 0x68696c6c73696465L);
            if(rng.nextInt(5)!=0)continue;
            var raw=level.getChunk(origin.x,origin.z,ChunkStatus.STRUCTURE_STARTS);
            for(var entry:raw.getAllStarts().entrySet()){
                if(!structures.wrapAsHolder(entry.getKey()).is(StructureTags.VILLAGE))continue;
                var start=entry.getValue();
                if(!start.isValid())continue;
                var options=start.getBoundingBox().intersectingChunks().filter(c->{
                    int x=c.getMiddleBlockX(),z=c.getMiddleBlockZ();
                    return start.getPieces().stream().anyMatch(piece->piece.getBoundingBox().intersects(x-17,z-17,x+17,z+17));
                }).toList();
                var candidate=options.get(rng.nextInt(options.size()));
                System.out.println("SV VILLAGE start="+origin+" inspect="+candidate);
                var decorated=level.getChunk(candidate.x,candidate.z,ChunkStatus.FEATURES);
                for(var pos:decorated.getBlockEntitiesPos()){
                    if(!(decorated.getBlockEntity(pos) instanceof ChestBlockEntity chest)
                        || !Memorial.LOOT.equals(chest.getLootTable()))continue;
                    if(!decorated.getBlockState(pos.above()).is(Blocks.COARSE_DIRT)
                        || !decorated.getBlockState(pos.above(2)).is(Blocks.POPPY))throw new AssertionError("cover");
                    for(var piece:start.getPieces())
                        if(piece.getBoundingBox().isInside(pos.above()))throw new AssertionError("building");
                    System.out.println("SV NATURAL MEMORIAL PASS seed="+level.getSeed()+" start="+origin+
                        " chest="+pos+" loot="+chest.getLootTable().location());
                    return;
                }
                if(++attempts>=10)throw new AssertionError("no memorial in eligible village chunks");
            }
        }
        throw new AssertionError("no eligible village start");
    }
}