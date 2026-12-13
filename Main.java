
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

public class Main {

    private static final String[] NAMES = {
            "Dijkstra",
            "Bidirectional Dijkstra",
            "A*"
    };

    private static final long SEED = 42;

    // ==========================================
    // 1. RUN ALGORITHM
    // ==========================================

    private static SearchResult run(
            int algo, Graph g, int s, int t) {

        switch (algo) {

            case 0:
                return Dijkstra.findShortestPath(g, s, t);

            case 1:
                return BidirectionalDijkstra.findShortestPath(g, s, t);

            case 2:
                return AStar.findShortestPath(g, s, t);

            default:
                throw new IllegalArgumentException();
        }
    }

    // ==========================================
    // 2. VERIFY CORRECTNESS
    // ==========================================

    static boolean same(double a, double b) {

        return a == b
                || (Double.isFinite(a)
                && Double.isFinite(b)
                && Math.abs(a - b)
                <= 1e-6 + 1e-10 * Math.max(
                        Math.abs(a), Math.abs(b)));
    }

    static double pathWeight(Graph g, List<Integer> path) {

        double total = 0;

        for (int i = 1; i < path.size(); i++) {

            double min = Double.POSITIVE_INFINITY;

            for (Graph.Edge e :
                    g.getNeighbors(path.get(i - 1))) {

                if (e.to == path.get(i)) {

                    min = Math.min(min, e.weight);
                }
            }

            total += min;
        }

        return total;
    }

    static boolean validPath(
            Graph g,
            int s,
            int t,
            SearchResult r) {

        if (!Double.isFinite(r.distance))
            return r.path.isEmpty();

        return !r.path.isEmpty()
                && r.path.get(0) == s
                && r.path.get(r.path.size() - 1) == t
                && same(r.distance, pathWeight(g, r.path));
    }

    // ==========================================
    // 3. READ USER INPUT
    // ==========================================

    private static int readInt(
            Scanner sc,
            String prompt,
            int min,
            int max) {

        while (true) {

            System.out.print(prompt);

            if (!sc.hasNext())
                throw new IllegalArgumentException("Input ended");

            if (sc.hasNextInt()) {

                int x = sc.nextInt();

                if (x >= min && x <= max)
                    return x;

            } else {

                sc.next();
            }

            System.out.println("Invalid choice.");
        }
    }

    // ==========================================
    // 4. GENERATE RANDOM SOURCE-TARGET PAIRS
    // ==========================================

    private static List<int[]> sample(
            Graph g, int n, Integer fixed) {

        if (g.V < 2)
            throw new IllegalArgumentException(
                    "At least two vertices required");

        long possible = fixed == null
                ? (long) g.V * (g.V - 1)
                : g.V - 1;

        if (n > possible)
            throw new IllegalArgumentException(
                    "Too many distinct pairs: max " + possible);

        List<int[]> pairs = new ArrayList<>();

        Set<Long> seen = new HashSet<>();

        Random rand = new Random(SEED);

        long maxAttempts = Math.max(1000L, 100L * n);

        for (long i = 0;
                i < maxAttempts && pairs.size() < n;
                i++) {

            int s = fixed == null
                    ? rand.nextInt(g.V)
                    : fixed;

            int t = rand.nextInt(g.V);

            if (s == t || !seen.add((long) s * g.V + t))
                continue;

            // Keep reachable pairs
            if (Double.isFinite(
                    Dijkstra.findShortestPath(g, s, t).distance)) {

                pairs.add(new int[]{s, t});
            }
        }

        if (pairs.size() != n) {

            System.out.println(
                    "Warning: requested " + n
                    + " pairs, obtained " + pairs.size()
                    + " reachable distinct pairs.");
        }

        return pairs;
    }

    // ==========================================
    // 5. CONVERT PATH TO CSV IDS
    // ==========================================

    private static String csvPath(
            Graph g, List<Integer> path) {

        StringJoiner j = new StringJoiner(";");

        for (int u : path) {

            j.add(Long.toString(g.csvId(u)));
        }

        return j.toString();
    }

    // ==========================================
    // 6. DEMO MODE
    // ==========================================

    private static void demo(
            Graph g,
            Scanner sc,
            int s) throws IOException {

        int mode = readInt(
                sc,
                "Target: 1 = internal index, 2 = coordinates: ",
                1, 2);

        int t;

        if (mode == 1) {

            t = readInt(
                    sc,
                    "T (0.." + (g.V - 1) + "): ",
                    0,
                    g.V - 1);

        } else {

            System.out.print(
                    "Latitude longitude (decimal point, space separated): ");

            double lat = sc.nextDouble();
            double lon = sc.nextDouble();

            t = g.findNearestNode(lat, lon);

            System.out.printf(
                    Locale.ROOT,
                    "Nearest T=%d, offset=%.2f m%n",
                    t,
                    Graph.haversine(
                            lat, lon, g.lat[t], g.lon[t]));
        }

        System.out.printf(
                "S=%d (CSV ID %d), T=%d (CSV ID %d)%n",
                s, g.csvId(s), t, g.csvId(t));

        SearchResult[] results = new SearchResult[3];

        for (int a = 0; a < 3; a++) {

            SearchResult r = results[a] = run(a, g, s, t);

            System.out.printf(
                    Locale.ROOT,
                    "%s: distance=%.6f m | visits=%d | "
                    + "unique=%d | time=%.6f ms | path=%s | valid=%s%n",
                    NAMES[a],
                    r.distance,
                    r.visitedCount,
                    r.uniqueVisitedCount,
                    r.executionTime / 1e6,
                    r.path,
                    validPath(g, s, t, r));
        }

        System.out.println(
                "Same distance: "
                + (same(results[0].distance, results[1].distance)
                && same(results[0].distance, results[2].distance)));

        // Export shortest paths and visited nodes
        try (PrintWriter out = new PrintWriter(
                Files.newBufferedWriter(
                        Paths.get("demo_paths.csv"),
                        StandardCharsets.UTF_8))) {

            out.println(
                    "algorithm,source_csv_id,target_csv_id,"
                    + "distance_m,path_csv_ids,visited_csv_ids");

            for (int a = 0; a < 3; a++) {

                SearchResult r = results[a];

                out.printf(
                        Locale.ROOT,
                        "%s,%d,%d,%.12f,%s,%s%n",
                        NAMES[a],
                        g.csvId(s),
                        g.csvId(t),
                        r.distance,
                        csvPath(g, r.path),
                        csvPath(g, r.visitedNodes));
            }
        }

        BidirectionalDijkstra.Result b =
                (BidirectionalDijkstra.Result) results[1];

        // Export forward and backward visits
        try (PrintWriter out = new PrintWriter(
                Files.newBufferedWriter(
                        Paths.get("demo_bidirectional_visits.csv"),
                        StandardCharsets.UTF_8))) {

            out.println("direction,csv_id");

            for (int u : b.forwardVisited)
                out.println("forward," + g.csvId(u));

            for (int u : b.backwardVisited)
                out.println("backward," + g.csvId(u));
        }
    }

    // ==========================================
    // 7. FIXED SOURCE
    // ==========================================

    private static int fixedSource(Graph g)
            throws IOException {

        Path p = Paths.get("source.txt");

        if (Files.exists(p)) {

            long id = Long.parseLong(
                    new String(
                            Files.readAllBytes(p),
                            StandardCharsets.UTF_8).trim());

            Integer s = g.originalToIndex.get(id);

            if (s == null)
                throw new IOException(
                        "source.txt ID not found in nodes.csv: " + id);

            return s;
        }

        return g.findNearestNode(
                20.995940,
                105.807693);
    }

    // ==========================================
    // 8. BENCHMARK
    // ==========================================

    private static void benchmark(
            Graph g,
            List<int[]> pairs,
            int repeats) throws IOException {

        int n = pairs.size();

        if (n == 0)
            throw new IllegalArgumentException("No reachable pairs");

        // JVM warm-up: 300 runs per algorithm
        for (int i = 0; i < 300; i++) {

            int[] p = pairs.get(i % n);

            for (int k = 0; k < 3; k++) {

                run((i + k) % 3, g, p[0], p[1]);
            }
        }

        double[] totalMs = new double[3];

        double[] totalVisits = new double[3];

        double[] totalUnique = new double[3];

        double sumDistance = 0;

        int mismatches = 0;
        int invalidPaths = 0;

        // Export detailed benchmark results
        try (PrintWriter out = new PrintWriter(
                Files.newBufferedWriter(
                        Paths.get("benchmark_results.csv"),
                        StandardCharsets.UTF_8))) {

            out.println(
                    "pair,source_index,target_index,"
                    + "source_csv_id,target_csv_id,algorithm,"
                    + "distance_m,mean_time_ms,visits,"
                    + "unique_vertices,path_valid,path_csv_ids");

            for (int i = 0; i < n; i++) {

                int s = pairs.get(i)[0];

                int t = pairs.get(i)[1];

                SearchResult[] r = new SearchResult[3];

                long[] ns = new long[3];

                boolean[] valid = {true, true, true};

                boolean matched = true;

                for (int j = 0; j < repeats; j++) {

                    // Rotate execution order
                    for (int k = 0; k < 3; k++) {

                        int a = (i + j + k) % 3;

                        r[a] = run(a, g, s, t);

                        ns[a] += r[a].executionTime;
                    }

                    for (int a = 0; a < 3; a++) {

                        valid[a] &= validPath(g, s, t, r[a]);
                    }

                    matched &=
                            same(r[0].distance, r[1].distance)
                            && same(r[0].distance, r[2].distance);
                }

                sumDistance += r[0].distance;

                if (!matched)
                    mismatches++;

                for (int a = 0; a < 3; a++) {

                    double ms = ns[a] / (1e6 * repeats);

                    totalMs[a] += ms;

                    totalVisits[a] += r[a].visitedCount;

                    totalUnique[a] += r[a].uniqueVisitedCount;

                    if (!valid[a])
                        invalidPaths++;

                    out.printf(
                            Locale.ROOT,
                            "%d,%d,%d,%d,%d,%s,%.12f,%.9f,"
                            + "%d,%d,%s,%s%n",
                            i + 1,
                            s,
                            t,
                            g.csvId(s),
                            g.csvId(t),
                            NAMES[a],
                            r[a].distance,
                            ms,
                            r[a].visitedCount,
                            r[a].uniqueVisitedCount,
                            valid[a],
                            csvPath(g, r[a].path));
                }

                // Display first five pairs
                if (i < 5) {

                    System.out.printf(
                            Locale.ROOT,
                            "Pair %d (%d -> %d): %.2f m | "
                            + "visits D=%d BD=%d A*=%d%n",
                            i + 1,
                            s,
                            t,
                            r[0].distance,
                            r[0].visitedCount,
                            r[1].visitedCount,
                            r[2].visitedCount);
                }
            }

            if (out.checkError())
                throw new IOException(
                        "Could not write benchmark_results.csv");
        }

        // Print benchmark summary
        System.out.printf(
                Locale.ROOT,
                "%nPairs=%d | repetitions=%d | "
                + "seed=%d | mean distance=%.2f m%n",
                n,
                repeats,
                SEED,
                sumDistance / n);

        System.out.printf(
                "Distance mismatches: %d | "
                + "invalid paths (pair-algorithm): %d%n",
                mismatches,
                invalidPaths);

        System.out.printf(
                "%-25s %14s %14s %14s %14s %12s%n",
                "Algorithm",
                "Mean ms",
                "Visits",
                "Unique",
                "Visit red.%",
                "Speedup");

        // Export summary CSV
        try (PrintWriter out = new PrintWriter(
                Files.newBufferedWriter(
                        Paths.get("benchmark_summary.csv"),
                        StandardCharsets.UTF_8))) {

            out.println(
                    "algorithm,pairs,repeats,seed,"
                    + "mean_distance_m,mean_time_ms,"
                    + "mean_visits,mean_unique,"
                    + "visit_reduction_pct,speedup,"
                    + "distance_mismatches,invalid_paths");

            for (int a = 0; a < 3; a++) {

                double red =
                        100 * (1 - totalVisits[a] / totalVisits[0]);

                double speed = totalMs[a] > 0
                        ? totalMs[0] / totalMs[a]
                        : Double.NaN;

                System.out.printf(
                        Locale.ROOT,
                        "%-25s %14.6f %14.2f %14.2f %14.2f %12.3f%n",
                        NAMES[a],
                        totalMs[a] / n,
                        totalVisits[a] / n,
                        totalUnique[a] / n,
                        red,
                        speed);

                out.printf(
                        Locale.ROOT,
                        "%s,%d,%d,%d,%.12f,%.9f,%.6f,"
                        + "%.6f,%.6f,%.6f,%d,%d%n",
                        NAMES[a],
                        n,
                        repeats,
                        SEED,
                        sumDistance / n,
                        totalMs[a] / n,
                        totalVisits[a] / n,
                        totalUnique[a] / n,
                        red,
                        speed,
                        mismatches,
                        invalidPaths);
            }

            if (out.checkError())
                throw new IOException(
                        "Could not write benchmark_summary.csv");
        }

        if (mismatches > 0 || invalidPaths > 0) {

            System.out.println(
                    "WARNING: resolve correctness failures "
                    + "before using performance results.");
        }

        System.out.println(
                "Saved benchmark_results.csv "
                + "and benchmark_summary.csv");
    }

    // ==========================================
    // 9. MAIN PROGRAM
    // ==========================================

    public static void main(String[] args)
            throws IOException {

        Graph g = Graph.loadFromCSV(
                args.length > 0 ? args[0] : "nodes.csv",
                args.length > 1 ? args[1] : "edges.csv");

        g.printInfo();

        if (g.V != 994 || g.E != 2284) {

            System.out.println(
                    "Note: dataset differs from original 994/2284; "
                    + "verify if intended.");
        }

        try (Scanner sc =
                new Scanner(System.in).useLocale(Locale.ROOT)) {

            while (true) {

                System.out.println(
                        "\n1. Benchmark random S,T"
                        + "\n2. Benchmark fixed S, random T"
                        + "\n3. Demo fixed S, choose T"
                        + "\n0. Exit");

                System.out.print("Choice: ");

                if (!sc.hasNext())
                    break;

                if (!sc.hasNextInt()) {

                    sc.next();

                    continue;
                }

                int mode = sc.nextInt();

                if (mode == 0)
                    break;

                if (mode == 3) {

                    demo(g, sc, fixedSource(g));

                    continue;
                }

                if (mode != 1 && mode != 2) {

                    System.out.println("Invalid choice.");

                    continue;
                }

                Integer s = mode == 2
                        ? fixedSource(g)
                        : null;

                long max = s == null
                        ? (long) g.V * (g.V - 1)
                        : g.V - 1;

                if (max < 1) {

                    System.out.println("Not enough vertices.");

                    continue;
                }

                int n = readInt(
                        sc,
                        "Number of pairs: ",
                        1,
                        (int) Math.min(max, 100000));

                int r = readInt(
                        sc,
                        "Repetitions per pair (suggest 5 or 10): ",
                        1,
                        100);

                if (s != null) {

                    System.out.println(
                            "Fixed S index: " + s
                            + ", CSV ID: " + g.csvId(s));
                }

                benchmark(g, sample(g, n, s), r);
            }
        }
    }
}
