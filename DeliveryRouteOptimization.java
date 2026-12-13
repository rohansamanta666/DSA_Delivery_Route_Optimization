import java.util.NoSuchElementException;
import java.util.Scanner;

/**
 * Case Study No. 75 - Delivery Route Optimization (console entry point).
 *
 * A courier starts at a depot (index 0), visits every delivery point
 * (indices 1..n) exactly once, and returns to the depot at minimum
 * total travel cost. Reads n and the distance matrix from standard
 * input, then delegates the actual Bitmask DP to {@link RouteSolver}
 * so this console program and the Swing viva demo UI
 * ({@link DeliveryRouteOptimizationUI}) share one implementation.
 *
 * Compile: javac DeliveryRouteOptimization.java RouteSolver.java
 * Run:     java DeliveryRouteOptimization
 */
public class DeliveryRouteOptimization {

    public static void main(String[] args) {
        Scanner sc = new Scanner(System.in);

        // Read n, the number of delivery points, as the first input token.
        // Empty or non-numeric input leaves us with no matrix size, so we stop here.
        int n;
        try {
            n = sc.nextInt();
        } catch (NoSuchElementException e) {
            System.out.println("Error: expected an integer n (number of delivery points) first.");
            return;
        }

        // Reject sizes the DP cannot handle before allocating its 2^n state table.
        if (n < 0 || n > RouteSolver.MAX_N) {
            System.out.println("Error: n must be between 0 and " + RouteSolver.MAX_N + " (supported delivery points).");
            return;
        }

        int size = n + 1; // depot + n delivery points
        long[][] dist = new long[size][size];

        // Read the (n + 1) x (n + 1) distance matrix, where dist[i][j] is the cost
        // of travelling from stop i to stop j. Each value is validated as it arrives:
        // a missing token means the matrix is incomplete, and a negative cost would
        // make the minimisation meaningless, so either one aborts the run.
        for (int i = 0; i < size; i++) {
            for (int j = 0; j < size; j++) {
                long value;
                try {
                    value = sc.nextLong();
                } catch (NoSuchElementException e) {
                    System.out.println("Error: incomplete or invalid matrix. Expected " + size + " x " + size
                            + " nonnegative integers.");
                    return;
                }
                if (value < 0) {
                    System.out.println("Error: travel costs must be nonnegative. Found " + value
                            + " at row " + i + ", column " + j + ".");
                    return;
                }
                dist[i][j] = value;
            }
        }

        // Hand the instance to the shared Bitmask DP solver. It validates the input
        // again and throws if the matrix shape is wrong or no tour exists, in which
        // case its own message is the one worth showing.
        RouteSolver.Result result;
        try {
            result = RouteSolver.solve(n, dist);
        } catch (RuntimeException e) {
            System.out.println("Error: " + e.getMessage());
            return;
        }

        // Format the tour as "0 -> 2 -> 1 -> 0" for printing.
        StringBuilder route = new StringBuilder();
        for (int i = 0; i < result.route.length; i++) {
            if (i > 0) route.append(" -> ");
            route.append(result.route[i]);
        }

        // Final output: the optimal cost, then the order of stops that achieves it.
        System.out.println("Minimum tour cost: " + result.minCost);
        System.out.println("Route: " + route);
    }
}
