package com.bobbyboy.streamchaos.chat;

import com.google.gson.*;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/** TikTok has no public chat feed, so this goes through Euler Stream (eulerstream.com) with the streamer's own free key. */
public class TikTokChat extends ChatSource {
	static String chatUrl = "wss://ws.eulerstream.com";
	private final String key;

	public TikTokChat(String user, String key, Listener l) {
		super(Platform.TIKTOK, user.replaceAll(".*tiktok\\.com/", "").replaceAll("/.*$", "").replace("@", "").trim(), l);
		this.key = key.trim();
	}

	@Override protected void run() throws Exception {
		if (user.isEmpty()) throw new SetupProblem("Enter your username");
		if (key.isEmpty()) throw new SetupProblem("Needs a free Euler key");
		String url = chatUrl + "?uniqueId=" + URLEncoder.encode(user, StandardCharsets.UTF_8) + "&apiKey=" + URLEncoder.encode(key, StandardCharsets.UTF_8);
		try (Socket s = new Socket(url)) {
			while (!closed) {
				String text;
				try {
					text = s.next(1000);
				} catch (java.io.IOException e) {
					switch (s.closeCode) {
						case 4404 -> throw new NotLive("Waiting for stream");
						case 4005 -> throw new NotLive("Stream ended");
						case 4401, 4403 -> throw new SetupProblem("TikTok key didn't work");
						case 4429 -> throw new SetupProblem("TikTok key hit its limit");
						default -> throw e;
					}
				}
				if (text == null) continue;
				set(true, "Live!");
				try { read(JsonParser.parseString(text)); } catch (JsonParseException | IllegalStateException ignored) { }
			}
		}
	}

	private void read(JsonElement e) {
		if (e.isJsonArray()) { e.getAsJsonArray().forEach(this::read); return; }
		if (!e.isJsonObject()) return;
		JsonObject o = e.getAsJsonObject();
		if (o.has("messages")) read(o.get("messages"));
		String type = str(o, "type");
		if (!type.matches("Webcast(Chat|Gift|Social)Message") || !o.has("data")) return;
		JsonObject d = o.getAsJsonObject("data");
		JsonObject u = d.has("user") && d.get("user").isJsonObject() ? d.getAsJsonObject("user") : d;
		String name = first(u, "nickname", "uniqueId", "displayId", "username");
		if (type.equals("WebcastSocialMessage")) {
			if (str(d, "action").equals("1") || (d.has("common") && d.get("common").toString().contains("_follow_"))) alert(Alert.follow(platform, name));
			return;
		}
		if (type.equals("WebcastGiftMessage")) {
			JsonObject gift = d.has("giftDetails") && d.get("giftDetails").isJsonObject() ? d.getAsJsonObject("giftDetails") : d;
			String done = str(d, "repeatEnd");
			if (first(gift, "giftType") != null && str(gift, "giftType").equals("1") && !done.equals("1") && !done.equals("true")) return; // wait for the combo to finish
			int count = Math.max(1, number(d, "repeatCount")), coins = Math.max(1, number(gift, "diamondCount")) * count;
			String what = first(gift, "giftName", "name");
			alert(Alert.donation(platform, name, "sent " + (what == null ? "a gift" : what) + (count > 1 ? " x" + count : "") + " (" + coins + (coins == 1 ? " coin)" : " coins)"), coins * 0.013, ""));
			return;
		}
		chat(first(u, "uniqueId", "displayId", "username", "userId", "id"), name, first(d, "comment", "content"));
	}

	private static int number(JsonObject o, String name) {
		String s = str(o, name);
		return s.matches("\\d{1,8}") ? Integer.parseInt(s) : 0;
	}

	private static String first(JsonObject o, String... names) {
		for (String n : names) if (!str(o, n).isEmpty()) return str(o, n);
		return null;
	}

	private static String str(JsonObject o, String name) {
		return o.has(name) && o.get(name).isJsonPrimitive() ? o.get(name).getAsString() : "";
	}
}
