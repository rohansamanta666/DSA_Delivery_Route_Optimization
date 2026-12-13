# Case Study No. 75 — Delivery Route Optimization

**Course:** B.Tech CSE, 2024–28 | **Semester:** V | **Subject:** Data Structures and Algorithm - III
**CO:** CO2 | **Technique:** Bitmask Dynamic Programming (Held–Karp algorithm)

## 1. Problem Statement

A courier starts at a depot, must visit each of `n` delivery points exactly once, and
must return to the depot at the end. Given the pairwise travel cost between every pair
of locations (depot and delivery points), find the order of visits that minimizes the
total travel cost. This is the classic **Travelling Salesman Problem (TSP)**.

## 2. Input and Output Format

**Input:**
1. An integer `n` — the number of delivery points (supported range: `0` to `18`).
2. An `(n + 1) × (n + 1)` matrix of nonnegative integers, read row by row. Index `0`
   is the depot; indices `1 .. n` are the delivery points. Entry `dist[i][j]` is the
   travel cost from location `i` to location `j`.

**Output:**
```
Minimum tour cost: <value>
Route: 0 -> ... -> 0
```

**Assumptions:**
- Travel costs are nonnegative integers (accumulated as `long` to avoid overflow on
  large inputs).
- The matrix may be **asymmetric** (`dist[i][j]` need not equal `dist[j][i]`).
- The matrix must be fully provided; missing or non-integer entries produce a clear
  error message instead of a crash.
- For `n = 0` (no delivery points), the program prints cost `0` and route `0`.

**Supported size:** `0 ≤ n ≤ 18`. This limit exists because the DP table has
`2^n` masks; `n = 18` already needs over 4.7 million states, which is close to the
practical limit for a console/classroom program (see Section 6).

**Compile and run:**
```
javac RouteSolver.java DeliveryRouteOptimization.java
java DeliveryRouteOptimization
```

The DP engine itself lives in `RouteSolver.java`, a shared class also used by
the optional Swing viva demo UI (`DeliveryRouteOptimizationUI.java`) described
in the project `README.md`, so both interfaces run the exact same algorithm.

## 3. Algorithm Design — Bitmask DP

### 3.1 Bit Mapping

Delivery point `k` (where `1 ≤ k ≤ n`) is mapped to **bit `k - 1`** of an integer
bitmask. The depot (index `0`) has no bit — it is always the implicit start and end
of the tour and is never "visited" in the mask.

Example (`n = 3`): delivery points `1, 2, 3` map to bits `0, 1, 2`.
`mask = 101` (binary) = `5` (decimal) means delivery points `1` and `3` have been
visited, and point `2` has not.

### 3.2 State Definition

```
dp[mask][last] = minimum cost of a path that:
                 - starts at the depot (0)
                 - visits exactly the delivery points whose bits are set in "mask"
                 - ends at delivery point "last"
```

`mask` ranges from `0` to `2^n - 1`. `last` is a delivery point (`1..n`, stored
internally as bit index `0..n-1`) that must belong to `mask`.

### 3.3 Base Case

Travelling directly from the depot to a single delivery point `k`:

```
dp[{k}][k] = dist[0][k]      // mask has only bit (k-1) set
```

### 3.4 Transition

For every reachable state `dp[mask][last]`, try extending the path to every
delivery point `next` **not yet in `mask`**:

```
newMask = mask | bit(next)
candidate = dp[mask][last] + dist[last][next]
if candidate < dp[newMask][next]:
    dp[newMask][next] = candidate
    parent[newMask][next] = last
```

Masks are processed in increasing numeric order, so every submask of `mask` is
finalized before `mask` is used to extend further — this is what makes the
bottom-up (iterative) DP correct.

**Tie rule:** an update only happens on a *strict* improvement (`<`, not `<=`).
Combined with always iterating `mask`, then `last`, then `next` in ascending
order, this makes the first minimum found the one that is kept, so results are
reproducible across runs.

### 3.5 Return to Depot

Once `mask == fullMask` (`2^n - 1`, i.e., all delivery points visited), close the
tour by adding the trip back to the depot from each possible final point, and
keep the cheapest:

```
bestCost = min over last of ( dp[fullMask][last] + dist[last][0] )
```

### 3.6 Route Reconstruction

Starting from the best final point `bestLast` under `fullMask`, repeatedly follow
`parent[mask][cur]` backward, removing `cur`'s bit from `mask` at each step, until
the mask becomes empty. This yields the delivery points in **reverse** order of
visiting; reversing it (and adding the depot at both ends) gives the final route,
printed with `->` between indices, e.g. `0 -> 1 -> 2 -> 0`.

## 4. Pseudocode

```
read n
read (n+1) x (n+1) matrix dist[][]

if n == 0:
    print "Minimum tour cost: 0"
    print "Route: 0"
    stop

fullMask = (1 << n) - 1
dp[mask][last]     = INF for all mask, last
parent[mask][last] = -1  for all mask, last

// Base case: depot -> each delivery point k (bit k-1)
for k in 0 .. n-1:
    dp[1 << k][k] = dist[0][k+1]

// Transitions
for mask in 1 .. fullMask:
    for last in 0 .. n-1:
        if bit "last" not in mask: continue
        if dp[mask][last] == INF: continue
        for next in 0 .. n-1:
            if bit "next" in mask: continue          // already visited
            newMask = mask | (1 << next)
            cost = dp[mask][last] + dist[last+1][next+1]
            if cost < dp[newMask][next]:
                dp[newMask][next] = cost
                parent[newMask][next] = last

// Close the tour: return to depot from the best final point
bestCost = INF, bestLast = -1
for last in 0 .. n-1:
    total = dp[fullMask][last] + dist[last+1][0]
    if total < bestCost:
        bestCost = total
        bestLast = last

// Reconstruct route by walking parent pointers backward, then reverse
route = reconstruct(fullMask, bestLast, parent)
print "Minimum tour cost:", bestCost
print "Route:", "0 -> " + route + " -> 0"
```

## 5. State-Transition Table (Example: n = 3)

Adding an unvisited delivery point moves the DP from one `(mask, last)` state to
a new one with that point's bit set and `last` updated to the new point:

| Current state `(mask, last)` | Add point | New state `(newMask, next)` | Cost added |
|---|---|---|---|
| `(001, 1)` — visited {1}, at 1 | point 2 | `(011, 2)` — visited {1,2}, at 2 | `dist[1][2]` |
| `(001, 1)` — visited {1}, at 1 | point 3 | `(101, 3)` — visited {1,3}, at 3 | `dist[1][3]` |
| `(010, 2)` — visited {2}, at 2 | point 1 | `(011, 1)` — visited {1,2}, at 1 | `dist[2][1]` |
| `(011, 1)` — visited {1,2}, at 1 | point 3 | `(111, 3)` — visited {1,2,3}, at 3 | `dist[1][3]` |
| `(111, last)` — all visited | — (close tour) | return to depot | `dist[last][0]` |

(Masks shown in binary, bit 0 = point 1, bit 1 = point 2, bit 2 = point 3.)

## 6. Correctness

The key DP principle is **optimal substructure combined with state compression**:
two different paths that have visited the *same set* of delivery points
(`mask`) and currently end at the *same* delivery point (`last`) have **exactly
the same set of remaining choices** — the same unvisited points to go to next,
and the same return-to-depot cost at the end. Only the cost already spent to
reach `(mask, last)` differs between such paths. Since every future decision
depends only on `(mask, last)` and not on *which order* the visited points were
reached in, keeping the path with the smaller cost to reach `(mask, last)` and
discarding the rest can never lose an optimal solution — any optimal continuation
from the expensive path is also a valid, equally good or better continuation from
the cheap path. This is why it is sufficient to store only one value per
`(mask, last)` pair instead of one value per full permutation.

Because every `dp[mask][last]` is computed only from strictly smaller submasks
(`mask` with one fewer bit set), and the base cases (single-point masks) are
correct by definition, induction over the number of set bits in `mask` shows
every `dp[mask][last]` holds the true minimum cost for that state. The final
answer, minimizing over all `last` plus the return trip, is therefore the true
minimum-cost Hamiltonian cycle through the depot.

## 7. Complexity Analysis

**Time complexity: `O(n² × 2^n)`**
There are `2^n` possible masks. For each mask, the algorithm considers up to `n`
possible `last` endpoints, and for each, up to `n` possible `next` points to
extend to. This gives `2^n × n × n = O(n² × 2^n)`.

**Space complexity: `O(n × 2^n)`**
The `dp` and `parent` tables each have `2^n` masks × `n` endpoints, so both are
`O(n × 2^n)`.

**Comparison with brute force:**
A brute-force solution enumerates all `n!` possible orderings of the delivery
points and sums the cost of each complete tour in `O(n)` time, giving a total of
`O(n! × n)`. Since `2^n` grows far slower than `n!` for the same `n`
(for example, at `n = 15`: `2^15 = 32,768` vs `15! ≈ 1.3 × 10^12`), the DP is
dramatically faster for any non-trivial `n`.

**Why the DP still has a practical limit:**
Even though `O(n² × 2^n)` beats `O(n! × n)` by an enormous margin, `2^n` is still
*exponential*. The DP table itself needs `O(n × 2^n)` memory, which already
exceeds a few million entries by `n = 18` (`18 × 2^18 ≈ 4.7` million `long`
values). Doubling `n` beyond that roughly squares the problem size, so Bitmask
DP remains practical only for a small number of delivery points (a few dozen at
most) — it converts an intractable factorial-time problem into a tractable but
still exponential one, suitable for the scale of a real courier's single-trip
route, not for city-wide logistics with hundreds of stops.

## 8. Manual Dry Run (Test 2 — Asymmetric Matrix)

Input:
```
n = 2
dist =
     0  5  9
     8  0  2
     4  7  0
```
Depot = 0, delivery points = 1, 2. Bit mapping: point 1 -> bit 0, point 2 -> bit 1.

**Binary masks used:**
- `mask = 00` (`0`): no delivery points visited.
- `mask = 01` (`1`): only point 1 visited.
- `mask = 10` (`2`): only point 2 visited.
- `mask = 11` (`3`): both points visited (full mask, since `n = 2`).

**Initial (base case) states — depot to each single point:**
```
dp[01][1] = dist[0][1] = 5     // depot -> point 1
dp[10][2] = dist[0][2] = 9     // depot -> point 2
```

**Transitions to the two full-mask (`11`) states:**
```
From dp[01][1] = 5, extend to point 2:
    dp[11][2] = dp[01][1] + dist[1][2] = 5 + 2 = 7
    parent[11][2] = 1

From dp[10][2] = 9, extend to point 1:
    dp[11][1] = dp[10][2] + dist[2][1] = 9 + 7 = 16
    parent[11][1] = 2
```

**Full-mask states reached:**
```
dp[11][1] = 16   (path: 0 -> 2 -> 1)
dp[11][2] = 7    (path: 0 -> 1 -> 2)
```

**Return cost for each final point:**
```
Ending at 1: total = dp[11][1] + dist[1][0] = 16 + 8 = 24
Ending at 2: total = dp[11][2] + dist[2][0] = 7  + 4 = 11   <-- minimum
```

**Best final point:** `2`, with `bestCost = 11`.

**Reconstructing the route from predecessors:**
```
cur = 2, mask = 11 -> parent[11][2] = 1  =>  routePoints[1] = 2, move to mask = 01, cur = 1
cur = 1, mask = 01 -> parent[01][1] = -1 (depot) => routePoints[0] = 1, mask = 00, cur = -1
```
Route points in visiting order: `1, 2`. Final route: `0 -> 1 -> 2 -> 0`.

This matches the program's actual output for Test 2 below.

## 9. Test Report

All tests below were run with:
```
javac RouteSolver.java DeliveryRouteOptimization.java
java DeliveryRouteOptimization
```

### Test 1 — Normal symmetric matrix (expected minimum cost 80)

**Input:**
```
3
0 10 15 20
10 0 35 25
15 35 0 30
20 25 30 0
```

**Actual console output:**
```
Minimum tour cost: 80
Route: 0 -> 2 -> 3 -> 1 -> 0
```

**Verification:** Route visits delivery points 2, 3, 1 — each exactly once — and
starts/ends at the depot. Edge sum: `dist[0][2] + dist[2][3] + dist[3][1] + dist[1][0]
= 15 + 30 + 25 + 10 = 80`, matching the reported cost. (The matrix is symmetric and
has multiple optimal tours of cost 80; any one of them is a valid answer.)

### Test 2 — Asymmetric matrix (expected minimum cost 11, route 0 -> 1 -> 2 -> 0)

**Input:**
```
2
0 5 9
8 0 2
4 7 0
```

**Actual console output:**
```
Minimum tour cost: 11
Route: 0 -> 1 -> 2 -> 0
```

**Verification:** Route visits delivery points 1 and 2 exactly once, starts/ends at
the depot. Edge sum: `dist[0][1] + dist[1][2] + dist[2][0] = 5 + 2 + 4 = 11`,
matching both the reported cost and the expected route exactly.

### Test 3 — Boundary case, no delivery points (expected cost 0, route 0)

**Input:**
```
0
0
```

**Actual console output:**
```
Minimum tour cost: 0
Route: 0
```

**Verification:** With no delivery points, the courier stays at the depot; cost `0`
and route `0` are correct by definition.

## 10. Conclusion

Bitmask Dynamic Programming solves the Delivery Route Optimization problem (TSP)
exactly, in `O(n² × 2^n)` time instead of the brute-force `O(n! × n)`, by
compressing the set of visited delivery points into an integer bitmask and
reusing overlapping subproblems. This makes it practical for a courier visiting
up to about 18 delivery points per trip — far beyond what brute force could
handle interactively, while remaining simple enough to implement, trace by hand,
and explain state by state.
