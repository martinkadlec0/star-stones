package net.harou.starstones.block;

import java.util.Objects;

import org.jetbrains.annotations.Nullable;

import net.harou.starstones.StarStones;
import net.harou.starstones.address.Address;
import net.harou.starstones.address.StarstoneRegistry;
import net.harou.starstones.map.KnownStone;
import net.harou.starstones.map.KnownStones;
import net.harou.starstones.registry.ModBlockEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Lower half of a Starstone. Claims its address in the {@link StarstoneRegistry} when it is added to a level, and frees
 * it again when the stone is removed (but not while it is carried with Carry On).
 */
public class StarstoneBlockEntity extends BlockEntity {

	@Nullable
	private Address address;

	public StarstoneBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.STARSTONE, pos, state);
	}

	@Nullable
	public Address getAddress() {
		return address;
	}

	@Override
	public void setLevel(Level level) {
		super.setLevel(level);
		if (level instanceof ServerLevel serverLevel)
			// Not while the chunk is still being loaded
			serverLevel.getServer()
				.execute(this::claimAddress);
	}

	/**
	 * Keeps the stored address if it is still free, e.g. a stone copied with its data gets a new one. A stone carried
	 * with Carry On takes its address to where it is placed.
	 */
	private void claimAddress() {
		if (isRemoved() || !(level instanceof ServerLevel serverLevel))
			return;
		MinecraftServer server = serverLevel.getServer();
		StarstoneRegistry registry = StarstoneRegistry.get(server);
		GlobalPos here = GlobalPos.of(serverLevel.dimension(), worldPosition);
		boolean carried = address != null && registry.isCarried(address);
		Address claimed = registry.claim(address, here, serverLevel.getRandom());
		if (carried && address.equals(claimed))
			KnownStones.placed(server, new KnownStone(address, here));
		// Only one stone fits here: other addresses here belong to stones that are gone
		for (Address other : registry.addressesAt(here))
			if (!other.equals(claimed))
				forgetStale(server, other, here);
		// Null when all addresses are taken: a copied stone must not keep another stone's address
		if (Objects.equals(claimed, address))
			return;
		address = claimed;
		setChanged();
		serverLevel.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
	}

	/**
	 * Remembers this stone for the player (for their map), if it has an address.
	 */
	public void discover(ServerPlayer player) {
		if (address != null && level != null)
			KnownStones.discover(player, new KnownStone(address, GlobalPos.of(level.dimension(), worldPosition)));
	}

	/**
	 * Every way a stone goes away ends here: removing the block removes its block entity afterwards, even for /setblock and
	 * /fill, which skip {@link #preRemoveSideEffects}. Carry On picks a stone up by removing this block entity first, while
	 * the block stays. Unloading keeps the block entity in the chunk while it is removed, and replacing it puts the new
	 * one there.
	 */
	@Override
	public void setRemoved() {
		super.setRemoved();
		if (!(level instanceof ServerLevel serverLevel))
			return;
		// Only a loaded chunk: asking the level for a chunk that is unloading waits for it forever
		LevelChunk chunk = serverLevel.getChunkSource()
			.getChunkNow(SectionPos.blockToSectionCoord(worldPosition.getX()),
				SectionPos.blockToSectionCoord(worldPosition.getZ()));
		// The map itself: looking a removed block entity up drops it from the map, which unloading is going through
		if (chunk == null || chunk.getBlockEntities()
			.get(worldPosition) != null)
			return;
		if (chunk.getBlockState(worldPosition)
			.is(getBlockState().getBlock()))
			pickedUp(serverLevel);
		else if (address != null)
			forget(serverLevel.getServer(), address, GlobalPos.of(serverLevel.dimension(), worldPosition));
	}

	/**
	 * Frees the address of a stone that is gone, and everyone online forgets it.
	 */
	public static void forget(MinecraftServer server, Address address, GlobalPos pos) {
		if (StarstoneRegistry.get(server)
			.release(address, pos))
			KnownStones.removed(server, new KnownStone(address, pos));
	}

	/**
	 * Like {@link #forget}, for a stone that went away without freeing its address. That shouldn't happen, so it is
	 * logged and operators online are told.
	 */
	public static void forgetStale(MinecraftServer server, Address address, GlobalPos pos) {
		StarStones.LOGGER.warn("Forgetting Starstone {} at {}: it is not there anymore", address.latin(), pos);
		BlockPos blockPos = pos.pos();
		Component message = Component.translatable("star_stones.stale_stone", address.latin(), blockPos.getX(),
			blockPos.getY(), blockPos.getZ(), pos.dimension()
				.identifier()
				.toString())
			.withStyle(ChatFormatting.YELLOW);
		for (ServerPlayer player : server.getPlayerList()
			.getPlayers())
			if (player.permissions()
				.hasPermission(Permissions.COMMANDS_GAMEMASTER))
				player.sendSystemMessage(message);
		forget(server, address, pos);
	}

	/**
	 * The upper half goes away quietly, without the break particles and sound its removal by a shape update would make,
	 * and the address stays with the carried stone.
	 */
	private void pickedUp(ServerLevel serverLevel) {
		BlockPos above = worldPosition.above();
		if (serverLevel.getBlockState(above)
			.is(getBlockState().getBlock()))
			// Without shape updates, which would remove the lower half (with a drop) before Carry On does
			serverLevel.setBlock(above, serverLevel.getFluidState(above)
				.createLegacyBlock(), Block.UPDATE_ALL | Block.UPDATE_KNOWN_SHAPE);
		if (address != null) {
			GlobalPos here = GlobalPos.of(serverLevel.dimension(), worldPosition);
			StarstoneRegistry.get(serverLevel.getServer())
				.pickUp(address, here);
			KnownStones.pickedUp(serverLevel.getServer(), new KnownStone(address, here));
		}
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.storeNullable("address", Address.CODEC, address);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		address = input.read("address", Address.CODEC)
			.orElse(null);
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		return saveCustomOnly(registries);
	}

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

}
