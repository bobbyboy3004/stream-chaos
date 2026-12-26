package com.bobbyboy.streamchaos.chat;

public enum Platform {
	YOUTUBE("YouTube", 0xFFFF3B3B),
	KICK("Kick", 0xFF53FC18),
	TIKTOK("TikTok", 0xFFFF4F7B),
	TWITCH("Twitch", 0xFFA970FF);

	public final String label;
	public final int color;

	Platform(String label, int color) { this.label = label; this.color = color; }
}
