package dev.sv;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.*;

public final class Clinic {
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks("sandevistan");
    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, "sandevistan");

    static final DeferredBlock<net.minecraft.world.level.block.Block> NODE=BLOCKS.registerSimpleBlock("network_node",
        BlockBehaviour.Properties.of().strength(3).sound(SoundType.COPPER).lightLevel(state->5));
    static final DeferredItem<net.minecraft.world.item.BlockItem> NODE_ITEM=Sv.ITEMS.registerSimpleBlockItem(NODE);
    public static final DeferredBlock<Couch> COUCH = BLOCKS.registerBlock("medical_couch", Couch::new,
            BlockBehaviour.Properties.of().strength(2.5F, 5F).sound(SoundType.COPPER)
                    .pushReaction(PushReaction.BLOCK).noOcclusion().lightLevel(s -> 6));
    // BedItem delays neighbour updates until both halves are in place.
    public static final DeferredItem<BedItem> COUCH_ITEM = Sv.ITEMS.register("medical_couch",
            () -> new BedItem(COUCH.get(), new Item.Properties().stacksTo(16)));
    public static final DeferredItem<Item> CIRCUIT = Sv.ITEMS.registerSimpleItem("circuit");
    public static final DeferredItem<Item> COOLANT = Sv.ITEMS.registerSimpleItem("coolant");
    public static final DeferredItem<Item> PROCESSOR = Sv.ITEMS.registerSimpleItem("processor",
            new Item.Properties().rarity(Rarity.RARE));
    public static final DeferredHolder<SoundEvent, SoundEvent> INSTALL =
            Sv.AUDIO.register("install", () -> SoundEvent.createVariableRangeEvent(Sv.id("install")));

    private Clinic() {}

    public static void register(IEventBus bus) {
        TABS.register("cybernetics", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.sandevistan.cybernetics"))
                .icon(() -> PROCESSOR.get().getDefaultInstance())
                .displayItems((params, out) -> {
                    for(int i=1;i<=BodySlot.SPINE.size();i++)out.accept(BodySlot.SPINE.item(i));
                    out.accept(Sv.CAPACITY_SHARD.get());
                    out.accept(Sv.EYES.get());
                    out.accept(Sv.LENS.get());
                    for(var item:java.util.List.of(Sv.DECK,Sv.BLADES,Sv.WIRE,Sv.SPRINGS,Sv.RUNNERS,Sv.GORILLA_ARMS,Sv.BERSERK,Sv.BIOMONITOR,Sv.SECOND_HEART,Sv.SUBDERMAL_ARMOR,Sv.OPTICAL_CAMO,Sv.TITANIUM_BONES,Sv.SELF_ICE,Sv.KERENZIKOV,Sv.SERVO))out.accept(item.get());
                    out.accept(COUCH_ITEM.get());
                    out.accept(NODE_ITEM.get());
                    Ripper.catalog(out);
                    Corporations.catalog(out);
                    for(int i=2;i<=5;i++)out.accept(BodySlot.DECK.item(i));
                    Sv.CHIPS.forEach(chip->out.accept(chip.get()));
                    out.accept(CIRCUIT.get());
                    out.accept(COOLANT.get());
                    out.accept(PROCESSOR.get());
                    out.accept(Sv.SIGNAL_JACKET.get());
                    out.accept(Sv.RIOT_JACKET.get());
                    out.accept(Sv.SMOKE_SHADES.get());
                }).build());
        BLOCKS.register(bus);
        TABS.register(bus);
    }

    /** Do not load distant chunks on a menu request. */
    public static boolean intact(Level level, BlockPos pos) {
        if (!level.hasChunkAt(pos)) return false;
        BlockState state = level.getBlockState(pos);
        if (!state.is(COUCH.get())) return false;
        BlockPos mate = pos.relative(Couch.towardMate(state));
        return level.hasChunkAt(mate) && Couch.matches(state, level.getBlockState(mate));
    }

    public static final class Couch extends HorizontalDirectionalBlock {
        public static final EnumProperty<BedPart> PART = BlockStateProperties.BED_PART;
        public static final MapCodec<Couch> CODEC = simpleCodec(Couch::new);
        private static final VoxelShape BASE = Shapes.or(
                box(1, 0, 1, 15, 3, 15), box(3, 3, 3, 13, 6, 13),
                box(0, 6, 0, 16, 11, 16));
        private static final VoxelShape[] HEADS = new VoxelShape[4];

        static {
            for (Direction d : Direction.Plane.HORIZONTAL) {
                int dx = d.getStepX(), dz = d.getStepZ();
                HEADS[d.get2DDataValue()] = Shapes.or(BASE,
                        box(8 + dx * 6 - (dx == 0 ? 8 : 2), 11, 8 + dz * 6 - (dz == 0 ? 8 : 2),
                            8 + dx * 6 + (dx == 0 ? 8 : 2), 15, 8 + dz * 6 + (dz == 0 ? 8 : 2)));
            }
        }

        public Couch(Properties properties) {
            super(properties);
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, BedPart.FOOT));
        }

        @Override public MapCodec<Couch> codec() { return CODEC; }

        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(FACING, PART);
        }

        @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
            return state.getValue(PART) == BedPart.FOOT ? BASE : HEADS[state.getValue(FACING).get2DDataValue()];
        }

        private static Direction towardMate(BlockState state) {
            Direction d = state.getValue(FACING);
            return state.getValue(PART) == BedPart.FOOT ? d : d.getOpposite();
        }

        private static boolean matches(BlockState state, BlockState mate) {
            return mate.is(state.getBlock()) && mate.getValue(FACING) == state.getValue(FACING)
                    && mate.getValue(PART) != state.getValue(PART);
        }

        @Override public BlockState getStateForPlacement(BlockPlaceContext ctx) {
            Level level = ctx.getLevel();
            Direction facing = ctx.getHorizontalDirection();
            BlockPos head = ctx.getClickedPos().relative(facing);
            BlockState foot = defaultBlockState().setValue(FACING, facing);
            if (!level.getWorldBorder().isWithinBounds(head) || !level.getBlockState(head).canBeReplaced(ctx)
                    || !level.isUnobstructed(foot.setValue(PART, BedPart.HEAD), head, CollisionContext.empty())) return null;
            return foot;
        }

        @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
            if (!level.isClientSide) {
                level.setBlock(pos.relative(state.getValue(FACING)), state.setValue(PART, BedPart.HEAD), UPDATE_ALL);
                level.blockUpdated(pos, Blocks.AIR);
                state.updateNeighbourShapes(level, pos, UPDATE_ALL);
            }
        }

        @Override protected BlockState updateShape(BlockState state, Direction side, BlockState neighbor,
                                                   LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
            if (side == towardMate(state) && !matches(state, neighbor)) return Blocks.AIR.defaultBlockState();
            return super.updateShape(state, side, neighbor, level, pos, neighborPos);
        }

        // Only the head has loot. Creative removal from the foot must suppress that loot too.
        @Override public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
            if (!level.isClientSide && player.isCreative() && state.getValue(PART) == BedPart.FOOT && intact(level, pos)) {
                BlockPos head = pos.relative(towardMate(state));
                int eventState = Block.getId(level.getBlockState(head));
                level.setBlock(head, Blocks.AIR.defaultBlockState(), UPDATE_ALL | UPDATE_SUPPRESS_DROPS);
                level.levelEvent(player, 2001, head, eventState);
            }
            return super.playerWillDestroy(level, pos, state, player);
        }

        @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                               Player player, BlockHitResult hit) {
            if (player instanceof ServerPlayer serverPlayer && !player.isSpectator() && intact(level, pos)) {
                Surgery.open(serverPlayer, pos);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
    }
}