package dev.sv;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.tags.StructureTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.storage.loot.LootTable;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Late, chunk-local decoration. No chunk-load listener, retrogen or persistent world index. */
final class Memorial extends Feature<NoneFeatureConfiguration> {
    static final ResourceKey<LootTable> LOOT=ResourceKey.create(Registries.LOOT_TABLE,Sv.id("chests/memorial"));
    private Memorial(){super(NoneFeatureConfiguration.CODEC);}
    static void register(IEventBus bus){
        DeferredRegister<Feature<?>> features=DeferredRegister.create(Registries.FEATURE,"sandevistan");
        features.register("memorial", Memorial::new);
        features.register(bus);
    }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx){
        WorldGenLevel level=ctx.level();
        if(!(level instanceof WorldGenRegion region)){
            // Explicit operator /place feature. Natural placement always goes through the checks below.
            return build(level,ctx.origin().below(),Direction.NORTH,ctx.random().nextLong());
        }
        ChunkPos chunk=region.getCenter();
        var refs=region.getChunk(chunk.x,chunk.z).getAllReferences();
        if(refs.isEmpty())return false;
        var registry=level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        var manager=region.getLevel().structureManager().forWorldGenRegion(region);
        var villages=manager.startsForStructure(chunk,s->registry.wrapAsHolder(s).is(StructureTags.VILLAGE));
        for(var start:villages){
            if(!start.isValid())continue;
            // Each intersecting chunk independently chooses the same candidate, even with parallel generation.
            var rng=random(region.getSeed(),start.getChunkPos());
            if(!chunk.equals(candidate(start,rng)))continue;
            var structures=manager.startsForStructure(chunk,s->true);
            int offset=rng.nextInt(144);
            for(int i=0;i<144;i++){
                // 61 is coprime to 12*12. Visit each interior column at most once.
                int column=(offset+i*61)%144;
                int x=chunk.getBlockX(2+column%12),z=chunk.getBlockZ(2+column/12);
                if(!clearOfBuildings(structures,x,z))continue;
                int y=level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z)-1;
                if(Math.abs(y-start.getPieces().getFirst().getBoundingBox().minY())>22)continue;
                int turn=rng.nextInt(4);
                for(int d=0;d<2;d++){
                    Direction direction=Direction.from2DDataValue((turn+d)%4);
                    if(build(level,new BlockPos(x,y,z),direction,rng.nextLong()))return true;
                }
            }
        }
        return false;
    }

    static RandomSource random(long seed,ChunkPos pos){
        return RandomSource.create(seed ^ pos.toLong() ^ 0x68696c6c73696465L);
    }
    static ChunkPos candidate(StructureStart start,RandomSource rng){
        if(rng.nextInt(5)!=0)return null;
        var options=start.getBoundingBox().intersectingChunks().filter(c->{
            int x=c.getMiddleBlockX(),z=c.getMiddleBlockZ();
            return start.getPieces().stream().anyMatch(piece->piece.getBoundingBox().intersects(x-17,z-17,x+17,z+17));
        }).toList();
        return options.isEmpty()?null:options.get(rng.nextInt(options.size()));
    }
    private static boolean clearOfBuildings(Iterable<StructureStart> structures,int x,int z){
        for(var start:structures)for(var piece:start.getPieces())
            if(piece.getBoundingBox().intersects(x-2,z-2,x+2,z+2))return false;
        return true;
    }

    private static boolean surface(BlockState b){
        return b.is(Blocks.GRASS_BLOCK) || b.is(Blocks.DIRT) || b.is(Blocks.COARSE_DIRT)
            || b.is(Blocks.PODZOL) || b.is(Blocks.SAND) || b.is(Blocks.RED_SAND) || b.is(Blocks.MYCELIUM);
    }
    private static boolean soil(BlockState b){
        return surface(b) || b.is(Blocks.STONE) || b.is(Blocks.SANDSTONE) || b.is(Blocks.RED_SANDSTONE)
            || b.is(Blocks.ANDESITE) || b.is(Blocks.DIORITE) || b.is(Blocks.GRANITE) || b.is(Blocks.GRAVEL);
    }

    static boolean build(WorldGenLevel level,BlockPos center,Direction head,long seed){
        if(level.isOutsideBuildHeight(center.below(2)) || level.isOutsideBuildHeight(center.above(2)))return false;
        // A three-by-three level patch, clear overhead, with solid soil around and under the buried chest.
        for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++){
            var p=center.offset(x,0,z);
            var over=level.getBlockState(p.above());
            if(!surface(level.getBlockState(p)) || !soil(level.getBlockState(p.below()))
                || !level.getBlockState(p.above(2)).isAir()
                || !(over.isAir() || over.is(Blocks.SHORT_GRASS) || over.is(Blocks.FERN) || over.is(Blocks.SNOW)))return false;
        }
        if(!soil(level.getBlockState(center.below(2))))return false;
        var chestPos=center.below();
        var original=level.getBlockState(chestPos);
        if(!level.setBlock(chestPos,Blocks.CHEST.defaultBlockState(),2))return false;
        if(!(level.getBlockEntity(chestPos) instanceof ChestBlockEntity chest)){
            level.setBlock(chestPos,original,2);
            return false;
        }
        chest.setLootTable(LOOT,seed);
        var stone=center.relative(head);
        var foot=center.relative(head.getOpposite());
        level.setBlock(stone,Blocks.COBBLESTONE.defaultBlockState(),2);
        level.setBlock(stone.above(),Blocks.ANDESITE.defaultBlockState(),2);
        level.setBlock(center,Blocks.COARSE_DIRT.defaultBlockState(),2);
        level.setBlock(center.above(),Blocks.POPPY.defaultBlockState(),2);
        level.setBlock(foot,Blocks.COARSE_DIRT.defaultBlockState(),2);
        level.setBlock(foot.above(),Blocks.AIR.defaultBlockState(),2);
        // Keep the original marker pattern for /locate. Offerings fit inside the validated patch.
        var left=stone.relative(head.getCounterClockWise());
        var right=stone.relative(head.getClockWise());
        var offering=(seed&1)==0?left:right;
        level.setBlock(offering,Blocks.POLISHED_ANDESITE.defaultBlockState(),2);
        level.setBlock(offering.above(),(seed&2)==0?Blocks.LANTERN.defaultBlockState():Blocks.CYAN_CANDLE.defaultBlockState(),2);
        if((seed&4)!=0){
            var other=offering.equals(left)?right:left;
            level.setBlock(other,Blocks.MOSSY_COBBLESTONE.defaultBlockState(),2);
            level.setBlock(other.above(),Blocks.MOSS_CARPET.defaultBlockState(),2);
        }
        return true;
    }
}