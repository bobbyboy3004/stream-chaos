package com.bobbyboy.streamchaos.chat;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Someone donated, subscribed or followed. usd is only a rough value, used to decide how long the alert stays. */
public record Alert(Kind kind, String source, int color, String user, String what, double usd, String message) {
	public enum Kind { DONATION, FOLLOW }

	// Rough values so that 500 yen isn't treated like 500 dollars. They don't need to be exact.
	private static final Map<String, Double> RATES = Map.ofEntries(
			Map.entry("$", 1.0), Map.entry("US$", 1.0), Map.entry("USD", 1.0), Map.entry("CA$", 0.72), Map.entry("CAD", 0.72),
			Map.entry("A$", 0.65), Map.entry("AUD", 0.65), Map.entry("NZ$", 0.6), Map.entry("NZD", 0.6), Map.entry("\u20ac", 1.1), Map.entry("EUR", 1.1),
			Map.entry("\u00a3", 1.3), Map.entry("GBP", 1.3), Map.entry("\u00a5", 0.0067), Map.entry("JP\u00a5", 0.0067), Map.entry("JPY", 0.0067),
			Map.entry("\u20b9", 0.012), Map.entry("INR", 0.012), Map.entry("\u20a9", 0.0007), Map.entry("KRW", 0.0007), Map.entry("R$", 0.18), Map.entry("BRL", 0.18),
			Map.entry("MX$", 0.055), Map.entry("MXN", 0.055), Map.entry("\u20b1", 0.017), Map.entry("PHP", 0.017), Map.entry("NT$", 0.031), Map.entry("TWD", 0.031),
			Map.entry("HK$", 0.128), Map.entry("HKD", 0.128), Map.entry("SGD", 0.75), Map.entry("PLN", 0.26), Map.entry("SEK", 0.1), Map.entry("NOK", 0.095),
			Map.entry("DKK", 0.15), Map.entry("CHF", 1.15), Map.entry("TRY", 0.025), Map.entry("ZAR", 0.055), Map.entry("CLP", 0.001), Map.entry("ARS", 0.0007),
			Map.entry("COP", 0.00025), Map.entry("IDR", 0.00006), Map.entry("VND", 0.00004), Map.entry("\u20ab", 0.00004));

	public Alert {
		user = tidy(user, 40);
		what = tidy(what, 60);
		message = tidy(message, 300);
		if (user.isEmpty()) user = "Someone";
	}

	/** Removes line breaks and Minecraft color codes so a message can't mess up the screen. */
	private static String tidy(String s, int max) {
		if (s == null) return "";
		s = s.replaceAll("\u00a7.", "").replaceAll("[\\p{Cc}\\p{Cf}]", " ").replaceAll("\\s+", " ").trim();
		return s.length() > max ? s.substring(0, max) + "..." : s;
	}

	public static Alert donation(Platform p, String user, String what, double usd, String message) {
		return new Alert(Kind.DONATION, p.label, p.color, user, what, usd, message);
	}

	public static Alert follow(Platform p, String user) {
		return new Alert(Kind.FOLLOW, p.label, p.color, user, p == Platform.YOUTUBE ? "just subscribed!" : "just followed!", 0, "");
	}

	/** Reads amounts like "$5.00", "CA$10.00" or "\u00a5500". Unknown currencies count as the cheapest tier. */
	public static double toUsd(String text) {
		if (text == null) return 1;
		Matcher m = Pattern.compile("^([^\\d]*)([\\d,]+(?:\\.\\d+)?)(.*)$").matcher(text.replace('\u00a0', ' ').trim());
		if (!m.matches()) return 1;
		String unit = (m.group(1) + m.group(3)).trim().toUpperCase();
		return toUsd(Double.parseDouble(m.group(2).replace(",", "")), unit);
	}

	public static double toUsd(double amount, String currency) {
		Double rate = RATES.get(currency.toUpperCase());
		return rate == null ? 1 : amount * rate;
	}
}
