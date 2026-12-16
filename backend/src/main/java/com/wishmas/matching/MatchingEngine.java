package com.wishmas.matching;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.function.BiPredicate;

/**
 * Finds a Secret Santa assignment: a permutation {@code receiverOf} of {@code 0..n-1} where nobody
 * draws themselves, every pair is allowed, and (optionally) no two people draw each other. Pure and
 * deterministic for a given {@link Random}, so it can be reasoned about and tested in isolation.
 *
 * <p>Strategy: first try random single cycles (each one is automatically a derangement and has no
 * reciprocal pairs for n &ge; 3; with few exclusions this succeeds almost immediately and gives the
 * classic "one big circle"). If that fails, fall back to randomized bipartite matching (Kuhn's
 * augmenting paths), which is exact: if it finds no perfect matching, no valid assignment exists.
 */
final class MatchingEngine {

    static final int MAX_EXACT_SIZE = 3000;
    private static final int CYCLE_ATTEMPTS = 400;
    private static final int MATCHING_ATTEMPTS = 40;

    enum Outcome { FOUND, IMPOSSIBLE, NOT_FOUND }

    record Result(Outcome outcome, int[] receiverOf) {

        static Result of(int[] receiverOf) {
            return new Result(Outcome.FOUND, receiverOf);
        }
    }

    private MatchingEngine() {}

    static Result solve(int n, BiPredicate<Integer, Integer> allowed, boolean noReciprocal, Random random) {
        if (n < 2 || (noReciprocal && n < 3)) {
            return new Result(Outcome.IMPOSSIBLE, null);
        }
        int[] order = new int[n];
        for (int i = 0; i < n; i++) {
            order[i] = i;
        }
        for (int attempt = 0; attempt < CYCLE_ATTEMPTS; attempt++) {
            shuffle(order, random);
            int[] receiverOf = new int[n];
            boolean ok = true;
            for (int i = 0; i < n && ok; i++) {
                int giver = order[i];
                int receiver = order[(i + 1) % n];
                ok = allowed.test(giver, receiver);
                receiverOf[giver] = receiver;
            }
            if (ok) {
                return Result.of(receiverOf);
            }
        }
        if (n > MAX_EXACT_SIZE) {
            return new Result(Outcome.NOT_FOUND, null);
        }

        List<List<Integer>> candidates = new ArrayList<>(n);
        for (int g = 0; g < n; g++) {
            List<Integer> list = new ArrayList<>();
            for (int r = 0; r < n; r++) {
                if (r != g && allowed.test(g, r)) {
                    list.add(r);
                }
            }
            if (list.isEmpty()) {
                return new Result(Outcome.IMPOSSIBLE, null);
            }
            candidates.add(list);
        }
        for (int attempt = 0; attempt < MATCHING_ATTEMPTS; attempt++) {
            for (List<Integer> list : candidates) {
                java.util.Collections.shuffle(list, random);
            }
            shuffle(order, random);
            int[] giverOf = new int[n];
            java.util.Arrays.fill(giverOf, -1);
            for (int g : order) {
                if (!augment(g, candidates, giverOf, new boolean[n])) {
                    // The size of a maximum matching does not depend on the order: no perfect matching exists.
                    return new Result(Outcome.IMPOSSIBLE, null);
                }
            }
            int[] receiverOf = new int[n];
            for (int r = 0; r < n; r++) {
                receiverOf[giverOf[r]] = r;
            }
            if (!noReciprocal || !hasReciprocal(receiverOf)) {
                return Result.of(receiverOf);
            }
        }
        return new Result(Outcome.NOT_FOUND, null);
    }

    /** True when {@code receiverOf} is a valid assignment under the given rules. Used as a final safety check. */
    static boolean isValid(int[] receiverOf, BiPredicate<Integer, Integer> allowed, boolean noReciprocal) {
        int n = receiverOf.length;
        boolean[] received = new boolean[n];
        for (int g = 0; g < n; g++) {
            int r = receiverOf[g];
            if (r < 0 || r >= n || r == g || received[r] || !allowed.test(g, r)) {
                return false;
            }
            received[r] = true;
        }
        return !noReciprocal || !hasReciprocal(receiverOf);
    }

    private static boolean augment(int giver, List<List<Integer>> candidates, int[] giverOf, boolean[] seen) {
        for (int r : candidates.get(giver)) {
            if (seen[r]) {
                continue;
            }
            seen[r] = true;
            if (giverOf[r] == -1 || augment(giverOf[r], candidates, giverOf, seen)) {
                giverOf[r] = giver;
                return true;
            }
        }
        return false;
    }

    private static boolean hasReciprocal(int[] receiverOf) {
        for (int g = 0; g < receiverOf.length; g++) {
            if (receiverOf[receiverOf[g]] == g) {
                return true;
            }
        }
        return false;
    }

    private static void shuffle(int[] values, Random random) {
        for (int i = values.length - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            int tmp = values[i];
            values[i] = values[j];
            values[j] = tmp;
        }
    }
}
