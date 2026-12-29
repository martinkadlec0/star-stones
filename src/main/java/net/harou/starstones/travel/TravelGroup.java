package net.harou.starstones.travel;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import net.harou.starstones.ModConfig;
import net.harou.starstones.StarStones;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Everyone who travels with a player: the vehicle they drive with everyone on it, entities on leads, and pets that
 * would teleport to their owner anyway. Follows these links from every member, so a passenger's leashed mob or a leashed
 * mob's own leash comes along too.
 */
public class TravelGroup {

	/** Pets that follow their owner by teleporting (wolves, cats, parrots), and so come along */
	public static final TagKey<EntityType<?>> TELEPORTING_PETS =
		TagKey.create(Registries.ENTITY_TYPE, StarStones.asResource("teleporting_pets"));
	/** Entities that never travel: a jump that would take one along fails, pets of this kind stay */
	public static final TagKey<EntityType<?>> CANNOT_TRAVEL =
		TagKey.create(Registries.ENTITY_TYPE, StarStones.asResource("cannot_travel"));
	private static final double PET_RANGE = 6;
	/** How far from the stone arrivals are spread (a 9x9 area) */
	public static final int SPREAD = 4;
	// Heights relative to the stone arrivals can land at, preferred in this order at the same distance
	private static final int[] HEIGHTS = { 0, 1, -1, 2, -2 };

	private record Leash(UUID leashed, UUID holder) {
	}

	private final ServerPlayer player;
	private final Set<Entity> members = new LinkedHashSet<>();
	private final Deque<Entity> toVisit = new ArrayDeque<>();
	private final ServerLevel targetLevel;
	private final boolean dismount;
	@Nullable
	private StarTravel.Failure failure;

	/**
	 * @param petArea centre of the area pets are taken from: the Starstone travelled from, or the player reading a scroll
	 */
	public TravelGroup(ServerPlayer player, Vec3 petArea, ServerLevel targetLevel) {
		this.player = player;
		this.targetLevel = targetLevel;
		ModConfig config = ModConfig.get();
		boolean interdimensional = player.level() != targetLevel;
		boolean leashedMobs = config.leashedMobs.allows(interdimensional);
		boolean pets = config.pets.allows(interdimensional);
		AABB petBox = new AABB(petArea, petArea).inflate(PET_RANGE);

		// The driver brings the vehicle and everyone on it; anyone else on a vehicle gets off and travels alone
		Entity vehicle = player.getVehicle();
		dismount = vehicle != null && !isDriver(player, vehicle);
		add(dismount ? player : player.getRootVehicle());

		while (!toVisit.isEmpty() && failure == null) {
			Entity member = toVisit.poll();
			for (Leashable leashable : Leashable.leashableLeashedTo(member))
				if (leashable instanceof Entity leashed) {
					if (!leashedMobs && !members.contains(leashed))
						failure = new StarTravel.Failure.LeashedMob(leashed.getDisplayName());
					add(leashed);
				}
			if (pets && member instanceof Player owner)
				member.level()
					.getEntitiesOfClass(TamableAnimal.class, petBox, pet -> isFollowingPet(pet, owner))
					.forEach(this::add);
		}
	}

	/**
	 * Controlling the vehicle, or sitting in front on one nobody controls (a pig or strider without the stick, a llama).
	 * Minecarts stay on their rails.
	 */
	private static boolean isDriver(Player player, Entity vehicle) {
		if (vehicle instanceof AbstractMinecart)
			return false;
		Entity controller = vehicle.getControllingPassenger();
		return controller == player || controller == null && vehicle.getFirstPassenger() == player;
	}

	private static boolean isFollowingPet(TamableAnimal pet, Player owner) {
		// Not sitting, riding or on a lead (leashed pets come with their lead holder)
		return pet.isOwnedBy(owner) && pet.is(TELEPORTING_PETS) && !pet.is(CANNOT_TRAVEL) && !pet.unableToMoveToOwner();
	}

	// Adds the entity with everyone riding on it (unless the player gets off)
	private void add(Entity entity) {
		if (entity.isRemoved() || failure != null || members.contains(entity))
			return;
		if (entity.is(CANNOT_TRAVEL) || !entity.canTeleport(entity.level(), targetLevel)) {
			failure = new StarTravel.Failure.CannotTravel(entity.getDisplayName());
			return;
		}
		members.add(entity);
		toVisit.add(entity);
		if (entity != player || !dismount)
			entity.getPassengers()
				.forEach(this::add);
	}

	/**
	 * Why the group can't travel, e.g. it would take along an entity that isn't allowed to.
	 */
	@Nullable
	public StarTravel.Failure failure() {
		return failure;
	}

	/**
	 * Teleports the group next to the stone: the player (or what they drive) to the given side, everyone else to their
	 * own spot around it. Vehicles take their passengers along; leads are reattached afterwards, because entities
	 * changing dimension are replaced by new ones.
	 */
	public void teleport(BlockPos stone, Direction side) {
		if (dismount)
			player.stopRiding();
		Entity playerRoot = dismount ? player : player.getRootVehicle();
		BlockPos main = stone.relative(side);
		List<BlockPos> spots = spotsAround(stone, main);
		Set<BlockPos> taken = new HashSet<>();
		taken.add(main);

		List<Leash> leashes = new ArrayList<>();
		for (Entity member : members)
			if (member instanceof Leashable leashable && leashable.getLeashHolder() instanceof Entity holder
				&& members.contains(holder))
				leashes.add(new Leash(member.getUUID(), holder.getUUID()));

		for (Entity member : members) {
			// Passengers travel with their vehicle: only the vehicle gets a spot
			if (members.contains(member.getVehicle()))
				continue;
			Vec3 spot = member == playerRoot ? null : freeSpot(member, spots, taken);
			if (spot == null)
				spot = raiseUntilFits(member, Vec3.atBottomCenterOf(main));
			// Elytra flight keeps its speed, everyone else arrives standing still; everyone keeps facing where they did
			Vec3 motion = isGliding(member) ? member.getDeltaMovement() : Vec3.ZERO;
			member.teleport(new TeleportTransition(targetLevel, spot, motion, member.getYRot(), member.getXRot(), Set.of(),
				TeleportTransition.DO_NOTHING));
		}

		for (Leash leash : leashes)
			if (targetLevel.getEntity(leash.leashed()) instanceof Leashable leashed
				&& targetLevel.getEntity(leash.holder()) instanceof Entity holder && leashed.getLeashHolder() != holder)
				leashed.setLeashedTo(holder, true);
		for (Entity member : members) {
			Entity arrived = targetLevel.getEntity(member.getUUID());
			if (arrived == null)
				continue;
			arrived.resetFallDistance();
			if (!isGliding(arrived))
				arrived.setOnGround(true);
			// Don't walk back towards where they were going before
			if (arrived instanceof PathfinderMob mob)
				mob.getNavigation()
					.stop();
		}
	}

	private static boolean isGliding(Entity entity) {
		return entity instanceof LivingEntity living && living.isFallFlying();
	}

	/**
	 * Blocks within {@link #SPREAD} of the stone and two blocks up or down (except the stone and the player's spot),
	 * closest to the stone first whatever their height; at the same distance the height order of {@link #HEIGHTS}, then
	 * the one closer to the player's spot.
	 */
	private static List<BlockPos> spotsAround(BlockPos stone, BlockPos main) {
		List<BlockPos> spots = new ArrayList<>();
		for (int dy : HEIGHTS)
			for (int dx = -SPREAD; dx <= SPREAD; dx++)
				for (int dz = -SPREAD; dz <= SPREAD; dz++)
					if (dx != 0 || dz != 0)
						spots.add(stone.offset(dx, dy, dz));
		spots.remove(main);
		List<Integer> heights = Arrays.stream(HEIGHTS)
			.boxed()
			.toList();
		spots.sort(Comparator.comparingDouble((BlockPos pos) -> pos.atY(stone.getY())
				.distSqr(stone))
			.thenComparingInt(pos -> heights.indexOf(pos.getY() - stone.getY()))
			.thenComparingDouble(pos -> pos.distSqr(main)));
		return spots;
	}

	/**
	 * The first spot the entity fits on: something to stand on, room above it for the entity (and its riders) and no
	 * lava. Takes the spot.
	 */
	@Nullable
	private Vec3 freeSpot(Entity entity, List<BlockPos> spots, Set<BlockPos> taken) {
		for (BlockPos pos : spots) {
			if (taken.contains(pos) || targetLevel.getFluidState(pos)
				.is(Fluids.LAVA))
				continue;
			Vec3 spot = standingSpot(pos);
			if (spot == null || !targetLevel.noCollision(entity, arrivalBox(entity, spot)))
				continue;
			taken.add(pos);
			return spot;
		}
		return null;
	}

	/**
	 * Where an entity stands in the block: on a low block in it (carpet, snow layer, bottom slab), or on whatever solid
	 * block is below (also paths, slabs, farmland). Null without anything to stand on.
	 */
	@Nullable
	private Vec3 standingSpot(BlockPos pos) {
		VoxelShape here = targetLevel.getBlockState(pos)
			.getCollisionShape(targetLevel, pos);
		if (!here.isEmpty())
			return here.max(Direction.Axis.Y) <= .5 ? Vec3.atBottomCenterOf(pos)
				.add(0, here.max(Direction.Axis.Y), 0) : null;
		BlockPos below = pos.below();
		return targetLevel.getBlockState(below)
			.getCollisionShape(targetLevel, below)
			.isEmpty() ? null : Vec3.atBottomCenterOf(pos);
	}

	/**
	 * The space the entity takes at the spot, with everyone riding on it (players in a boat need room too).
	 */
	private static AABB arrivalBox(Entity entity, Vec3 spot) {
		AABB box = entity.getDimensions(entity.getPose())
			.makeBoundingBox(spot);
		for (Entity passenger : entity.getIndirectPassengers())
			box = box.minmax(passenger.getDimensions(passenger.getPose())
				.makeBoundingBox(spot.add(passenger.position()
					.subtract(entity.position()))));
		return box;
	}

	// Large vehicles (e.g. a happy ghast) don't fit next to the stone: move them up until they do
	private Vec3 raiseUntilFits(Entity entity, Vec3 location) {
		for (int up = 0; up <= 8; up++) {
			Vec3 spot = location.add(0, up, 0);
			if (targetLevel.noCollision(entity, arrivalBox(entity, spot)))
				return spot;
		}
		return location;
	}

}
