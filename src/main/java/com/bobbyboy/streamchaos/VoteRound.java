package com.bobbyboy.streamchaos;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** One vote. Every option gets a random number. Each viewer counts once; typing a different number moves their vote. */
public class VoteRound {
	// 47, !47, #47, 47. and "47 47 47" all count. "47 more minutes" does not.
	private static final Pattern VOTE = Pattern.compile("^[!#]?(\\d{1,3})(?:\\s+\\1)*\\s*[.!)]*$");

	private final Map<String, Integer> votes = new HashMap<>();
	private final int[] counts, codes;

	/** Plain 1, 2, 3, 4. */
	public VoteRound(int options) {
		counts = new int[options];
		codes = new int[options];
		for (int i = 0; i < options; i++) codes[i] = i + 1;
	}

	public VoteRound(int options, Random random) {
		this(options);
		Set<Integer> used = new LinkedHashSet<>();
		while (used.size() < options) used.add(1 + random.nextInt(99));
		int i = 0;
		for (int code : used) codes[i++] = code;
	}

	/** The number in a message, or -1 if it isn't a vote. */
	public static int parse(String message) {
		Matcher m = VOTE.matcher(message.trim());
		return m.matches() ? Integer.parseInt(m.group(1)) : -1;
	}

	/** Which option a message is for, or -1. */
	public int option(String message) {
		int number = parse(message);
		for (int i = 0; i < codes.length; i++) if (codes[i] == number) return i;
		return -1;
	}

	public boolean vote(String voter, String message) {
		int choice = option(message);
		if (choice < 0) return false;
		Integer old = votes.put(voter, choice);
		if (old != null) counts[old]--;
		counts[choice]++;
		return true;
	}

	public int code(int option) { return codes[option]; }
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
