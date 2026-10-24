package net.harou.starstones.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Predicate;

import org.jetbrains.annotations.Nullable;

import net.harou.starstones.ModConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.ScrollableLayout;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.layouts.GridLayout;
import net.minecraft.client.gui.layouts.HeaderAndFooterLayout;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/**
 * Edits config/star_stones.json. Opened from Mod Menu. The options scroll when the window is too small for them.
 */
public class ConfigScreen extends Screen {

	private static final int HEADER_HEIGHT = 45;
	private static final int ROW_HEIGHT = 20;
	// Rows are this wide; the inputs sit at the right end, after the labels and a gap
	private static final int ROW_WIDTH = 320;
	private static final int FIELD_WIDTH = 80;
	private static final int LABEL_GAP = 8;
	// ScrollableLayout reserves room for the scrollbar on both sides (4 spacing + 6 bar)
	private static final int SCROLLBAR_RESERVE = 10;

	private static final Predicate<String> WHOLE_NUMBER = s -> s.chars()
		.allMatch(Character::isDigit);
	private static final Predicate<String> DECIMAL = s -> s.matches("\\d*\\.?\\d*");

	private final Screen parent;
	private final ModConfig config;
	private final List<NumberOption> numberOptions = new ArrayList<>();
	private final List<StringWidget> labels = new ArrayList<>();
	private final HeaderAndFooterLayout layout = new HeaderAndFooterLayout(this, HEADER_HEIGHT,
		HeaderAndFooterLayout.DEFAULT_HEADER_AND_FOOTER_HEIGHT);
	@Nullable
	private ScrollableLayout body;
	@Nullable
	private Button doneButton;

	public ConfigScreen(Screen parent) {
		super(Component.translatable("star_stones.config.title"));
		this.parent = parent;
		this.config = ModConfig.readFromFile();
	}

	@Override
	protected void init() {
		LinearLayout header = layout.addToHeader(LinearLayout.vertical()
			.spacing(4));
		header.defaultCellSetting()
			.alignHorizontallyCenter();
		header.addChild(new StringWidget(title, font));
		header.addChild(new StringWidget(Component.translatable("star_stones.config.serverNote")
			.withStyle(ChatFormatting.GRAY), font));

		GridLayout options = new GridLayout().rowSpacing(4)
			.columnSpacing(LABEL_GAP);
		GridLayout.RowHelper rows = options.createRowHelper(2);

		addSection(rows, "star_stones.config.section.client");
		addBool(rows, "mapWaypoints", config.mapWaypoints, v -> config.mapWaypoints = v);

		addSection(rows, "star_stones.config.section.server");
		addBool(rows, "xpCost", config.xpCost, v -> config.xpCost = v);
		addNumber(rows, "xpPerBlock", String.valueOf(config.xpPerBlock), DECIMAL,
			(c, v) -> c.xpPerBlock = Double.parseDouble(v));
		addNumber(rows, "maxXpCost", String.valueOf(config.maxXpCost), WHOLE_NUMBER, (c, v) -> c.maxXpCost = parseInt(v));
		addNumber(rows, "interdimensionalXpCost", String.valueOf(config.interdimensionalXpCost), WHOLE_NUMBER,
			(c, v) -> c.interdimensionalXpCost = parseInt(v));
		addBool(rows, "interdimensional", config.interdimensional, v -> config.interdimensional = v);
		addTransport(rows, "leashedMobs", config.leashedMobs, v -> config.leashedMobs = v);
		addTransport(rows, "pets", config.pets, v -> config.pets = v);
		addBool(rows, "blueMapMarkers", config.blueMapMarkers, v -> config.blueMapMarkers = v);

		body = layout.addToContents(new ScrollableLayout(minecraft, options, layout.getContentHeight()));

		LinearLayout footer = layout.addToFooter(LinearLayout.horizontal()
			.spacing(8));
		doneButton = footer.addChild(Button.builder(CommonComponents.GUI_DONE, b -> saveAndClose())
			.width(150)
			.build());
		footer.addChild(Button.builder(CommonComponents.GUI_CANCEL, b -> onClose())
			.width(150)
			.build());

		layout.visitWidgets(this::addRenderableWidget);
		repositionElements();
		updateDoneButton();
	}

	private static int parseInt(String value) {
		return (int) Math.min(Integer.MAX_VALUE, Long.parseLong(value));
	}

	/**
	 * Called on resize instead of rebuilding the widgets, so typed values stay.
	 */
	@Override
	protected void repositionElements() {
		// Narrower rows on very small GUIs, so the scrollbar stays on screen
		int rowWidth = Math.min(ROW_WIDTH, width - 2 * SCROLLBAR_RESERVE);
		labels.forEach(label -> label.setWidth(Math.max(0, rowWidth - FIELD_WIDTH - LABEL_GAP)));
		body.arrangeElements();
		body.setMaxHeight(layout.getContentHeight());
		layout.arrangeElements();
	}

	private void addSection(GridLayout.RowHelper rows, String key) {
		// Only as wide as the text: the grid spreads a spanning cell's width over its columns, which would widen the input
		// column
		StringWidget section = new StringWidget(Component.translatable(key)
			.withStyle(ChatFormatting.GOLD), font);
		section.setHeight(ROW_HEIGHT);
		rows.addChild(section, 2, rows.newCellSettings()
			.paddingTop(4));
	}

	private void addLabel(GridLayout.RowHelper rows, String name) {
		// Longer labels are cut off, like vanilla option labels
		labels.add(rows.addChild(new StringWidget(ROW_WIDTH - FIELD_WIDTH - LABEL_GAP, ROW_HEIGHT,
			Component.translatable("star_stones.config.option." + name), font), rows.newCellSettings()
				.alignVerticallyMiddle()));
	}

	private void addNumber(GridLayout.RowHelper rows, String name, String value, Predicate<String> filter,
		BiConsumer<ModConfig, String> setter) {
		addLabel(rows, name);
		FilteredEditBox box = new FilteredEditBox(font, 0, 0, FIELD_WIDTH, ROW_HEIGHT - 2,
			Component.translatable("star_stones.config.option." + name));
		box.setMaxLength(10);
		box.setValue(value);
		box.setFilter(filter);
		box.setResponder(s -> updateDoneButton());
		box.setTooltip(tooltip(name));
		rows.addChild(box, rows.newCellSettings()
			.alignVerticallyMiddle());
		numberOptions.add(new NumberOption(box, setter));
	}

	private void addBool(GridLayout.RowHelper rows, String name, boolean value, Consumer<Boolean> setter) {
		addLabel(rows, name);
		rows.addChild(CycleButton.onOffBuilder(value)
			.displayOnlyValue()
			.withTooltip(v -> tooltip(name))
			.create(0, 0, FIELD_WIDTH, ROW_HEIGHT, Component.translatable("star_stones.config.option." + name),
				(b, v) -> setter.accept(v)));
	}

	private void addTransport(GridLayout.RowHelper rows, String name, ModConfig.Transport value,
		Consumer<ModConfig.Transport> setter) {
		addLabel(rows, name);
		rows.addChild(CycleButton.builder((ModConfig.Transport v) -> Component.translatable("star_stones.config.transport."
				+ v.name()
					.toLowerCase(Locale.ROOT)), value)
			.withValues(ModConfig.Transport.values())
			.displayOnlyValue()
			.withTooltip(v -> tooltip(name))
			.create(0, 0, FIELD_WIDTH, ROW_HEIGHT, Component.translatable("star_stones.config.option." + name),
				(b, v) -> setter.accept(v)));
	}

	private static Tooltip tooltip(String name) {
		return Tooltip.create(Component.translatable("star_stones.config.option." + name + ".tooltip"));
	}

	private boolean isValid(NumberOption option) {
		String value = option.box.getValue();
		return !value.isEmpty() && !value.equals(".");
	}

	private void updateDoneButton() {
		if (doneButton != null)
			doneButton.active = numberOptions.stream()
				.allMatch(this::isValid);
	}

	private void saveAndClose() {
		for (NumberOption option : numberOptions)
			option.setter.accept(config, option.box.getValue());
		config.clamp();
		ModConfig.save(config);
		// Server settings apply right away in singleplayer and on an opened LAN world; on a remote server only the client
		// settings change
		if (minecraft.getConnection() == null || minecraft.hasSingleplayerServer())
			ModConfig.set(config);
		else
			ModConfig.get().mapWaypoints = config.mapWaypoints;
		onClose();
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}

	private record NumberOption(FilteredEditBox box, BiConsumer<ModConfig, String> setter) {
	}

}
