package com.bobbyboy.streamchaos.chat;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.time.Duration;
import java.util.concurrent.*;

/** Reads one platform's live chat on its own thread and reconnects by itself. */
public abstract class ChatSource {
	public interface Listener {
		/** user is a steady id for counting votes, name is what people see. */
		void onChat(Platform platform, String user, String name, String message);
		/** via says who reported it, so the same donation isn't shown twice. */
		default void onAlert(Alert alert, String via) { }
	}

	protected static final HttpClient HTTP = HttpClient.newBuilder()
			.connectTimeout(Duration.ofSeconds(15)).followRedirects(HttpClient.Redirect.NORMAL)
			.executor(Executors.newCachedThreadPool(r -> {
				Thread t = new Thread(r, "StreamChaos-net");
				t.setDaemon(true);
				return t;
			})).build();

	public final Platform platform;
	protected final String user;
	private final Listener listener;
	protected volatile boolean closed;
	private volatile boolean live;
	private volatile String status = "Connecting...";
	private Thread thread;

	protected ChatSource(Platform platform, String user, Listener listener) {
		this.platform = platform;
		this.user = user;
		this.listener = listener;
	}

	/** Connects and reads chat. Returns or throws when the connection ends. */
	protected abstract void run() throws Exception;

	public static ChatSource create(Platform p, String user, String tiktokKey, Listener l) {
		return switch (p) {
			case TWITCH -> new TwitchChat(user, l);
			case YOUTUBE -> new YouTubeChat(user, l);
			case KICK -> new KickChat(user, l);
			case TIKTOK -> new TikTokChat(user, tiktokKey, l);
		};
	}

	public void start() {
		thread = new Thread(() -> {
			while (!closed) {
				long wait = 20_000;
				try {
					run();
					if (!closed && live) set(false, "Reconnecting...");
					wait = 5_000;
				} catch (InterruptedException e) {
					// close() was called, or we were told to stop waiting
				} catch (NotLive e) {
					set(false, e.getMessage());
					wait = 30_000;
				} catch (SetupProblem e) {
					set(false, e.getMessage());
					wait = 120_000;
				} catch (Exception e) {
					set(false, "Can't connect, retrying");
					System.err.println("[Stream Chaos] " + name() + ": " + e.getClass().getSimpleName() + " " + e.getMessage());
				}
				try { if (!closed) Thread.sleep(wait); } catch (InterruptedException ignored) { }
			}
		}, "StreamChaos-" + name());
		thread.setDaemon(true);
		thread.start();
	}

	public void close() {
		closed = true;
		live = false;
		if (thread != null) thread.interrupt();
	}

	public boolean isLive() { return live && !closed; }
	public String status() { return status; }
	protected void set(boolean live, String status) { this.live = live; this.status = status; }
	protected void chat(String user, String message) { chat(user, user, message); }
	protected void chat(String user, String name, String message) {
		if (!closed && user != null && message != null && !message.isBlank()) listener.onChat(platform, user, name == null ? user : name, message);
	}

	protected void alert(Alert a) { if (!closed) listener.onAlert(a, name()); }
	private String name() { return platform == null ? "Streamlabs" : platform.label; }

	protected static HttpResponse<String> get(String url) throws IOException, InterruptedException {
		return HTTP.send(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(20))
				.header("User-Agent", "Mozilla/5.0 (compatible; StreamChaos/1.0; Minecraft mod)")
				.header("Accept-Language", "en-US,en;q=0.9").GET().build(), HttpResponse.BodyHandlers.ofString());
	}

	/** A small websocket that hands over whole text messages in order. */
	protected static class Socket implements WebSocket.Listener, AutoCloseable {
		private static final String END = new String("end");
		private final BlockingQueue<String> in = new LinkedBlockingQueue<>();
		private final StringBuilder part = new StringBuilder();
		private final WebSocket ws;
		public volatile int closeCode = -1;

		public Socket(String url) throws Exception {
			ws = HTTP.newWebSocketBuilder().connectTimeout(Duration.ofSeconds(15)).buildAsync(URI.create(url), this).get(20, TimeUnit.SECONDS);
		}

		public void send(String text) throws Exception { ws.sendText(text, true).get(10, TimeUnit.SECONDS); }

		/** Next message, or null if none came in time. Throws once the connection has ended. */
		public String next(long millis) throws Exception {
			String m = in.poll(millis, TimeUnit.MILLISECONDS);
			if (m == END) throw new IOException("connection closed (" + closeCode + ")");
			return m;
		}

		@Override public CompletionStage<?> onText(WebSocket w, CharSequence data, boolean last) {
			part.append(data);
			if (last) { in.add(part.toString()); part.setLength(0); }
			w.request(1);
			return null;
		}
		@Override public CompletionStage<?> onClose(WebSocket w, int code, String reason) { closeCode = code; in.add(END); return null; }
		@Override public void onError(WebSocket w, Throwable error) { in.add(END); }
		@Override public void close() { ws.abort(); }
	}

	protected static class NotLive extends Exception { public NotLive(String m) { super(m); } }
	protected static class SetupProblem extends Exception { public SetupProblem(String m) { super(m); } }
}
