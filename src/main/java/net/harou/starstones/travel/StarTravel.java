package net.harou.starstones.travel;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

import org.jetbrains.annotations.Nullable;

import net.harou.starstones.ModConfig;
import net.harou.starstones.StarStones;
import net.harou.starstones.address.Address;
import net.harou.starstones.address.StarstoneRegistry;
import net.harou.starstones.block.StarstoneBlock;
import net.harou.starstones.block.StarstoneBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ChunkResult;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.Vec3;

/**
 * Teleports a player (and who travels with them, see {@link TravelGroup}) to the Starstone with an address. The target
 * chunks are loaded in the background first; everything is checked again once they are there.
 */
public class StarTravel {

	private static final List<Direction> SIDES = List.of(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST);
	// Players waiting for their destination to load
	private static final Set<UUID> TRAVELLING = new HashSet<>();
	// The most health a jump costs (8 hearts)
	private static final float MAX_HEALTH_COST = 16;
	/** Damage of paying with health; ignores armour and the like */
	public static final ResourceKey<DamageType> STARSTONE_DAMAGE =
		ResourceKey.create(Registries.DAMAGE_TYPE, StarStones.asResource("starstone"));

	/**
	 * Why a jump did not happen, as the message to show.
	 */
	public sealed interface Failure {
		Component message();

		record UnknownAddress() implements Failure {
			public Component message() {
				return Component.translatable("star_stones.travel.unknown_address");
			}
		}

		// The stone was picked up (with Carry On) and keeps its address until it is placed again
		record Away() implements Failure {
			public Component message() {
				return Component.translatable("star_stones.travel.away");
			}
		}

		record SameStone() implements Failure {
			public Component message() {
				return Component.translatable("star_stones.travel.same_stone");
			}
		}

		record Blocked() implements Failure {
			public Component message() {
				return Component.translatable("star_stones.travel.blocked");
			}
		}

		record Interdimensional() implements Failure {
			public Component message() {
				return Component.translatable("star_stones.travel.interdimensional");
			}
		}

		record LeashedMob(Component name) implements Failure {
			public Component message() {
				return Component.translatable("star_stones.travel.leashed_mob", name);
			}
		}

		record CannotTravel(Component name) implements Failure {
			public Component message() {
				return Component.translatable("star_stones.travel.cannot_travel", name);
			}
		}

		record AlreadyTravelling() implements Failure {
			public Component message() {
				return Component.translatable("star_stones.travel.already_travelling");
			}
		}

		// The player moved away, died, left or put the scroll away while the destination loaded
		record Interrupted() implements Failure {
			public Component message() {
				return Component.translatable("star_stones.travel.interrupted");
			}
		}

		record LoadFailed() implements Failure {
			public Component message() {
				return Component.translatable("star_stones.travel.load_failed");
			}
		}

		// Paying with health killed the player
		record Consumed() implements Failure {
			public Component message() {
				return Component.translatable("star_stones.travel.consumed");
			}
		}
	}

	/**
	 * Travels from a Starstone: costs experience (see {@link #pay}), unless disabled or in creative or spectator mode.
	 *
	 * @return completes on the server thread with the reason it failed, or null after teleporting
	 */
	public static CompletableFuture<@Nullable Failure> fromStone(ServerPlayer player, StarstoneBlockEntity from,
		Address address) {
		if (address.equals(from.getAddress()))
			return CompletableFuture.completedFuture(new Failure.SameStone());
		BlockPos stone = from.getBlockPos();
		ServerLevel sourceLevel = player.level();
		// Still at the stone
		return travel(player, address, Vec3.atCenterOf(stone), target -> player.level()
			.getBlockEntity(stone) instanceof StarstoneBlockEntity && player.isWithinBlockInteractionRange(stone, 4) ? null
				: new Failure.Interrupted(), target -> pay(player, xpCost(player, target)))
			.thenApply(failure -> {
				if (failure == null)
					StarstoneBlock.pulseObservers(sourceLevel, stone);
				return failure;
			});
	}

	/**
	 * Teleports for free (scrolls).
	 *
	 * @param stillValid checked again once the destination is loaded, e.g. whether the scroll is still in hand
	 */
	public static CompletableFuture<@Nullable Failure> withScroll(ServerPlayer player, Address address,
		Supplier<@Nullable Failure> stillValid) {
		return travel(player, address, player.position(), target -> stillValid.get(), target -> null);
	}

	private interface TargetCheck {
		@Nullable
		Failure check(GlobalPos target);
	}

	private interface Payment {
		@Nullable
		Failure pay(GlobalPos target);
	}

	/**
	 * @param check checked before and again after loading the destination
	 * @param petArea where pets that come along are looked for: the stone travelled from, or the player reading a scroll
	 * @param payment runs right before the jump, when nothing else can fail anymore
	 */
	private static CompletableFuture<@Nullable Failure> travel(ServerPlayer player, Address address, Vec3 petArea,
		TargetCheck check, Payment payment) {
		MinecraftServer server = player.level()
			.getServer();
		StarstoneRegistry registry = StarstoneRegistry.get(server);
		GlobalPos target = registry.find(address);
		ServerLevel targetLevel = target == null ? null : server.getLevel(target.dimension());
		if (target == null || targetLevel == null)
			return CompletableFuture.completedFuture(new Failure.UnknownAddress());
		if (registry.isCarried(address))
			return CompletableFuture.completedFuture(new Failure.Away());
		if (!ModConfig.get().interdimensional && targetLevel != player.level())
			return CompletableFuture.completedFuture(new Failure.Interdimensional());
		Failure early = check.check(target);
		if (early != null)
			return CompletableFuture.completedFuture(early);
		if (!TRAVELLING.add(player.getUUID()))
			return CompletableFuture.completedFuture(new Failure.AlreadyTravelling());

		Level startLevel = player.level();
		CompletableFuture<@Nullable Failure> result = new CompletableFuture<>();
		loadAround(targetLevel, target.pos()).whenComplete((loaded, error) -> server.execute(() -> {
			TRAVELLING.remove(player.getUUID());
			Failure failure;
			if (error != null || !loaded)
				failure = new Failure.LoadFailed();
			else if (!player.isAlive() || player.hasDisconnected() || player.level() != startLevel)
				failure = new Failure.Interrupted();
			else {
				failure = check.check(target);
				if (failure == null)
					failure = teleport(player, address, target, targetLevel, petArea, () -> payment.pay(target));
			}
			result.complete(failure);
		}));
		return result;
	}

	/**
	 * Loads the chunks the arrivals can land in: the ones under the area around the stone they are spread over.
	 *
	 * @return whether all of them loaded
	 */
	private static CompletableFuture<Boolean> loadAround(ServerLevel level, BlockPos pos) {
		Set<ChunkPos> chunks = new HashSet<>();
		int spread = TravelGroup.SPREAD;
		for (int dx : new int[] { -spread, spread })
			for (int dz : new int[] { -spread, spread })
				chunks.add(ChunkPos.containing(pos.offset(dx, 0, dz)));
		List<CompletableFuture<ChunkResult<ChunkAccess>>> futures = chunks.stream()
			.map(chunk -> level.getChunkSource()
				.getChunkFuture(chunk.x(), chunk.z(), ChunkStatus.FULL, true))
			.toList();
		return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new))
			.thenApply(done -> futures.stream()
				.allMatch(future -> future.join()
					.isSuccess()));
	}

	/**
	 * Forgets jumps still waiting for their destination, e.g. when leaving a singleplayer world during one.
	 */
	public static void clearPending() {
		TRAVELLING.clear();
	}

	public static int xpCost(ServerPlayer player, GlobalPos target) {
		ModConfig config = ModConfig.get();
		if (!config.xpCost || player.getAbilities().instabuild || player.isSpectator())
			return 0;
		if (!player.level()
			.dimension()
			.equals(target.dimension()))
			return config.interdimensionalXpCost;
		double distance = Math.sqrt(player.blockPosition()
			.distSqr(target.pos()));
		return Math.min(config.maxXpCost, Mth.ceil(distance * config.xpPerBlock));
	}

	/**
	 * Pays the cost in experience points. Without enough, all experience is drained and the rest is paid in health, one
	 * health per missing point, at most {@link #MAX_HEALTH_COST}. If that kills the player, they don't travel.
	 */
	@Nullable
	private static Failure pay(ServerPlayer player, int cost) {
		if (cost <= 0)
			return null;
		int xp = totalXp(player);
		if (xp >= cost) {
			player.giveExperiencePoints(-cost);
			return null;
		}
		player.setExperienceLevels(0);
		player.setExperiencePoints(0);
		float damage = Math.min(MAX_HEALTH_COST, cost - xp);
		player.hurtServer(player.level(), player.damageSources()
			.source(STARSTONE_DAMAGE), damage);
		return player.isAlive() ? null : new Failure.Consumed();
	}

	/**
	 * Experience points of all levels and the progress into the current one.
	 */
	private static int totalXp(ServerPlayer player) {
		int level = player.experienceLevel;
		int points;
		if (level <= 16)
			points = level * level + 6 * level;
		else if (level <= 31)
			points = (int) (2.5 * level * level - 40.5 * level + 360);
		else
			points = (int) (4.5 * level * level - 162.5 * level + 2220);
		return points + Math.round(player.experienceProgress * player.getXpNeededForNextLevel());
	}

	@Nullable
	private static Failure teleport(ServerPlayer player, Address address, GlobalPos target, ServerLevel targetLevel,
		Vec3 petArea, Supplier<@Nullable Failure> payment) {
		// Picked up while the destination loaded
		StarstoneRegistry registry = StarstoneRegistry.get(targetLevel.getServer());
		if (registry.isCarried(address))
			return new Failure.Away();
		// A stone that is gone frees its address
		if (!(targetLevel.getBlockEntity(target.pos()) instanceof StarstoneBlockEntity stone)
			|| !address.equals(stone.getAddress())) {
			StarstoneBlockEntity.forgetStale(targetLevel.getServer(), address, target);
			return new Failure.UnknownAddress();
		}

		Direction side = findFreeSide(targetLevel, target.pos(), stone.getBlockState()
			.getValue(StarstoneBlock.FACING));
		if (side == null)
			return new Failure.Blocked();
		TravelGroup group = new TravelGroup(player, petArea, targetLevel);
		if (group.failure() != null)
			return group.failure();

		Failure unpaid = payment.get();
		if (unpaid != null)
			return unpaid;
		ServerLevel sourceLevel = player.level();
		Vec3 source = player.position();
		group.teleport(target.pos(), side);
		stone.discover(player);
		StarstoneBlock.pulseObservers(targetLevel, target.pos());
		effects(sourceLevel, source);
		effects(targetLevel, Vec3.atBottomCenterOf(target.pos()
			.relative(side)));
		return null;
	}

	/**
	 * A side of the stone with room for a player, the front first.
	 */
	@Nullable
	private static Direction findFreeSide(Level level, BlockPos pos, Direction front) {
		if (hasRoom(level, pos.relative(front)))
			return front;
		for (Direction side : SIDES)
			if (hasRoom(level, pos.relative(side)))
				return side;
		return null;
	}

	private static boolean hasRoom(Level level, BlockPos pos) {
		BlockPos above = pos.above();
		return !level.getBlockState(pos)
			.isSuffocating(level, pos)
			&& !level.getBlockState(above)
				.isSuffocating(level, above);
	}

	private static void effects(ServerLevel level, Vec3 pos) {
		level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.PLAYER_TELEPORT, SoundSource.PLAYERS, 1, 1);
		level.sendParticles(ParticleTypes.REVERSE_PORTAL, pos.x, pos.y + 1, pos.z, 40, .4, .8, .4, .05);
	}

}
