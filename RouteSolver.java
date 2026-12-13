import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Shared Bitmask DP (Held-Karp) solver for the Delivery Route Optimization
 * problem (Case Study No. 75). Both the console program
 * ({@link DeliveryRouteOptimization}) and the Swing viva demo UI
 * ({@link DeliveryRouteOptimizationUI}) call {@link #solve(int, long[][])},
 * so the two interfaces always agree on the algorithm.
 *
 * Supports 0 to {@value #MAX_N} delivery points, since the DP uses
 * O(n * 2^n) memory and that many masks is the practical limit for a
 * classroom demo.
 */
public final class RouteSolver {

    /** Maximum number of delivery points supported (excluding the depot). */
    public static final int MAX_N = 18;

    /** A large "infinity" value, safe to add to without overflowing long. */
    private static final long INF = Long.MAX_VALUE / 4;

    private RouteSolver() {
    }

    /** One row of the DP walkthrough: the state reached after visiting one more point. */
    public static final class Step {
        public final String maskBinary;
        public final int lastStop;
        public final long accumulatedCost;

        Step(String maskBinary, int lastStop, long accumulatedCost) {
            this.maskBinary = maskBinary;
            this.lastStop = lastStop;
            this.accumulatedCost = accumulatedCost;
        }
    }

    /** Full result of solving one instance: cost, route, leg costs, and DP walkthrough. */
    public static final class Result {
        public final long minCost;
        public final int[] route;       // depot ... depot, e.g. {0, 1, 2, 0}
        public final long[] legCosts;   // legCosts.length == route.length - 1
        public final List<Step> walkthrough;

        Result(long minCost, int[] route, long[] legCosts, List<Step> walkthrough) {
            this.minCost = minCost;
            this.route = route;
            this.legCosts = legCosts;
            this.walkthrough = walkthrough;
        }

        /** Cost of the final leg, which returns from the last delivery point to the depot. */
        public long returnCost() {
            return legCosts.length == 0 ? 0 : legCosts[legCosts.length - 1];
        }
    }

    /**
     * Validates the inputs and solves one Delivery Route Optimization instance.
     *
     * @param n    number of delivery points (0..MAX_N)
     * @param dist (n + 1) x (n + 1) nonnegative travel-cost matrix; index 0 is the depot
     * @throws IllegalArgumentException if n or the matrix shape/values are invalid
     */
    public static Result solve(int n, long[][] dist) {
        // Input validation, so a bad instance fails with a clear message rather than
        // an index error later: n must be in range, the matrix must be exactly
        // (n + 1) x (n + 1), and every travel cost must be nonnegative.
        if (n < 0 || n > MAX_N) {
            throw new IllegalArgumentException(
                    "n must be between 0 and " + MAX_N + " (supported delivery points).");
        }
        int size = n + 1;
        if (dist.length != size) {
            throw new IllegalArgumentException("Expected a " + size + " x " + size + " distance matrix.");
        }
        for (int i = 0; i < size; i++) {
            if (dist[i].length != size) {
                throw new IllegalArgumentException("Expected a " + size + " x " + size + " distance matrix.");
            }
            for (int j = 0; j < size; j++) {
                if (dist[i][j] < 0) {
                    throw new IllegalArgumentException("Travel costs must be nonnegative. Found "
                            + dist[i][j] + " at row " + i + ", column " + j + ".");
                }
            }
        }

        // Boundary case: no delivery points to visit, courier stays at the depot.
        if (n == 0) {
            return new Result(0L, new int[] {0}, new long[0], new ArrayList<>());
        }

        int fullMask = (1 << n) - 1;

        // The two DP tables. A state is (mask, last): mask is the set of delivery
        // points already visited, last is the point the courier is standing at.
        // dp holds the cheapest cost of reaching that state from the depot and
        // parent holds the point visited just before it, which is what makes the
        // route reconstructible afterwards. Both use 0-based delivery point
        // indices internally (point k is stored at index k - 1). Every state
        // starts unreachable (INF) with no predecessor (-1).
        long[][] dp = new long[1 << n][n];
        int[][] parent = new int[1 << n][n];
        for (long[] row : dp) {
            Arrays.fill(row, INF);
        }
        for (int[] row : parent) {
            Arrays.fill(row, -1); // -1 marks "came directly from the depot"
        }

        // Base case: travelling from the depot directly to each delivery point k.
        // Mask has only bit (k - 1) set.
        for (int k = 0; k < n; k++) {
            int mask = 1 << k;
            dp[mask][k] = dist[0][k + 1];
        }

        // Bottom-up transitions: for every mask (in increasing order) and every
        // endpoint "last" already reachable in that mask, try extending the
        // path to every unvisited delivery point "next". Ascending mask order
        // guarantees that every smaller subset is already final before it is used.
        for (int mask = 1; mask <= fullMask; mask++) {
            for (int last = 0; last < n; last++) {
                // "last" must actually be part of this mask, and reachable.
                if ((mask & (1 << last)) == 0) continue;
                long currentCost = dp[mask][last];
                if (currentCost >= INF) continue;

                for (int next = 0; next < n; next++) {
                    if ((mask & (1 << next)) != 0) continue; // next already visited

                    int newMask = mask | (1 << next);
                    long newCost = currentCost + dist[last + 1][next + 1];

                    // Strict "<" keeps the first-found minimum on ties, so results
                    // are reproducible (ascending mask, last, next iteration order).
                    if (newCost < dp[newMask][next]) {
                        dp[newMask][next] = newCost;
                        parent[newMask][next] = last;
                    }
                }
            }
        }

        // All delivery points visited (mask == fullMask): close the tour by
        // returning to the depot from each possible final point, and keep
        // the cheapest complete tour.
        long bestCost = INF;
        int bestLast = -1;
        for (int last = 0; last < n; last++) {
            if (dp[fullMask][last] >= INF) continue;
            long total = dp[fullMask][last] + dist[last + 1][0];
            if (total < bestCost) {
                bestCost = total;
                bestLast = last;
            }
        }

        if (bestLast == -1) {
            throw new IllegalStateException("No valid tour exists for the given matrix.");
        }

        // Reconstruct the route by walking the parent pointers backwards
        // from the best final point to the depot, then reverse it. Filling the
        // array back to front does the reversing, and clearing each point's bit
        // from the mask is what steps the state back one hop at a time.
        int[] routePoints = new int[n]; // delivery points in visiting order, 0-based
        int mask = fullMask;
        int cur = bestLast;
        for (int i = n - 1; i >= 0; i--) {
            routePoints[i] = cur;
            int prev = parent[mask][cur];
            mask = mask & ~(1 << cur);
            cur = prev;
        }

        // Turn those points into the full tour the caller sees: depot, the delivery
        // points in order (shifted back to the user's 1-based numbering), depot again.
        int[] route = new int[n + 2];
        route[0] = 0;
        for (int i = 0; i < n; i++) {
            route[i + 1] = routePoints[i] + 1;
        }
        route[n + 1] = 0;

        // Cost of each leg of the chosen route, including the final return to the depot.
        long[] legCosts = new long[n + 1];
        for (int i = 0; i < n + 1; i++) {
            legCosts[i] = dist[route[i]][route[i + 1]];
        }

        // DP walkthrough: mask and accumulated cost after visiting each successive
        // point. This replays the chosen route forwards from the empty set, so the
        // UI can show how the visited-set mask grows and the cost adds up.
        List<Step> walkthrough = new ArrayList<>();
        int walkMask = 0;
        long accumulated = 0;
        for (int i = 0; i < n; i++) {
            int point = routePoints[i]; // 0-based
            walkMask |= 1 << point;
            accumulated += legCosts[i];
            walkthrough.add(new Step(toBinary(walkMask, n), point + 1, accumulated));
        }

        return new Result(bestCost, route, legCosts, walkthrough);
    }

    /** Formats mask as a binary string padded with leading zeros to n bits. */
    private static String toBinary(int mask, int n) {
        String raw = Integer.toBinaryString(mask);
        StringBuilder sb = new StringBuilder();
        for (int i = raw.length(); i < n; i++) {
            sb.append('0');
        }
        return sb.append(raw).toString();
    }
}
