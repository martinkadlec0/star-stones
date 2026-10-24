package net.harou.starstones.address;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.mojang.serialization.Codec;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;

/**
 * Four different letters of the 26 letter alphabet, shown on the north, east, south and west side of a Starstone. Stored
 * as one number in base 26, first letter first.
 */
public record Address(int value) {

	public static final int LENGTH = 4;
	public static final int LETTERS = 26;
	public static final int COUNT = LETTERS * LETTERS * LETTERS * LETTERS;
	// Addresses without a repeated letter, the only ones that can be entered in the travel screen
	public static final int VALID_COUNT = LETTERS * (LETTERS - 1) * (LETTERS - 2) * (LETTERS - 3);

	// The enchanting table font: shows the Latin letters as the Standard Galactic Alphabet
	public static final FontDescription GLYPH_FONT = new FontDescription.Resource(Identifier.withDefaultNamespace("alt"));
	// Glow of the glyphs, on the stone, in the travel screen and in tooltips (RGB)
	public static final int GLYPH_COLOR = 0x9FE6FF;

	public static final Codec<Address> CODEC = Codec.intRange(0, COUNT - 1)
		.xmap(Address::new, Address::value);
	public static final StreamCodec<ByteBuf, Address> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(Address::new,
		Address::value);

	public static Address of(int[] letters) {
		int value = 0;
		for (int letter : letters)
			value = value * LETTERS + letter;
		return new Address(value);
	}

	/**
	 * A random address with four different letters.
	 */
	public static Address random(RandomSource random) {
		List<Integer> letters = new ArrayList<>();
		for (int letter = 0; letter < LETTERS; letter++)
			letters.add(letter);
		int[] picked = new int[LENGTH];
		for (int i = 0; i < LENGTH; i++)
			picked[i] = letters.remove(random.nextInt(letters.size()));
		return of(picked);
	}

	/**
	 * Whether no letter repeats.
	 */
	public boolean isValid() {
		for (int i = 0; i < LENGTH; i++)
			for (int j = i + 1; j < LENGTH; j++)
				if (letter(i) == letter(j))
					return false;
		return true;
	}

	/**
	 * The next valid address after this one, wrapping around.
	 */
	public Address next() {
		Address next = this;
		do
			next = new Address((next.value + 1) % COUNT);
		while (!next.isValid());
		return next;
	}

	/**
	 * Letter at the given position, 0 (first) to 3 (last), as 0 to 25.
	 */
	public int letter(int index) {
		int value = this.value;
		for (int i = LENGTH - 1; i > index; i--)
			value /= LETTERS;
		return value % LETTERS;
	}

	public static char latin(int letter) {
		return (char) ('A' + letter);
	}

	/**
	 * The address in Latin letters, as typed in commands.
	 */
	public String latin() {
		StringBuilder builder = new StringBuilder();
		for (int i = 0; i < LENGTH; i++)
			builder.append(latin(letter(i)));
		return builder.toString();
	}

	/**
	 * Reads four Latin letters (any case).
	 *
	 * @return the address, or null if it isn't four letters
	 */
	@Nullable
	public static Address parse(String text) {
		if (text.length() != LENGTH)
			return null;
		int[] letters = new int[LENGTH];
		for (int i = 0; i < LENGTH; i++) {
			char c = Character.toUpperCase(text.charAt(i));
			if (c < 'A' || c > 'Z')
				return null;
			letters[i] = c - 'A';
		}
		return of(letters);
	}

	/**
	 * A single letter drawn as a glyph.
	 */
	public static MutableComponent glyph(int letter) {
		return Component.literal(String.valueOf(Character.toLowerCase(latin(letter))))
			.withStyle(style -> style.withFont(GLYPH_FONT));
	}

	/**
	 * The glyphs with a small gap between them (a space in the default font), so it's clear where one ends.
	 */
	public MutableComponent spacedGlyphs() {
		MutableComponent glyphs = Component.empty();
		for (int i = 0; i < LENGTH; i++) {
			if (i > 0)
				glyphs.append(" ");
			glyphs.append(glyph(letter(i)));
		}
		return glyphs;
	}

}
