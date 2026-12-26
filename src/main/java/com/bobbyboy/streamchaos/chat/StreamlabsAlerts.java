package com.bobbyboy.streamchaos.chat;

import com.google.gson.*;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** Donations and follows from the streamer's own Streamlabs account. Needed for Twitch follows, YouTube subscribers and tip-page donations. */
public class StreamlabsAlerts extends ChatSource {
	static String url = "wss://sockets.streamlabs.com/socket.io/";
	private final String token;

	public StreamlabsAlerts(String token, Listener l) {
		super(null, "streamlabs", l);
		this.token = token.trim();
	}

	@Override protected void run() throws Exception {
		try (Socket s = new Socket(url + "?EIO=3&transport=websocket&token=" + URLEncoder.encode(token, StandardCharsets.UTF_8))) {
			long nextPing = System.currentTimeMillis() + 20_000, opened = System.currentTimeMillis();
			while (!closed) {
				long now = System.currentTimeMillis();
				if (now >= nextPing) { s.send("2"); nextPing = now + 20_000; }
				String text = s.next(1000);
				if (text == null) {
					if (!isLive() && now - opened > 25_000) throw new SetupProblem("Key didn't work");
					continue;
				}
				if (text.startsWith("40")) set(true, "Connected!");
				else if (text.startsWith("44")) throw new SetupProblem("Key didn't work");
				else if (text.startsWith("41")) return;
				else if (text.startsWith("42")) {
					try { read(JsonParser.parseString(text.substring(2)).getAsJsonArray()); }
					catch (JsonParseException | IllegalStateException | NumberFormatException | IndexOutOfBoundsException ignored) { }
				}
			}
		}
	}

	private void read(JsonArray packet) {
		if (!packet.get(0).getAsString().equals("event")) return;
		JsonObject event = packet.get(1).getAsJsonObject();
		String type = str(event, "type"), from = str(event, "for");
		JsonElement body = event.get("message");
		if (body == null) return;
		for (JsonElement e : body.isJsonArray() ? body.getAsJsonArray() : List.of(body)) {
			if (!e.isJsonObject()) continue;
			JsonObject m = e.getAsJsonObject();
			Platform p = switch (from) {
				case "youtube_account" -> Platform.YOUTUBE;
				case "kick_account" -> Platform.KICK;
				case "tiktok_account" -> Platform.TIKTOK;
				default -> Platform.TWITCH;
			};
			String name = first(m, "name", "from", "display_name");
			switch (type) {
				case "donation" -> {
					String shown = first(m, "formatted_amount", "formattedAmount", "amount");
					double usd = str(m, "currency").isEmpty() ? Alert.toUsd(shown) : Alert.toUsd(Double.parseDouble(str(m, "amount").replace(",", "")), str(m, "currency"));
					alert(new Alert(Alert.Kind.DONATION, "Streamlabs", 0xFF31C3A2, name, "donated " + shown, usd, str(m, "message")));
				}
				case "follow" -> alert(Alert.follow(p, name));
				case "bits" -> alert(Alert.donation(p, name, "cheered " + str(m, "amount") + " bits", Double.parseDouble(str(m, "amount")) / 100, str(m, "message")));
				case "superchat" -> alert(Alert.donation(p, name, "sent " + first(m, "displayString", "amount"), Alert.toUsd(str(m, "displayString")), first(m, "comment", "message")));
				case "subscription", "resub" -> {
					if (p == Platform.TWITCH) alert(Alert.donation(p, name, "subscribed!", 5, str(m, "message")));
				}
				default -> { }
			}
		}
	}

	static String first(JsonObject o, String... names) {
		for (String n : names) if (!str(o, n).isEmpty()) return str(o, n);
		return "";
	}
	static String str(JsonObject o, String name) { return o.has(name) && o.get(name).isJsonPrimitive() ? o.get(name).getAsString() : ""; }
}
