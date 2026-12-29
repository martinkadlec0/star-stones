package net.harou.starstones.command;

import java.util.Comparator;
import java.util.Map;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.suggestion.SuggestionProvider;

import net.harou.starstones.address.Address;
import net.harou.starstones.address.StarstoneRegistry;
import net.harou.starstones.travel.StarTravel;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.suggestions.SuggestionProviders;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;

/**
 * Operator commands: list all Starstones, find one by address, travel to one for free. Addresses are typed in Latin
 * letters; the list shows them next to the glyphs.
 */
public class StarstonesCommand {

	private static final SimpleCommandExceptionType INVALID_ADDRESS =
		new SimpleCommandExceptionType(Component.translatable("commands.star_stones.invalid_address"));
	private static final SimpleCommandExceptionType UNKNOWN_ADDRESS =
		new SimpleCommandExceptionType(Component.translatable("commands.star_stones.unknown_address"));

	// The addresses of all Starstones, in Latin letters
	private static final SuggestionProvider<CommandSourceStack> ADDRESSES = SuggestionProviders.serverOnly(
		(server, context, builder) -> SuggestionContext.suggest(StarstoneRegistry.get(server)
			.stones()
			.keySet()
			.stream()
			.map(Address::latin), builder));

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(Commands.literal("starstones")
			.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
			.then(Commands.literal("list")
				.executes(StarstonesCommand::list))
			.then(Commands.literal("find")
				.then(Commands.argument("address", StringArgument.word())
					.suggests(ADDRESSES)
					.executes(StarstonesCommand::find)))
			.then(Commands.literal("tp")
				.then(Commands.argument("address", StringArgument.word())
					.suggests(ADDRESSES)
					.executes(StarstonesCommand::teleport))));
	}

	private static StarstoneRegistry registry(CommandSourceStack source) {
		return StarstoneRegistry.get(source.getServer());
	}

	private static int list(CommandContext<CommandSourceStack> context) {
		Map<Address, GlobalPos> stones = registry(context.getSource()).stones();
		context.getSource()
			.sendSuccess(() -> Component.translatable("commands.star_stones.list", stones.size()), false);
		stones.entrySet()
			.stream()
			.sorted(Comparator.comparing(entry -> entry.getKey()
				.latin()))
			.forEach(entry -> context.getSource()
				.sendSuccess(() -> entry(entry.getKey(), entry.getValue()), false));
		return stones.size();
	}

	private static int find(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		Address address = address(context);
		GlobalPos pos = registry(context.getSource()).find(address);
		if (pos == null)
			throw UNKNOWN_ADDRESS.create();
		context.getSource()
			.sendSuccess(() -> entry(address, pos), false);
		return 1;
	}

	private static int teleport(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		ServerPlayer player = context.getSource()
			.getPlayerOrException();
		Address address = address(context);
		if (registry(context.getSource()).find(address) == null)
			throw UNKNOWN_ADDRESS.create();
		// Like reading a scroll: free, with pets and leashed mobs, once the destination has loaded
		StarTravel.withScroll(player, address, () -> null)
			.thenAccept(failure -> {
				if (failure != null)
					context.getSource()
						.sendFailure(failure.message());
			});
		return 1;
	}

	private static Address address(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		Address address = Address.parse(StringArgument.getString(context, "address"));
		if (address == null)
			throw INVALID_ADDRESS.create();
		return address;
	}

	// "ABCD <glyphs>  minecraft:overworld 1 64 2", click to fill in the tp command
	private static MutableComponent entry(Address address, GlobalPos pos) {
		String tp = "/starstones tp " + address.latin();
		return Component.literal(address.latin() + " ")
			.append(address.spacedGlyphs()
				.withColor(Address.GLYPH_COLOR))
			.append(Component.literal("  " + pos.dimension()
					.identifier() + " " + pos.pos()
						.toShortString())
				.withStyle(ChatFormatting.GRAY))
			.withStyle(style -> style.withClickEvent(new ClickEvent.SuggestCommand(tp))
				.withHoverEvent(new HoverEvent.ShowText(Component.literal(tp))));
	}

}
