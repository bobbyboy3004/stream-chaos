package com.bobbyboy.streamchaos;

import com.bobbyboy.streamchaos.chat.Platform;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

public class ChaosConfig {
	public enum Mode { AUTO, ALWAYS, OFF }
	public enum Corner {
		TOP_LEFT("Top left"), TOP_RIGHT("Top right"), BOTTOM_LEFT("Bottom left"), BOTTOM_RIGHT("Bottom right");
		public final String label;
		Corner(String label) { this.label = label; }
	}

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	/** False until they press "I agree" on the flashing lights warning. The mod does nothing before that. */
	public boolean agreed = false;
	/** Leaves out everything that flashes. On until someone picks all effects. */
	public boolean lessFlashing = true;
	public boolean multiStream = false;
	public Set<String> platforms = new LinkedHashSet<>();
	public Map<String, String> usernames = new LinkedHashMap<>();
	public String tiktokKey = "";
	public String streamlabsKey = "";
	public boolean donations = true, follows = true;
	public Corner corner = Corner.TOP_LEFT;
	/** Percent of the full size. */
	public int boardSize = 65, cardSize = 65;
	public int maxCards = 3;
	/** See-through scoreboard. */
	public boolean clearBoard = false;
	public boolean timers = true;
	/** Chance in percent, every minute, for the secret STOP event, and again for one of the other nine. */
	public int secretChance = 10;
	/** Blocks still to mine if you quit while everything was red. */
	public int redLeft = 0;
	/** Chance in percent that super chaos starts after a vote. */
	public int superChance = 40;
	public boolean donorEvents = true;
	public int voteSeconds = 30;
	public int breakSeconds = 120;
	public Mode mode = Mode.AUTO;
	public Set<String> disabledEvents = new LinkedHashSet<>();

	public boolean on(Platform p) { return platforms.contains(p.name()); }
	public String user(Platform p) { return usernames.getOrDefault(p.name(), "").trim(); }

	/** One platform at a time, unless multi-stream is on. */
	public void toggle(Platform p) {
		if (platforms.remove(p.name())) return;
		if (!multiStream) platforms.clear();
		platforms.add(p.name());
	}

	public void setMulti(boolean multi) {
		multiStream = multi;
		if (!multi && platforms.size() > 1) {
			String first = platforms.iterator().next();
			platforms.clear();
			platforms.add(first);
		}
	}

	public static ChaosConfig load(Path file) {
		try {
			if (Files.exists(file)) {
				ChaosConfig c = GSON.fromJson(Files.readString(file), ChaosConfig.class);
				if (c != null) return c.clean();
			}
		} catch (Exception e) {
			System.err.println("[Stream Chaos] Could not read settings, using defaults: " + e.getMessage());
		}
		return new ChaosConfig();
	}

	private ChaosConfig clean() {
		if (platforms == null) platforms = new LinkedHashSet<>();
		if (usernames == null) usernames = new LinkedHashMap<>();
		if (disabledEvents == null) disabledEvents = new LinkedHashSet<>();
		if (tiktokKey == null) tiktokKey = "";
		if (streamlabsKey == null) streamlabsKey = "";
		if (corner == null) corner = Corner.TOP_LEFT;
		if (mode == null) mode = Mode.AUTO;
		voteSeconds = Math.max(10, Math.min(90, voteSeconds));
		boardSize = Math.max(30, Math.min(150, boardSize));
		cardSize = Math.max(30, Math.min(150, cardSize));
		maxCards = Math.max(1, Math.min(8, maxCards));
		secretChance = Math.max(0, Math.min(100, secretChance));
		superChance = Math.max(0, Math.min(100, superChance));
		breakSeconds = Math.max(5, Math.min(300, breakSeconds));
		return this;
	}

	public void save(Path file) {
		try {
			Files.createDirectories(file.getParent());
			Files.writeString(file, GSON.toJson(this));
		} catch (IOException e) {
			System.err.println("[Stream Chaos] Could not save settings: " + e.getMessage());
		}
	}
}
