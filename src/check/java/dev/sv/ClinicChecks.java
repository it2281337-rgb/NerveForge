package dev.sv;

import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static net.minecraft.world.item.Items.*;

@GameTestHolder("sandevistan")
@PrefixGameTestTemplate(false)
public class ClinicChecks {
    @GameTest(template="room")
    public static void recipes(GameTestHelper h) {
        Item board=Clinic.CIRCUIT.get(), sink=Clinic.COOLANT.get(), cpu=Clinic.PROCESSOR.get();
        craft(h,"circuit",board,2,
            AIR,REDSTONE,AIR, COPPER_INGOT,QUARTZ,COPPER_INGOT, AIR,REDSTONE,AIR);
        craft(h,"coolant",sink,2,
            AIR,COPPER_INGOT,AIR, PACKED_ICE,AMETHYST_SHARD,PACKED_ICE, AIR,COPPER_INGOT,AIR);
        craft(h,"processor",cpu,1,
            AIR,GOLD_INGOT,AIR, board,ECHO_SHARD,board, AIR,DIAMOND,AIR);
        craft(h,"medical_couch",Clinic.COUCH_ITEM.get(),1,
            WHITE_WOOL,WHITE_WOOL,WHITE_WOOL, IRON_INGOT,board,IRON_INGOT, SMOOTH_STONE_SLAB,PISTON,SMOOTH_STONE_SLAB);
        Item lens=Sv.LENS.get();
        craft(h,"lens",lens,1,AIR,COPPER_INGOT,AIR,TINTED_GLASS,AMETHYST_SHARD,TINTED_GLASS,AIR,COPPER_INGOT,AIR);
        craft(h,"eyes",Sv.EYES.get(),1,IRON_INGOT,REDSTONE,IRON_INGOT,lens,cpu,lens,AIR,board,AIR);
        craft(h,"implant",Sv.IMPLANT.get(),1,
            IRON_INGOT,cpu,IRON_INGOT, sink,NETHERITE_INGOT,sink, ENDER_PEARL,IRON_INGOT,ENDER_PEARL);
        craft(h,"riot_jacket",Sv.RIOT_JACKET.get(),1,LEATHER,sink,LEATHER,BLACK_DYE,Sv.SIGNAL_JACKET.get(),BLACK_DYE,AIR,RED_DYE,AIR);
        craft(h,"smoke_shades",Sv.SMOKE_SHADES.get(),1,IRON_NUGGET,AIR,IRON_NUGGET,lens,COPPER_INGOT,lens,AIR,BLACK_DYE,AIR);
        h.assertTrue(h.getLevel().getRecipeManager().byKey(Sv.id("signal_jacket")).isEmpty(),"loot only");
        Item m=Sv.SERVO.get();
        craft(h,"servo",m,2,AIR,COPPER_INGOT,AIR,IRON_INGOT,PISTON,IRON_INGOT,AIR,REDSTONE,AIR);
        craft(h,"deck",Sv.DECK.get(),1,GOLD_INGOT,board,GOLD_INGOT,sink,cpu,sink,IRON_INGOT,REDSTONE,IRON_INGOT);
        craft(h,"blades",Sv.BLADES.get(),1,DIAMOND,AIR,DIAMOND,IRON_INGOT,NETHERITE_SCRAP,IRON_INGOT,m,board,m);
        craft(h,"wire",Sv.WIRE.get(),1,STRING,NETHERITE_SCRAP,STRING,AMETHYST_SHARD,GOLD_INGOT,AMETHYST_SHARD,m,board,m);
        craft(h,"springs",Sv.SPRINGS.get(),1,m,AIR,m,SLIME_BALL,board,SLIME_BALL,IRON_INGOT,HONEY_BLOCK,IRON_INGOT);
        craft(h,"runners",Sv.RUNNERS.get(),1,m,AIR,m,FEATHER,board,FEATHER,GOLD_INGOT,AIR,GOLD_INGOT);
        h.succeed();
    }

    private static void craft(GameTestHelper h,String id,Item expected,int count,Item... slots){
        var level=h.getLevel();
        var recipe=level.getRecipeManager().byKey(Sv.id(id)).orElseThrow().value();
        h.assertTrue(recipe instanceof ShapedRecipe,"missing shaped recipe "+id);
        var shaped=(ShapedRecipe)recipe;
        var grid=CraftingInput.of(3,3,Arrays.stream(slots)
            .map(item->item==AIR?ItemStack.EMPTY:item.getDefaultInstance()).toList());
        h.assertTrue(shaped.matches(grid,level),"wrong crafting pattern "+id);
        var result=shaped.assemble(grid,level.registryAccess());
        h.assertTrue(result.is(expected) && result.getCount()==count,"wrong output "+id);
    }

    @GameTest(template="room")
    public static void couchDrops(GameTestHelper h){
        var level=h.getLevel();
        var foot=h.absolutePos(new BlockPos(2,1,2));
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        var couch=Clinic.COUCH_ITEM.get();
        level.setBlockAndUpdate(foot.below(),Blocks.STONE.defaultBlockState());
        for(var facing:Direction.Plane.HORIZONTAL){
            var head=foot.relative(facing);
            level.setBlockAndUpdate(head.below(),Blocks.STONE.defaultBlockState());
            player.setPos(Vec3.atBottomCenterOf(foot.relative(facing.getOpposite())));
            player.setYRot(facing.toYRot());
            for(var half:BedPart.values()){
                ItemStack stack=couch.getDefaultInstance();
                player.setItemInHand(InteractionHand.MAIN_HAND,stack);
                var hit=new BlockHitResult(Vec3.atBottomCenterOf(foot),Direction.UP,foot.below(),false);
                var context=new BlockPlaceContext(player,InteractionHand.MAIN_HAND,stack,hit);
                h.assertTrue(couch.place(context).consumesAction() && stack.isEmpty(),"placement "+facing);
                h.assertTrue(Clinic.intact(level,foot) && Clinic.intact(level,head),"incomplete couch "+facing);
                BlockPos broken=half==BedPart.FOOT?foot:head;
                h.assertTrue(level.destroyBlock(broken,true,player),"break "+half);
                h.assertTrue(level.isEmptyBlock(head) && level.isEmptyBlock(foot),"orphan "+half);
                var drops=level.getEntitiesOfClass(ItemEntity.class,new AABB(foot).inflate(1.5),
                    item->item.isAlive() && item.getItem().is(couch));
                h.assertTrue(drops.size()==1 && drops.getFirst().getItem().getCount()==1,"drop count "+half+" "+facing);
                drops.getFirst().discard();
            }
        }
        h.succeed();
    }
}
