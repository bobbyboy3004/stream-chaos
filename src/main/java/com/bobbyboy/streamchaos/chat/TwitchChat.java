package com.bobbyboy.streamchaos.chat;

import java.util.Locale;

/** Twitch lets anyone read chat as an anonymous "justinfan" guest, so only the username is needed. */
public class TwitchChat extends ChatSource {
	static String chatUrl = "wss://irc-ws.chat.twitch.tv:443";
	static String liveUrl = "https://decapi.me/twitch/uptime/";

	public TwitchChat(String user, Listener l) {
		super(Platform.TWITCH, user.toLowerCase(Locale.ROOT).replaceAll(".*twitch\\.tv/", "").replaceAll("[^a-z0-9_]", ""), l);
	}

	@Override protected void run() throws Exception {
		if (user.isEmpty()) throw new SetupProblem("Enter your username");
		try (Socket s = new Socket(chatUrl)) {
			s.send("CAP REQ :twitch.tv/tags twitch.tv/commands"); // adds bits and subs
			s.send("NICK justinfan" + (10000 + (int) (Math.random() * 80000)));
			s.send("JOIN #" + user);
			long nextCheck = 0, lastHeard = System.currentTimeMillis();
			while (!closed) {
				long now = System.currentTimeMillis();
				if (now >= nextCheck) {
					boolean live = isStreaming();
					set(live, live ? "Live!" : "Chat ready, waiting for stream");
					nextCheck = now + 60_000;
				}
				String block = s.next(1000);
				if (block == null) {
					if (now - lastHeard > 360_000) return; // Twitch pings every 5 minutes, so this line is dead
					continue;
				}
				lastHeard = now;
				for (String line : block.split("\r\n")) {
					if (line.startsWith("PING")) { s.send("PONG" + line.substring(4)); continue; }
					String tags = "";
					if (line.startsWith("@") && line.indexOf(' ') > 0) {
						tags = line.substring(1, line.indexOf(' '));
						line = line.substring(line.indexOf(' ') + 1);
					}
					if (line.contains(" USERNOTICE #")) { sub(tags, line); continue; }
					int at = line.indexOf(" PRIVMSG #");
					int bang = line.indexOf('!');
					if (at < 0 || bang < 1 || bang > at) continue;
					int text = line.indexOf(" :", at);
					if (text < 0) continue;
					String said = line.substring(text + 2);
					chat(line.substring(1, bang), tag(tags, "display-name"), said);
					String bits = tag(tags, "bits");
					if (bits.matches("\\d{1,9}")) {
						String name = tag(tags, "display-name").isEmpty() ? line.substring(1, bang) : tag(tags, "display-name");
						alert(Alert.donation(platform, name, "cheered " + bits + " bits", Integer.parseInt(bits) / 100.0, said.replaceAll("(?i)\\bcheer\\d+\\b", "")));
					}
				}
			}
		}
	}

	private void sub(String tags, String line) {
		String name = tag(tags, "display-name"), kind = tag(tags, "msg-id");
		int text = line.indexOf(" :", line.indexOf("USERNOTICE"));
		String said = text > 0 ? line.substring(text + 2) : "";
		double price = switch (tag(tags, "msg-param-sub-plan")) { case "2000" -> 10; case "3000" -> 25; default -> 5; };
		switch (kind) {
			case "sub" -> alert(Alert.donation(platform, name, "subscribed!", price, said));
			case "resub" -> alert(Alert.donation(platform, name, "subscribed for " + tag(tags, "msg-param-cumulative-months") + " months!", price, said));
			case "submysterygift" -> {
				String n = tag(tags, "msg-param-mass-gift-count");
				int count = n.matches("\\d{1,5}") ? Integer.parseInt(n) : 1;
				alert(Alert.donation(platform, name, "gifted " + count + (count == 1 ? " sub!" : " subs!"), price * count, ""));
			}
			case "subgift" -> { // subs from a big gift were already counted above
				if (tag(tags, "msg-param-community-gift-id").isEmpty())
					alert(Alert.donation(platform, name, "gifted a sub to " + tag(tags, "msg-param-recipient-display-name"), price, ""));
			}
			default -> { }
		}
	}

	private static String tag(String tags, String name) {
		for (String t : tags.split(";")) if (t.startsWith(name + "="))
			return t.substring(name.length() + 1).replace("\\s", " ").replace("\\:", ";").replace("\\\\", "\\");
		return "";
	}

	/** If the checker is down we assume the streamer is live, so the mod still works. */
	private boolean isStreaming() throws InterruptedException {
		try {
			var r = get(liveUrl + user);
			return r.statusCode() != 200 || !r.body().toLowerCase(Locale.ROOT).contains("offline");
		} catch (java.io.IOException e) {
			return true;
		}
	}
}
