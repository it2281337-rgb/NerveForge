package dev.sv;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("sandevistan")
@PrefixGameTestTemplate(false)
public class MemorialChecks {
    @GameTest(template="room")
    public static void buriedChest(GameTestHelper h){
        var level=h.getLevel();
        var center=h.absolutePos(new BlockPos(2,2,2));
        var chestPos=center.below();
        var feature=level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE).get(Sv.id("memorial"));
        h.assertTrue(feature!=null && level.registryAccess().registryOrThrow(Registries.PLACED_FEATURE)
            .containsKey(Sv.id("memorial")),"memorial feature registration");
        for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++){
            var p=center.offset(x,0,z);
            level.setBlock(p.below(2),Blocks.STONE.defaultBlockState(),2);
            level.setBlock(p.below(),Blocks.DIRT.defaultBlockState(),2);
            level.setBlock(p,Blocks.GRASS_BLOCK.defaultBlockState(),2);
            level.setBlock(p.above(),Blocks.AIR.defaultBlockState(),2);
            level.setBlock(p.above(2),Blocks.AIR.defaultBlockState(),2);
        }
        var edge=center.north();
        for(var block:new net.minecraft.world.level.block.Block[]{Blocks.DIRT_PATH,Blocks.OAK_PLANKS,Blocks.AIR,Blocks.WATER}){
            level.setBlock(edge,block.defaultBlockState(),2);
            h.assertTrue(!Memorial.build(level,center,Direction.NORTH,14) &&
                level.getBlockState(chestPos).is(Blocks.DIRT),"reject uneven, wet or built terrain");
        }
        level.setBlock(edge,Blocks.GRASS_BLOCK.defaultBlockState(),2);
        level.setBlock(center.above(),Blocks.SNOW.defaultBlockState(),2);
        h.assertTrue(feature.place(level,level.getChunkSource().getGenerator(),level.getRandom(),center.above()),
            "place configured memorial");
        h.assertTrue(level.getBlockState(center).is(Blocks.COARSE_DIRT) &&
            level.getBlockState(edge.above()).is(Blocks.ANDESITE),"covered chest and unmarked stone");
        int flowers=0;
        for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)
            if(level.getBlockState(center.offset(x,1,z)).is(BlockTags.FLOWERS))flowers++;
        h.assertTrue(flowers==1 && !Memorial.build(level,center,Direction.SOUTH,14),"exactly one flower and no duplicate");
        var chest=(ChestBlockEntity)level.getBlockEntity(chestPos);
        h.assertTrue(chest!=null && Memorial.LOOT.equals(chest.getLootTable()),"buried chest uses deferred loot table");
        var jacket=BuiltInRegistries.ITEM.get(Sv.id("signal_jacket"));
        h.assertTrue(jacket!=Items.AIR,"jacket registered");
        for(int seed=1;seed<=12;seed++){
            if(seed>1){chest.clearContent();chest.setLootTable(Memorial.LOOT,seed);}
            chest.unpackLootTable(null);
            int jackets=chest.countItem(jacket);
            int components=chest.countItem(Clinic.CIRCUIT.get())+chest.countItem(Sv.SERVO.get())
                +chest.countItem(Clinic.COOLANT.get())+chest.countItem(Sv.LENS.get());
            int resources=chest.countItem(Items.REDSTONE)+chest.countItem(Items.IRON_INGOT)+chest.countItem(Items.COPPER_INGOT);
            h.assertTrue(jackets==1 && components>=2 && components<=3 && resources>=2 && resources<=9,"loot budget");
        }
        h.succeed();
    }
}