package com.bobbyboy.streamchaos.chat;

import com.google.gson.*;
import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reads the same public chat feed the YouTube website uses, so no API key is needed. */
public class YouTubeChat extends ChatSource {
	static String base = "https://www.youtube.com";

	public YouTubeChat(String user, Listener l) { super(Platform.YOUTUBE, user.trim(), l); }

	static String pagePath(String user) {
		Matcher video = Pattern.compile("(?:v=|youtu\\.be/|/live/)([\\w-]{11})").matcher(user);
		if (video.find()) return "/watch?v=" + video.group(1);
		String name = user.replaceAll("^.*youtube\\.com/", "").replaceAll("^channel/", "").replaceAll("[/?].*$", "").replace(" ", "");
		if (name.matches("UC[\\w-]{22}")) return "/channel/" + name + "/live";
		name = name.replace("@", "");
		return "/@" + java.net.URLEncoder.encode(name, StandardCharsets.UTF_8) + "/live";
	}

	@Override protected void run() throws Exception {
		if (user.isEmpty()) throw new SetupProblem("Enter your username");
		HttpRequest page = HttpRequest.newBuilder(URI.create(base + pagePath(user))).timeout(Duration.ofSeconds(25))
				.header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36")
				.header("Accept-Language", "en-US,en;q=0.9").header("Cookie", "SOCS=CAI").GET().build();
		HttpResponse<String> r = HTTP.send(page, HttpResponse.BodyHandlers.ofString());
		if (r.statusCode() == 404) throw new SetupProblem("Channel not found, try your @handle");
		if (r.statusCode() != 200) throw new java.io.IOException("YouTube page answered " + r.statusCode());
		String html = r.body();
		int chatAt = html.indexOf("\"liveChatRenderer\"");
		if (!html.contains("<link rel=\"canonical\" href=\"https://www.youtube.com/watch?v=") || chatAt < 0
				|| html.contains("\"isReplay\":true") || html.contains("\"isUpcoming\":true"))
			throw new NotLive("Waiting for stream");

		String key = find(html, 0, "\"INNERTUBE_API_KEY\":\"([^\"]+)\"");
		String version = find(html, 0, "\"clientVersion\":\"([\\d.]+)\"");
		String top = find(html, chatAt, "\"continuation\":\"([^\"]+)\"");
		String next = allMessages(top);
		boolean first = true;
		int failures = 0;
		while (!closed && next != null) {
			JsonObject client = new JsonObject();
			client.addProperty("clientName", "WEB");
			client.addProperty("clientVersion", version);
			JsonObject context = new JsonObject();
			context.add("client", client);
			JsonObject body = new JsonObject();
			body.add("context", context);
			body.addProperty("continuation", next);
			HttpResponse<String> res = HTTP.send(HttpRequest.newBuilder(URI.create(base + "/youtubei/v1/live_chat/get_live_chat?key=" + key))
					.timeout(Duration.ofSeconds(20)).header("Content-Type", "application/json")
					.POST(HttpRequest.BodyPublishers.ofString(body.toString())).build(), HttpResponse.BodyHandlers.ofString());
			if (res.statusCode() != 200) {
				if (first && !next.equals(top)) { next = top; continue; } // fall back to the "Top chat" view
				if (++failures > 4) throw new java.io.IOException("YouTube chat answered " + res.statusCode());
				Thread.sleep(3000L * failures);
				continue;
			}
			failures = 0;
			JsonObject chat = obj(obj(JsonParser.parseString(res.body()).getAsJsonObject(), "continuationContents"), "liveChatContinuation");
			if (chat == null) {
				if (first && !next.equals(top)) { next = top; continue; }
				throw new NotLive("Stream ended");
			}
			set(true, "Live!");
			if (!first && chat.has("actions")) for (JsonElement a : chat.getAsJsonArray("actions")) read(a.getAsJsonObject());
			first = false; // the first batch is old chat, so it never counts as votes
			next = null;
			long wait = 1500;
			if (chat.has("continuations")) {
				JsonObject c = chat.getAsJsonArray("continuations").get(0).getAsJsonObject();
				for (String kind : new String[] {"invalidationContinuationData", "timedContinuationData", "reloadContinuationData"}) {
					JsonObject d = obj(c, kind);
					if (d == null) continue;
					next = d.get("continuation").getAsString();
					if (d.has("timeoutMs")) wait = d.get("timeoutMs").getAsLong();
					break;
				}
			}
			Thread.sleep(Math.max(1000, Math.min(wait, 3000)));
		}
		if (!closed) throw new NotLive("Stream ended");
	}

	private void read(JsonObject action) {
		JsonObject item = obj(obj(action, "addChatItemAction"), "item");
		JsonObject m = obj(item, "liveChatTextMessageRenderer"), paid = obj(item, "liveChatPaidMessageRenderer");
		if (paid == null) paid = obj(item, "liveChatPaidStickerRenderer");
		JsonObject member = obj(item, "liveChatMembershipItemRenderer");
		if (paid != null) {
			String amount = simple(paid, "purchaseAmountText");
			alert(Alert.donation(platform, simple(paid, "authorName"), "sent " + amount, Alert.toUsd(amount), runs(obj(paid, "message"))));
			m = paid;
		} else if (member != null) {
			alert(Alert.donation(platform, simple(member, "authorName"), "became a member!", 5, runs(obj(member, "message"))));
			return;
		}
		JsonObject message = obj(m, "message");
		if (message == null || !message.has("runs") || !m.has("authorExternalChannelId")) return;
		chat(m.get("authorExternalChannelId").getAsString(), simple(m, "authorName"), runs(message));
	}

	private static String simple(JsonObject o, String key) {
		JsonObject t = obj(o, key);
		return t != null && t.has("simpleText") ? t.get("simpleText").getAsString() : runs(t);
	}

	private static String runs(JsonObject message) {
		if (message == null || !message.has("runs")) return "";
		StringBuilder text = new StringBuilder();
		for (JsonElement run : message.getAsJsonArray("runs")) {
			JsonObject o = run.getAsJsonObject();
			if (o.has("text")) text.append(o.get("text").getAsString());
		}
		return text.toString();
	}

	private static JsonObject obj(JsonObject o, String key) {
		return o != null && o.has(key) && o.get(key).isJsonObject() ? o.getAsJsonObject(key) : null;
	}

	private static String find(String html, int from, String regex) throws java.io.IOException {
		Matcher m = Pattern.compile(regex).matcher(html);
		if (!m.find(from)) throw new java.io.IOException("YouTube changed its page: " + regex);
		return m.group(1);
	}

	/** "Top chat" hides repeated messages like 1, 1, 1. One byte in the token switches to all messages. */
	static String allMessages(String top) {
		try {
			byte[] b = Base64.getMimeDecoder().decode(java.net.URLDecoder.decode(top, StandardCharsets.UTF_8).replace('-', '+').replace('_', '/'));
			int at = -1;
			for (int i = 0; i < b.length - 1; i++) if (b[i] == 8 && b[i + 1] == 4) { if (at >= 0) return top; at = i; }
			if (at < 0) return top;
			b[at + 1] = 1;
			return Base64.getEncoder().encodeToString(b).replace('+', '-').replace('/', '_');
		} catch (IllegalArgumentException e) {
			return top;
		}
	}
}
