package com.bobbyboy.streamchaos;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** One vote. Each viewer counts once; typing a different number moves their vote. */
public class VoteRound {
	// 1, !1, #1, 1. and spam such as 1111 all count. "10 more minutes" does not.
	private static final Pattern VOTE = Pattern.compile("^[!#]?([1-9])\\1*[.!)]?$");

	private final Map<String, Integer> votes = new HashMap<>();
	private final int[] counts;

	public VoteRound(int options) { counts = new int[options]; }

	public static int parse(String message) {
		Matcher m = VOTE.matcher(message.trim());
		return m.matches() ? m.group(1).charAt(0) - '1' : -1;
	}

	public boolean vote(String voter, String message) {
		int choice = parse(message);
		if (choice < 0 || choice >= counts.length) return false;
		Integer old = votes.put(voter, choice);
		if (old != null) counts[old]--;
		counts[choice]++;
		return true;
	}

	public int count(int option) { return counts[option]; }
	public int total() { return votes.size(); }

	/** Most votes wins. Ties, and rounds with no votes, are settled at random. */
	public int winner(Random random) {
		int best = -1, winner = 0, ties = 0;
		for (int i = 0; i < counts.length; i++) {
			if (counts[i] > best) { best = counts[i]; winner = i; ties = 1; }
			else if (counts[i] == best && random.nextInt(++ties) == 0) winner = i;
		}
		return winner;
	}
}
