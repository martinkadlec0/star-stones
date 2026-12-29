package net.harou.starstones.block;

import org.jetbrains.annotations.Nullable;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.harou.starstones.network.OpenTravelScreenPacket;
import net.harou.starstones.registry.ModDataComponents;
import net.harou.starstones.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.ObserverBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Two blocks tall. The lower half holds the block entity with the address; the glyphs show on the upper half.
 */
public class StarstoneBlock extends BaseEntityBlock implements SimpleWaterloggedBlock {

	public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
	// Our own type instead of the vanilla one doors use, which Carry On refuses to carry
	public static final EnumProperty<StarstoneHalf> HALF = EnumProperty.create("half", StarstoneHalf.class);
	public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;

	private static final VoxelShape LOWER_SHAPE = Shapes.or(box(0, 0, 0, 16, 2, 16), box(1, 2, 1, 15, 4, 15),
		box(3, 4, 3, 13, 16, 13));
	private static final VoxelShape UPPER_SHAPE = Shapes.or(box(3, 0, 3, 13, 10, 13), box(2, 10, 2, 14, 12, 14),
		box(4, 12, 4, 12, 13, 12));

	public StarstoneBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any()
			.setValue(FACING, Direction.NORTH)
			.setValue(HALF, StarstoneHalf.LOWER)
			.setValue(WATERLOGGED, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, HALF, WATERLOGGED);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return state.getValue(HALF) == StarstoneHalf.UPPER ? UPPER_SHAPE : LOWER_SHAPE;
	}

	@Override
	public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return state.getValue(HALF) == StarstoneHalf.LOWER ? new StarstoneBlockEntity(pos, state) : null;
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.MODEL;
	}

	public static BlockPos lowerPos(BlockState state, BlockPos pos) {
		return state.getValue(HALF) == StarstoneHalf.UPPER ? pos.below() : pos;
	}

	// --- Placing and breaking, like doors ---

	@Override
	public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
		BlockPos pos = context.getClickedPos();
		Level level = context.getLevel();
		if (pos.getY() >= level.getMaxY() || !level.getBlockState(pos.above())
			.canBeReplaced(context))
			return null;
		return defaultBlockState().setValue(FACING, context.getHorizontalDirection()
				.getOpposite())
			.setValue(WATERLOGGED, level.getFluidState(pos)
				.isSourceOfType(Fluids.WATER));
	}

	// The upper half comes with the lower one however that is placed: by hand, carried with Carry On, by commands (which
	// don't check for room, so never in place of another block)
	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
		super.onPlace(state, level, pos, oldState, movedByPiston);
		BlockPos above = pos.above();
		if (state.getValue(HALF) == StarstoneHalf.LOWER && !oldState.is(this) && level.getBlockState(above)
			.canBeReplaced())
			level.setBlockAndUpdate(above, state.setValue(HALF, StarstoneHalf.UPPER)
				.setValue(WATERLOGGED, level.getFluidState(above)
					.isSourceOfType(Fluids.WATER)));
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack itemStack) {
		// The placer knows the stone; runs after it claimed its address (queued when it joined the level)
		if (by instanceof ServerPlayer player && level instanceof ServerLevel serverLevel)
			serverLevel.getServer()
				.execute(() -> {
					if (level.getBlockEntity(pos) instanceof StarstoneBlockEntity stone)
						stone.discover(player);
				});
	}

	@Override
	protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
		// The lower half needs room for the upper one (or has it already)
		if (state.getValue(HALF) == StarstoneHalf.LOWER) {
			BlockState above = level.getBlockState(pos.above());
			return above.is(this) || above.canBeReplaced();
		}
		BlockState below = level.getBlockState(pos.below());
		return below.is(this) && below.getValue(HALF) == StarstoneHalf.LOWER;
	}

	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
		Direction directionToNeighbour, BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
		if (state.getValue(WATERLOGGED))
			ticks.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));

		StarstoneHalf half = state.getValue(HALF);
		// The other half was removed: remove this one too. Only a lower half that stands in the world: Carry On updates the
		// shape of a carried stone before placing it, when its upper half doesn't exist yet
		if (directionToNeighbour == (half == StarstoneHalf.LOWER ? Direction.UP : Direction.DOWN)
			&& !(neighbourState.is(this) && neighbourState.getValue(HALF) != half)
			&& (half == StarstoneHalf.UPPER || level.getBlockState(pos)
				.is(this)))
			return Blocks.AIR.defaultBlockState();
		return super.updateShape(state, level, ticks, pos, directionToNeighbour, neighbourPos, neighbourState, random);
	}

	@Override
	public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
		// Breaking the upper half in creative (or without a pickaxe) must not drop the stone from the lower half
		if (!level.isClientSide() && state.getValue(HALF) == StarstoneHalf.UPPER
			&& (player.preventsBlockDrops() || !player.hasCorrectToolForDrops(state))) {
			BlockPos below = pos.below();
			BlockState belowState = level.getBlockState(below);
			if (belowState.is(this) && belowState.getValue(HALF) == StarstoneHalf.LOWER) {
				level.setBlock(below, belowState.getFluidState()
					.is(Fluids.WATER) ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState(),
					Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
				level.levelEvent(player, 2001, below, Block.getId(belowState));
			}
		}
		return super.playerWillDestroy(level, pos, state, player);
	}

	@Override
	protected FluidState getFluidState(BlockState state) {
		return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource() : super.getFluidState(state);
	}

	@Override
	protected BlockState rotate(BlockState state, Rotation rotation) {
		return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
	}

	@Override
	protected BlockState mirror(BlockState state, Mirror mirror) {
		return state.rotate(mirror.getRotation(state.getValue(FACING)));
	}

	@Override
	protected boolean isPathfindable(BlockState state, PathComputationType type) {
		return false;
	}

	// --- Using ---

	@Override
	protected InteractionResult useItemOn(ItemStack itemStack, BlockState state, Level level, BlockPos pos, Player player,
		InteractionHand hand, BlockHitResult hitResult) {
		// Inscribed scrolls are rewritten with this stone's address
		if (itemStack.is(ModItems.BLANK_SCROLL) || itemStack.is(ModItems.STAR_SCROLL))
			return inscribe(itemStack, state, level, pos, player, hand);
		return InteractionResult.TRY_WITH_EMPTY_HAND;
	}

	// One scroll of the stack, blank or inscribed, gets this stone's address
	private InteractionResult inscribe(ItemStack held, BlockState state, Level level, BlockPos pos, Player player,
		InteractionHand hand) {
		if (!(level.getBlockEntity(lowerPos(state, pos)) instanceof StarstoneBlockEntity stone)
			|| stone.getAddress() == null)
			return InteractionResult.FAIL;
		if (level.isClientSide())
			return InteractionResult.SUCCESS;

		ItemStack scroll = new ItemStack(ModItems.STAR_SCROLL);
		scroll.set(ModDataComponents.ADDRESS, stone.getAddress());
		held.consume(1, player);
		if (held.isEmpty())
			player.setItemInHand(hand, scroll);
		else
			player.getInventory()
				.placeItemBackInInventory(scroll, Prediction.SERVER_ONLY);
		if (player instanceof ServerPlayer serverPlayer)
			stone.discover(serverPlayer);
		level.playSound(null, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 1, 1);
		level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1, 1);
		return InteractionResult.SUCCESS;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
		BlockHitResult hitResult) {
		if (!(level.getBlockEntity(lowerPos(state, pos)) instanceof StarstoneBlockEntity stone)
			|| stone.getAddress() == null)
			return InteractionResult.FAIL;
		if (player instanceof ServerPlayer serverPlayer) {
			stone.discover(serverPlayer);
			ServerPlayNetworking.send(serverPlayer, new OpenTravelScreenPacket(stone.getBlockPos(), stone.getAddress()));
		}
		return InteractionResult.SUCCESS;
	}

	/**
	 * Lets observers watching either half of the stone know it sent or received a traveller.
	 */
	public static void pulseObservers(Level level, BlockPos lower) {
		for (BlockPos half : new BlockPos[] { lower, lower.above() })
			for (Direction direction : Direction.values()) {
				BlockPos neighbour = half.relative(direction);
				BlockState state = level.getBlockState(neighbour);
				// The observer's face looks back at the stone; its tick turns it on (and schedules turning off)
				if (state.getBlock() instanceof ObserverBlock observer && state.getValue(ObserverBlock.FACING) == direction
					.getOpposite() && !level.getBlockTicks()
						.hasScheduledTick(neighbour, observer))
					level.scheduleTick(neighbour, observer, 2);
			}
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (state.getValue(HALF) != StarstoneHalf.UPPER || random.nextInt(3) != 0)
			return;
		level.addParticle(ParticleTypes.ENCHANT, pos.getX() + .5 + (random.nextDouble() - .5) * 1.5,
			pos.getY() + .5 + random.nextDouble(), pos.getZ() + .5 + (random.nextDouble() - .5) * 1.5, 0, -.5, 0);
	}

}
