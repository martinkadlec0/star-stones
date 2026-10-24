package net.harou.starstones.client;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.mojang.blaze3d.platform.InputConstants;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.harou.starstones.address.Address;
import net.harou.starstones.block.StarstoneBlockEntity;
import net.harou.starstones.network.TravelPacket;
import net.harou.starstones.network.TravelResultPacket;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;

/**
 * The control panel of a Starstone: pick the four glyphs of an address and press the red button. The glyph keys sit in
 * two rectangular rings around the button, the lamps in the corners light up for each glyph entered. A failed jump
 * clears the address.
 */
public class TravelScreen extends Screen {

	// The keypad is a 6x6 grid of cells
	private static final int CELL = 22;
	private static final int KEY = 20;
	private static final int GRID = 6 * CELL - (CELL - KEY);
	private static final int PANEL_WIDTH = GRID + 24;
	private static final int PANEL_HEIGHT = 180;
	private static final int GRID_TOP = 24;

	// Cells of the inner ring and the outer ring (without corners), clockwise from the top left
	private static final int[][] INNER_RING = { { 1, 1 }, { 2, 1 }, { 3, 1 }, { 4, 1 }, { 4, 2 }, { 4, 3 }, { 4, 4 },
		{ 3, 4 }, { 2, 4 }, { 1, 4 }, { 1, 3 }, { 1, 2 } };
	private static final int[][] OUTER_RING = { { 1, 0 }, { 2, 0 }, { 3, 0 }, { 4, 0 }, { 5, 1 }, { 5, 2 }, { 5, 3 },
		{ 5, 4 }, { 4, 5 }, { 1, 5 }, { 0, 4 }, { 0, 3 }, { 0, 2 }, { 0, 1 } };
	private static final int[] ERASE_CELL = { 3, 5 };
	private static final int[] CLEAR_CELL = { 2, 5 };
	private static final int[][] LAMPS = { { 0, 0 }, { 5, 0 }, { 5, 5 }, { 0, 5 } };

	private static final int PANEL_EDGE = 0xFF0C0E14;
	// Night sky: a gradient from indigo to black, with nebulae and stars
	private static final int SKY_TOP = 0xFF1A1F3C;
	private static final int SKY_BOTTOM = 0xFF06070E;
	// Frame of vanilla windows around the panel, in dark colours close to the sky
	private static final int FRAME = 3;
	private static final int FRAME_OUTLINE = 0xFF000000;
	private static final int FRAME_LIGHT = 0xFF343B58;
	private static final int FRAME_SHADOW = 0xFF0A0C16;
	private static final int FRAME_FACE = 0xFF1C2033;
	// The key rings, translucent over the sky
	private static final int OUTER_BAND = 0x8C141828;
	private static final int INNER_BAND = 0x8C1E2438;
	private static final int BAND_EDGE = 0x30B8C7E8;
	// Nebulae as x, y (relative to the panel), radius and colour
	private static final int[][] NEBULAE = { { 30, 40, 34, 0x6A4C9C }, { 140, 120, 40, 0x2F7FA8 }, { 110, 30, 26, 0x8A3C7A },
		{ 40, 150, 30, 0x3C5AA0 } };
	private static final int[] STAR_COLORS = { 0xFFFFFF, 0xFFF2C4, 0xC8E4FF };
	private static final int STAR_COUNT = 70;
	// Same sky every time the screen opens
	private static final long SKY_SEED = 0x5747A12L;

	private record Star(int x, int y, int color, float brightness, float phase, boolean flare) {
	}

	private final List<Star> stars = new ArrayList<>();
	private static final int KEY_FACE = 0xFF3A4258;
	private static final int KEY_HOVER = 0xFF4E5874;
	private static final int KEY_LIGHT = 0xFF5C6784;
	private static final int KEY_SHADOW = 0xFF151820;
	private static final int GLYPH = 0xFF000000 | Address.GLYPH_COLOR;
	// This stone's address pulses between these
	private static final int RUNE_DIM = 0xFF5F9DBA;
	private static final int RUNE_BRIGHT = 0xFFE6FAFF;
	private static final int[][] GLOW_OFFSETS = { { -1, 0 }, { 1, 0 }, { 0, -1 }, { 0, 1 }, { -1, -1 }, { 1, -1 }, { -1, 1 },
		{ 1, 1 } };
	private static final int LATIN = 0xFF8A93AB;
	private static final int ERROR = 0xFFFF7A6A;
	private static final int LAMP_DARK = 0xFF3A2C22;
	private static final int LAMP_LIT = 0xFFFF9A2A;
	private static final int LAMP_SHINE = 0xFFFFD49A;
	// Selected glyph keys: pressed in
	private static final int PRESSED_FACE = 0xFF161A26;
	private static final int PRESSED_HOVER = 0xFF1F2434;

	private final BlockPos stone;
	private final Address ownAddress;
	private final List<Integer> entered = new ArrayList<>();
	private boolean waiting;
	@Nullable
	private Component status;

	private int left;
	private int top;

	public TravelScreen(BlockPos stone, Address ownAddress) {
		super(Component.translatable("star_stones.screen.title"));
		this.stone = stone;
		this.ownAddress = ownAddress;
	}

	@Override
	protected void init() {
		left = (width - PANEL_WIDTH) / 2;
		top = (height - PANEL_HEIGHT) / 2;

		stars.clear();
		RandomSource random = RandomSource.create(SKY_SEED);
		for (int i = 0; i < STAR_COUNT; i++)
			stars.add(new Star(2 + random.nextInt(PANEL_WIDTH - 4), 2 + random.nextInt(PANEL_HEIGHT - 4),
				STAR_COLORS[random.nextInt(STAR_COLORS.length)], .35f + random.nextFloat() * .65f,
				random.nextFloat() * Mth.TWO_PI, random.nextInt(12) == 0));

		for (int letter = 0; letter < Address.LETTERS; letter++) {
			int[] cell = letter < INNER_RING.length ? INNER_RING[letter] : OUTER_RING[letter - INNER_RING.length];
			addRenderableWidget(new GlyphKey(cellX(cell[0]), cellY(cell[1]), letter));
		}
		addRenderableWidget(new ActionKey(cellX(ERASE_CELL[0]), cellY(ERASE_CELL[1]), "\u2190",
			Component.translatable("star_stones.screen.erase"), this::erase));
		addRenderableWidget(new ActionKey(cellX(CLEAR_CELL[0]), cellY(CLEAR_CELL[1]), "\u00D7",
			Component.translatable("star_stones.screen.clear"), entered::clear));
		addRenderableWidget(new TravelButton(cellX(2), cellY(2), 2 * CELL - (CELL - KEY)));
	}

	private int cellX(int column) {
		return left + 12 + column * CELL;
	}

	private int cellY(int row) {
		return top + GRID_TOP + row * CELL;
	}

	@Override
	public void tick() {
		if (!(minecraft.level.getBlockEntity(stone) instanceof StarstoneBlockEntity)
			|| !minecraft.player.isWithinBlockInteractionRange(stone, 4))
			onClose();
	}

	// A letter appears only once in an address
	private void enter(int letter) {
		if (entered.size() < Address.LENGTH && !entered.contains(letter))
			entered.add(letter);
		status = null;
	}

	private void erase() {
		if (!entered.isEmpty())
			entered.removeLast();
		status = null;
	}

	private boolean canTravel() {
		return entered.size() == Address.LENGTH && !waiting;
	}

	private void travel() {
		if (!canTravel())
			return;
		waiting = true;
		ClientPlayNetworking.send(new TravelPacket(stone, Address.of(entered.stream()
			.mapToInt(Integer::intValue)
			.toArray())));
	}

	public void onResult(TravelResultPacket result) {
		waiting = false;
		if (result.success()) {
			onClose();
			return;
		}
		entered.clear();
		status = result.message()
			.orElse(null);
		minecraft.getSoundManager()
			.play(SimpleSoundInstance.forUI(SoundEvents.RESPAWN_ANCHOR_DEPLETE, 1));
	}

	@Override
	public boolean charTyped(CharacterEvent event) {
		int codepoint = Character.toUpperCase(event.codepoint());
		if (codepoint >= 'A' && codepoint <= 'Z') {
			enter(codepoint - 'A');
			return true;
		}
		return super.charTyped(event);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.key() == InputConstants.KEY_BACKSPACE) {
			erase();
			return true;
		}
		if (event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_NUMPADENTER) {
			travel();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	// Darkened world behind the panel, not the menu background
	@Override
	public boolean isInGameUi() {
		return true;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTicks) {
		// Night sky with the two rings behind the keys
		sky(graphics);
		band(graphics, 0, 5, OUTER_BAND);
		band(graphics, 1, 4, INNER_BAND);

		ownAddress(graphics);

		// Corner lamps, one per glyph entered
		for (int i = 0; i < LAMPS.length; i++) {
			int x = cellX(LAMPS[i][0]) + 4, y = cellY(LAMPS[i][1]) + 4;
			boolean lit = i < entered.size();
			graphics.fill(x - 1, y - 1, x + 13, y + 13, PANEL_EDGE);
			graphics.fill(x, y, x + 12, y + 12, lit ? LAMP_LIT : LAMP_DARK);
			if (lit)
				graphics.fill(x + 2, y + 2, x + 6, y + 6, LAMP_SHINE);
		}

		super.extractRenderState(graphics, mouseX, mouseY, partialTicks);

		if (status != null)
			graphics.centeredText(font, status, left + PANEL_WIDTH / 2, top + PANEL_HEIGHT - 16, ERROR);
	}

	/**
	 * The panel background: a gradient sky with soft nebulae and stars (some twinkling, a few with flares), in a dark
	 * vanilla window frame.
	 */
	private void sky(GuiGraphicsExtractor graphics) {
		int right = left + PANEL_WIDTH, bottom = top + PANEL_HEIGHT;
		frame(graphics);
		graphics.fillGradient(left, top, right, bottom, SKY_TOP, SKY_BOTTOM);

		// Nebulae: layers of a faint colour, smaller towards the middle
		for (int[] nebula : NEBULAE)
			for (int layer = 0; layer < 5; layer++) {
				int radius = nebula[2] * (5 - layer) / 5;
				graphics.fill(Math.max(left, left + nebula[0] - radius), Math.max(top, top + nebula[1] - radius * 2 / 3),
					Math.min(right, left + nebula[0] + radius), Math.min(bottom, top + nebula[1] + radius * 2 / 3),
					ARGB.color(14, nebula[3]));
			}

		float seconds = Util.getMillis() / 1000f;
		for (Star star : stars) {
			float twinkle = .75f + .25f * Mth.sin(seconds * 2 + star.phase());
			int color = ARGB.color(Mth.floor(255 * star.brightness() * twinkle), star.color());
			int x = left + star.x(), y = top + star.y();
			graphics.fill(x, y, x + 1, y + 1, color);
			if (star.flare()) {
				int arm = ARGB.color(Mth.floor(110 * star.brightness() * twinkle), star.color());
				graphics.fill(x - 2, y, x, y + 1, arm);
				graphics.fill(x + 1, y, x + 3, y + 1, arm);
				graphics.fill(x, y - 2, x + 1, y, arm);
				graphics.fill(x, y + 1, x + 1, y + 3, arm);
			}
		}

	}

	/**
	 * The frame of vanilla windows around the panel, in dark colours close to the sky: a black outline with rounded
	 * corners, a lighter edge at the top and left, and a shadow at the bottom and right.
	 */
	private void frame(GuiGraphicsExtractor graphics) {
		int x = left - FRAME, y = top - FRAME, w = PANEL_WIDTH + 2 * FRAME, h = PANEL_HEIGHT + 2 * FRAME;
		graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, FRAME_FACE);
		graphics.fill(x + 2, y, x + w - 2, y + 1, FRAME_OUTLINE);
		graphics.fill(x + 2, y + h - 1, x + w - 2, y + h, FRAME_OUTLINE);
		graphics.fill(x, y + 2, x + 1, y + h - 2, FRAME_OUTLINE);
		graphics.fill(x + w - 1, y + 2, x + w, y + h - 2, FRAME_OUTLINE);
		graphics.fill(x + 2, y + 1, x + w - 3, y + 3, FRAME_LIGHT);
		graphics.fill(x + 1, y + 2, x + 3, y + h - 3, FRAME_LIGHT);
		graphics.fill(x + 3, y + h - 3, x + w - 1, y + h - 1, FRAME_SHADOW);
		graphics.fill(x + w - 3, y + 3, x + w - 1, y + h - 2, FRAME_SHADOW);
		// Rounded corners: the outline steps in by a pixel; last, the edges would cover it
		for (int[] corner : new int[][] { { x + 1, y + 1 }, { x + w - 2, y + 1 }, { x + 1, y + h - 2 }, { x + w - 2, y + h - 2 } })
			graphics.fill(corner[0], corner[1], corner[0] + 1, corner[1] + 1, FRAME_OUTLINE);
	}

	// Background of a ring of cells, from cell "from" to cell "to" in both directions, with a faint edge
	private void band(GuiGraphicsExtractor graphics, int from, int to, int color) {
		int x0 = cellX(from) - 3, y0 = cellY(from) - 3, x1 = cellX(to) + KEY + 3, y1 = cellY(to) + KEY + 3;
		graphics.fill(x0, y0, x1, y1, color);
		graphics.outline(x0, y0, x1 - x0, y1 - y0, BAND_EDGE);
	}

	private static void bevel(GuiGraphicsExtractor graphics, int x, int y, int w, int h, int topLeft, int bottomRight,
		int face) {
		graphics.fill(x, y, x + w, y + h, bottomRight);
		graphics.fill(x, y, x + w - 1, y + h - 1, topLeft);
		graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, face);
	}

	// Holding shift shows the letters as Latin ones, the keys to type them
	private Component letter(int letter) {
		return minecraft.hasShiftDown() ? Component.literal(String.valueOf(Address.latin(letter))) : Address.glyph(letter);
	}

	// A glyph scaled up, centred on the point
	private void glyph(GuiGraphicsExtractor graphics, int letter, float centerX, float centerY, float scale, int color) {
		Component glyph = letter(letter);
		graphics.pose()
			.pushMatrix();
		graphics.pose()
			.translate(centerX, centerY);
		graphics.pose()
			.scale(scale, scale);
		// The width includes a pixel of spacing after the letter, and letters are 7 pixels tall
		graphics.pose()
			.translate(-(font.width(glyph) - 1) / 2f, -3.5f);
		graphics.text(font, glyph, 0, 0, color, false);
		graphics.pose()
			.popMatrix();
	}

	/**
	 * This stone's address at the top: larger glyphs that each pulse brighter and dimmer on their own, like runes.
	 */
	private void ownAddress(GuiGraphicsExtractor graphics) {
		float scale = 1.5f;
		int gap = 6;
		int[] widths = new int[Address.LENGTH];
		float total = gap * (Address.LENGTH - 1);
		for (int i = 0; i < Address.LENGTH; i++) {
			widths[i] = font.width(letter(ownAddress.letter(i)));
			total += widths[i] * scale;
		}
		float seconds = Util.getMillis() / 1000f;
		float x = left + (PANEL_WIDTH - total) / 2;
		for (int i = 0; i < Address.LENGTH; i++) {
			// Own speed and phase per glyph, so they don't pulse together
			float pulse = .5f + .5f * Mth.sin(seconds * (1.1f + .37f * i) + i * 1.9f);
			int color = ARGB.srgbLerp(pulse, RUNE_DIM, RUNE_BRIGHT);
			float centerX = x + widths[i] * scale / 2;
			// Glow: the glyph faintly around itself, stronger when bright
			int glow = ARGB.color(Mth.floor(40 + 50 * pulse), Address.GLYPH_COLOR);
			for (int[] offset : GLOW_OFFSETS)
				glyph(graphics, ownAddress.letter(i), centerX + offset[0], top + 11 + offset[1], scale, glow);
			glyph(graphics, ownAddress.letter(i), centerX, top + 11, scale, color);
			x += widths[i] * scale + gap;
		}
	}

	private abstract class Key extends AbstractWidget {

		Key(int x, int y, int size, Component message) {
			super(x, y, size, size, message);
		}

		@Override
		protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTicks) {
			bevel(graphics, getX(), getY(), width, height, KEY_LIGHT, KEY_SHADOW, isHovered() ? KEY_HOVER : KEY_FACE);
			drawFace(graphics);
		}

		protected abstract void drawFace(GuiGraphicsExtractor graphics);

		@Override
		protected void updateWidgetNarration(NarrationElementOutput output) {
			output.add(NarratedElementType.TITLE, getMessage());
		}
	}

	private class GlyphKey extends Key {
		private final int letter;

		GlyphKey(int x, int y, int letter) {
			super(x, y, KEY, Component.literal(String.valueOf(Address.latin(letter))));
			this.letter = letter;
		}

		// Part of the address entered so far: pressed into the panel, the glyph lit like the ones on the stone
		@Override
		protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY,
			float partialTicks) {
			if (!entered.contains(letter)) {
				super.extractWidgetRenderState(graphics, mouseX, mouseY, partialTicks);
				return;
			}
			int x = getX(), y = getY();
			bevel(graphics, x, y, width, height, KEY_SHADOW, KEY_LIGHT, isHovered() ? PRESSED_HOVER : PRESSED_FACE);
			float pulse = .5f + .5f * Mth.sin(Util.getMillis() / 300f + letter);
			glyph(graphics, letter, x + width / 2f + 1, y + height / 2f + 1, 2, ARGB.srgbLerp(pulse, GLYPH, RUNE_BRIGHT));
		}

		@Override
		protected void drawFace(GuiGraphicsExtractor graphics) {
			glyph(graphics, letter, getX() + width / 2f, getY() + height / 2f, 2, GLYPH);
		}

		@Override
		public void onClick(MouseButtonEvent event, boolean doubleClick) {
			enter(letter);
		}
	}

	private class ActionKey extends Key {
		private final String symbol;
		private final Runnable action;

		ActionKey(int x, int y, String symbol, Component name, Runnable action) {
			super(x, y, KEY, name);
			this.symbol = symbol;
			this.action = action;
			setTooltip(Tooltip.create(name));
		}

		@Override
		protected void drawFace(GuiGraphicsExtractor graphics) {
			graphics.centeredText(font, symbol, getX() + width / 2, getY() + 6, LATIN);
		}

		@Override
		public void onClick(MouseButtonEvent event, boolean doubleClick) {
			action.run();
			status = null;
		}
	}

	// The big red button in the middle
	private class TravelButton extends Key {

		TravelButton(int x, int y, int size) {
			super(x, y, size, Component.translatable("star_stones.screen.travel"));
		}

		@Override
		protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTicks) {
			boolean ready = canTravel();
			int face = !ready ? 0xFF5A1C1C : isHovered() ? 0xFFEE3A30 : 0xFFD12A24;
			// While the jump is on its way, the button throbs from dim to glowing
			float throb = 0;
			if (waiting) {
				throb = .5f + .5f * Mth.sin(Util.getMillis() / 110f);
				face = ARGB.srgbLerp(throb, 0xFF6A1E1A, 0xFFFF5A3C);
				graphics.fill(getX() - 3, getY() - 3, getX() + width + 3, getY() + height + 3,
					ARGB.color(Mth.floor(80 * throb), 0xFF4A30));
			}
			bevel(graphics, getX(), getY(), width, height, PANEL_EDGE, PANEL_EDGE, 0xFF2A0E0E);
			// Rounded dome: inset corners, highlight in the top left
			int x = getX() + 3, y = getY() + 3, size = width - 6;
			graphics.fill(x + 3, y, x + size - 3, y + size, face);
			graphics.fill(x, y + 3, x + size, y + size - 3, face);
			graphics.fill(x + 1, y + 1, x + size - 1, y + size - 1, face);
			if (ready || throb > .5f)
				graphics.fill(x + 6, y + 5, x + 14, y + 9, 0xFFFF8A7A);
		}

		@Override
		protected void drawFace(GuiGraphicsExtractor graphics) {
		}

		@Override
		public void onClick(MouseButtonEvent event, boolean doubleClick) {
			travel();
		}
	}

}
