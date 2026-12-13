# Delivery Route Optimization — Case Study No. 75

Bitmask DP (Held–Karp) solution to the courier TSP, with two interfaces that
share one solver (`RouteSolver.java`):

- `DeliveryRouteOptimization.java` — console program.
- `DeliveryRouteOptimizationUI.java` — Swing viva demo UI.

See `CASE_STUDY_REPORT.md` for the full write-up (algorithm, pseudocode,
correctness, complexity, and test report).

## Compile

```
javac RouteSolver.java DeliveryRouteOptimization.java DeliveryRouteOptimizationUI.java
```

## Run — console program

```
java DeliveryRouteOptimization
```

Then type `n` followed by the `(n + 1) x (n + 1)` distance matrix (depot = index 0).

## Run — Swing viva demo UI

```
java DeliveryRouteOptimizationUI
```

Click **Load Demo** to fill in the asymmetric example (expected: cost `11`,
route `0 → 1 → 2 → 0`), or edit the matrix and set the delivery-point count
with **Resize Matrix**, then click **Optimize Route**.
