package com.bobbyboy.streamchaos.chat;

import com.google.gson.*;
import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Locale;
import java.util.UUID;

/** Kick's guest chat (Centrifugo, which replaced Pusher in October 2026). Also accepts a chatroom number instead of a username. */
public class KickChat extends ChatSource {
	static String realtime = "https://web.kick.com/api/v1/realtime";
	static String channelUrl = "https://kick.com/api/v2/channels/";
	private final String guest = UUID.randomUUID().toString();

	public KickChat(String user, Listener l) {
		super(Platform.KICK, user.toLowerCase(Locale.ROOT).replaceAll(".*kick\\.com/", "").replaceAll("[^a-z0-9_-]", ""), l);
	}

	@Override protected void run() throws Exception {
		if (user.isEmpty()) throw new SetupProblem("Enter your username");
		boolean byNumber = user.matches("\\d+");
		String room = user, channelId = null;
		boolean live = true;
		if (!byNumber) {
			JsonObject channel = lookup();
			room = channel.getAsJsonObject("chatroom").get("id").getAsString();
			channelId = channel.has("id") ? channel.get("id").getAsString() : null;
			live = streaming(channel);
		}
		try (Socket s = new Socket(address())) {
			int id = 1;
			s.send("{\"id\":" + id++ + ",\"connect\":{\"token\":\"" + token() + "\",\"name\":\"js\"}}");
			for (String c : channelId == null ? new String[] {"chatrooms." + room + ".v2"}
					: new String[] {"chatrooms." + room + ".v2", "chatroom_" + room, "channel." + channelId, "channel_" + channelId})
				s.send("{\"id\":" + id++ + ",\"subscribe\":{\"channel\":\"" + c + "\"}}");
			long start = System.currentTimeMillis(), nextCheck = start + 60_000, refresh = start + 40 * 60_000, lastHeard = start;
			while (!closed) {
				long now = System.currentTimeMillis();
				if (!byNumber && now >= nextCheck) {
					try {
						live = streaming(lookup());
						set(live, live ? "Live!" : "Chat ready, waiting for stream");
					} catch (SetupProblem | java.io.IOException ignored) { } // keep the last answer
					nextCheck = now + 60_000;
				}
				if (now >= refresh) {
					s.send("{\"id\":" + id++ + ",\"refresh\":{\"token\":\"" + token() + "\"}}");
					refresh = now + 40 * 60_000;
				}
				String block = s.next(1000);
				if (block == null) {
					if (now - lastHeard > 60_000) return; // the server says hi every 25 seconds, so this line is dead
					continue;
				}
				lastHeard = now;
				for (String line : block.split("\n")) {
					if (line.isBlank()) continue;
					if (line.trim().equals("{}")) { s.send("{}"); continue; }
					JsonObject o = JsonParser.parseString(line).getAsJsonObject();
					if (o.has("error")) throw new java.io.IOException("Kick refused: " + o.get("error"));
					if (o.has("connect")) set(live, live ? "Live!" : "Chat ready, waiting for stream");
					JsonObject push = o.has("push") ? o.getAsJsonObject("push") : null;
					if (push == null || !push.has("pub")) continue;
					try { read(push.getAsJsonObject("pub").getAsJsonObject("data")); }
					catch (IllegalStateException | ClassCastException | NullPointerException | JsonParseException ignored) { }
				}
			}
		}
	}

	private void read(JsonObject o) {
		String event = o.get("event").getAsString();
		event = event.substring(event.lastIndexOf('\\') + 1);
		JsonObject d = o.get("data").isJsonPrimitive() ? JsonParser.parseString(o.get("data").getAsString()).getAsJsonObject() : o.getAsJsonObject("data");
		switch (event) {
			case "ChatMessageEvent" -> chat(d.getAsJsonObject("sender").get("username").getAsString(), d.get("content").getAsString());
			case "SubscriptionEvent" -> alert(Alert.donation(platform, StreamlabsAlerts.str(d, "username"), "subscribed!", 5, ""));
			case "GiftedSubscriptionsEvent" -> {
				int n = d.has("gifted_usernames") ? d.getAsJsonArray("gifted_usernames").size() : 1;
				alert(Alert.donation(platform, StreamlabsAlerts.str(d, "gifter_username"), "gifted " + n + (n == 1 ? " sub!" : " subs!"), 5 * n, ""));
			}
			case "KicksGifted" -> {
				JsonObject gift = d.getAsJsonObject("gift");
				int kicks = gift.get("amount").getAsInt();
				alert(Alert.donation(platform, d.getAsJsonObject("sender").get("username").getAsString(), "sent " + kicks + " Kicks", kicks / 100.0, StreamlabsAlerts.str(d, "message")));
			}
			case "FollowersUpdated" -> {
				String name = StreamlabsAlerts.str(d, "username"); // Kick doesn't always say who it was
				if (!name.isEmpty() && d.has("followed") && d.get("followed").getAsBoolean()) alert(Alert.follow(platform, name));
			}
			default -> { }
		}
	}

	private static boolean streaming(JsonObject channel) {
		return channel.has("livestream") && !channel.get("livestream").isJsonNull();
	}

	private JsonObject lookup() throws Exception {
		var r = get(channelUrl + user);
		if (r.statusCode() == 404) throw new SetupProblem("Username not found");
		if (r.statusCode() != 200) throw new SetupProblem("Kick said no: use chatroom number");
		return JsonParser.parseString(r.body()).getAsJsonObject();
	}

	private static JsonObject post(String url, String body) throws Exception {
		HttpResponse<String> r = HTTP.send(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(20))
				.header("Content-Type", "application/json").header("Accept", "application/json")
				.POST(HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
		if (r.statusCode() / 100 != 2) throw new java.io.IOException("Kick chat server answered " + r.statusCode());
		return JsonParser.parseString(r.body()).getAsJsonObject().getAsJsonObject("data");
	}

	/** Kick tells us which chat server to use, so it keeps working when they move it. */
	private String address() throws Exception {
		JsonObject data = post(realtime + "/connection", "{\"client\":{\"id\":\"" + guest + "\",\"type\":\"web\"},\"capabilities\":{\"accepted_providers\":[{\"provider\":\"centrifugo\"}]}}");
		for (JsonElement e : data.getAsJsonArray("connections")) {
			JsonObject c = e.getAsJsonObject();
			if (c.get("provider").getAsString().equals("centrifugo")) return c.getAsJsonObject("credentials").get("url").getAsString();
		}
		throw new java.io.IOException("Kick didn't offer a chat server this mod knows");
	}

	private String token() throws Exception {
		return post(realtime + "/auth/connection", "{\"client_id\":\"" + guest + "\"}").get("token").getAsString();
	}
}
