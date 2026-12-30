package io.github.kirisamepure.dontcatchacold.client.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.mojang.logging.LogUtils;
import io.github.kirisamepure.dontcatchacold.DontCatchACold;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;

/** Stored in config/dontcatchacold.json. */
public final class ClientConfig {
	private static final Logger LOGGER = LogUtils.getLogger();
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path PATH = FabricLoader.getInstance().getConfigDir().resolve(DontCatchACold.MOD_ID + ".json");

	private static ClientConfig instance = new ClientConfig();

	/** No raindrops on the lens in creative mode. */
	public boolean disableLensRainInCreative = true;

	private ClientConfig() {
	}

	public static ClientConfig get() {
		return instance;
	}

	public static void load() {
		if (Files.exists(PATH)) {
			try {
				ClientConfig loaded = GSON.fromJson(Files.readString(PATH), ClientConfig.class);

				if (loaded != null) {
					instance = loaded;
				}
			} catch (IOException | JsonParseException e) {
				// Keeps the broken file, so that it can be repaired
				LOGGER.warn("Could not read {}, using the default options", PATH, e);
				return;
			}
		}

		instance.save();
	}

	public void save() {
		try {
			Files.createDirectories(PATH.getParent());
			Files.writeString(PATH, GSON.toJson(this));
		} catch (IOException e) {
			LOGGER.warn("Could not save {}", PATH, e);
		}
	}
}
