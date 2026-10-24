package net.harou.starstones;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import net.fabricmc.loader.api.FabricLoader;

/**
 * Settings in config/star_stones.json: client settings, read when the game starts, and server settings, read when a
 * server (or singleplayer world) starts.
 */
public class ModConfig {

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting()
		.create();
	private static final Path FILE = FabricLoader.getInstance()
		.getConfigDir()
		.resolve(StarStones.ID + ".json");

	private static ModConfig instance = new ModConfig();

	// Client

	/** Show known Starstones as waypoints in Xaero's Minimap and World Map, or JourneyMap */
	public boolean mapWaypoints = true;

	// Server

	/** Whether travelling from a Starstone costs experience. Scrolls are always free. */
	public boolean xpCost = true;
	/** Experience points per block of distance */
	public double xpPerBlock = 0.02;
	/** The most experience points a jump within a dimension costs */
	public int maxXpCost = 27;
	/** Experience points for a jump to another dimension */
	public int interdimensionalXpCost = 27;
	/** Whether Starstones in other dimensions can be reached */
	public boolean interdimensional = true;
	/** Whether mobs on leads travel along. When they can't, the jump fails instead of leaving them behind. */
	public Transport leashedMobs = Transport.ENABLED;
	/** Whether pets that follow their owner (wolves, cats, parrots) travel along. When they can't, they stay. */
	public Transport pets = Transport.ENABLED;
	/** Show where Starstones stand on BlueMap's web map (without their addresses) */
	public boolean blueMapMarkers = true;

	public enum Transport {
		ENABLED,
		SAME_DIMENSION,
		DISABLED;

		public boolean allows(boolean interdimensional) {
			return this == ENABLED || this == SAME_DIMENSION && !interdimensional;
		}
	}

	public static ModConfig get() {
		return instance;
	}

	public static void set(ModConfig config) {
		instance = config;
	}

	public static void load() {
		instance = readFromFile();
		save(instance);
	}

	/**
	 * Reads the settings from the config file, or returns defaults if it is missing or broken.
	 */
	public static ModConfig readFromFile() {
		ModConfig config = null;
		if (Files.exists(FILE)) {
			try (Reader reader = Files.newBufferedReader(FILE)) {
				config = GSON.fromJson(reader, ModConfig.class);
			} catch (Exception e) {
				StarStones.LOGGER.error("Failed to read config, using defaults", e);
			}
		}
		if (config == null)
			config = new ModConfig();
		config.clamp();
		return config;
	}

	public static void save(ModConfig config) {
		try (Writer writer = Files.newBufferedWriter(FILE)) {
			GSON.toJson(config, writer);
		} catch (IOException e) {
			StarStones.LOGGER.error("Failed to write config", e);
		}
	}

	public void clamp() {
		xpPerBlock = Math.max(0, xpPerBlock);
		maxXpCost = Math.max(0, maxXpCost);
		interdimensionalXpCost = Math.max(0, interdimensionalXpCost);
		// Unknown values in the file read as null
		if (leashedMobs == null)
			leashedMobs = Transport.ENABLED;
		if (pets == null)
			pets = Transport.ENABLED;
	}

}
