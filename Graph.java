
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** Directed weighted multigraph. IDs in CSV need not be consecutive. */
public class Graph {
    public static class Edge {
        public final int to;
        public final double weight;

        public Edge(int to, double weight) {
            this.to = to;
            this.weight = weight;
        }
    }

    public final int V;
    public int E;
    public final double[] lat, lon;

    private final List<List<Edge>> adj, revAdj;

    public final Map<Long, Integer> originalToIndex = new HashMap<>();
    public final List<Long> indexToOriginal = new ArrayList<>();

    private double heuristicScale = Double.NaN;

    public Graph(int n) {
        if (n < 1)
            throw new IllegalArgumentException("Empty graph");

        V = n;
        lat = new double[n];
        lon = new double[n];

        adj = new ArrayList<>(n);
        revAdj = new ArrayList<>(n);

        for (int i = 0; i < n; i++) {
            adj.add(new ArrayList<>());
            revAdj.add(new ArrayList<>());
        }
    }

    public void checkVertex(int u) {
        if (u < 0 || u >= V)
            throw new IllegalArgumentException("Invalid index: " + u);
    }

    public void addEdge(int u, int v, double w) {
        checkVertex(u);
        checkVertex(v);

        if (!Double.isFinite(w) || w < 0)
            throw new IllegalArgumentException("Invalid weight: " + w);

        adj.get(u).add(new Edge(v, w));
        revAdj.get(v).add(new Edge(u, w));

        E++;
        heuristicScale = Double.NaN;
    }

    public List<Edge> getNeighbors(int u) {
        return adj.get(u);
    }

    public List<Edge> getReverseNeighbors(int u) {
        return revAdj.get(u);
    }

    public static double haversine(
            double lat1, double lon1,
            double lat2, double lon2) {

        double a =
                Math.pow(Math.sin(Math.toRadians(lat2 - lat1) / 2), 2)
                + Math.cos(Math.toRadians(lat1))
                * Math.cos(Math.toRadians(lat2))
                * Math.pow(Math.sin(Math.toRadians(lon2 - lon1) / 2), 2);

        a = Math.max(0, Math.min(1, a));

        return 2 * 6371009.0
                * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    private double geographic(int u, int v) {
        return haversine(lat[u], lon[u], lat[v], lon[v]);
    }

    // Calibrate once, outside timed searches:
    // alpha * geographic(u,v) <= w(u,v).
    // The triangle inequality then gives a consistent
    // heuristic (up to floating-point roundoff).
    public double prepareHeuristic() {

        if (!Double.isNaN(heuristicScale))
            return heuristicScale;

        double alpha = 1.0;

        for (int u = 0; u < V; u++) {
            for (Edge e : adj.get(u)) {

                double d = geographic(u, e.to);

                if (d > 0)
                    alpha = Math.min(alpha, e.weight / d);
            }
        }

        heuristicScale = alpha < 1
                ? alpha * (1 - 1e-12)
                : 1.0;

        return heuristicScale;
    }

    public double heuristic(int u, int t) {
        return prepareHeuristic() * geographic(u, t);
    }

    public int findNearestNode(double latitude, double longitude) {

        validateCoords(latitude, longitude);

        int best = 0;
        double min = Double.POSITIVE_INFINITY;

        for (int i = 0; i < V; i++) {

            double d = haversine(
                    latitude, longitude,
                    lat[i], lon[i]);

            if (d < min) {
                min = d;
                best = i;
            }
        }

        return best;
    }

    private static void validateCoords(double a, double b) {

        if (!Double.isFinite(a)
                || !Double.isFinite(b)
                || Math.abs(a) > 90
                || Math.abs(b) > 180) {

            throw new IllegalArgumentException("Invalid coordinates");
        }
    }

    private static int col(
            String[] header, String... aliases) throws IOException {

        for (int i = 0; i < header.length; i++) {

            for (String a : aliases) {

                if (header[i].replace("\uFEFF", "")
                        .trim().equalsIgnoreCase(a)) {

                    return i;
                }
            }
        }

        throw new IOException(
                "Missing column: " + Arrays.toString(aliases));
    }

    private static String[] header(BufferedReader br)
            throws IOException {

        String s = br.readLine();

        if (s == null)
            throw new IOException("Empty CSV");

        return s.split(",", -1);
    }

    private static String field(String[] row, int i) {
        return row[i].trim();
    }

    public static Graph loadFromCSV(
            String nodesFile, String edgesFile) throws IOException {

        Map<Long, Integer> ids = new HashMap<>();
        List<Long> reverse = new ArrayList<>();
        List<double[]> coords = new ArrayList<>();

        // Read nodes
        try (BufferedReader br = Files.newBufferedReader(
                Paths.get(nodesFile), StandardCharsets.UTF_8)) {

            String[] h = header(br);

            int id = col(h, "id", "osmid", "node");
            int y = col(h, "latitude", "lat", "y");
            int x = col(h, "longitude", "lon", "lng", "x");

            String line;
            int num = 1;

            while ((line = br.readLine()) != null) {

                num++;

                if (line.trim().isEmpty())
                    continue;

                try {

                    String[] r = line.split(",", -1);

                    long k = Long.parseLong(field(r, id));

                    double a = Double.parseDouble(field(r, y));
                    double b = Double.parseDouble(field(r, x));

                    validateCoords(a, b);

                    if (ids.putIfAbsent(k, reverse.size()) != null)
                        throw new IllegalArgumentException(
                                "Duplicate node ID: " + k);

                    reverse.add(k);
                    coords.add(new double[]{a, b});

                } catch (RuntimeException e) {

                    throw new IOException(
                            nodesFile + ":" + num + ": "
                                    + e.getMessage(), e);
                }
            }
        }

        if (reverse.isEmpty())
            throw new IOException("No nodes");

        Graph g = new Graph(reverse.size());

        g.originalToIndex.putAll(ids);
        g.indexToOriginal.addAll(reverse);

        for (int i = 0; i < g.V; i++) {
            g.lat[i] = coords.get(i)[0];
            g.lon[i] = coords.get(i)[1];
        }

        // Read directed edges
        try (BufferedReader br = Files.newBufferedReader(
                Paths.get(edgesFile), StandardCharsets.UTF_8)) {

            String[] h = header(br);

            int s = col(h, "source", "u", "from");
            int t = col(h, "target", "v", "to");
            int w = col(h, "weight", "length", "cost", "distance");

            String line;
            int num = 1;

            while ((line = br.readLine()) != null) {

                num++;

                if (line.trim().isEmpty())
                    continue;

                try {

                    String[] r = line.split(",", -1);

                    Integer u = ids.get(
                            Long.parseLong(field(r, s)));

                    Integer v = ids.get(
                            Long.parseLong(field(r, t)));

                    if (u == null || v == null)
                        throw new IllegalArgumentException(
                                "Unknown endpoint ID");

                    g.addEdge(
                            u, v,
                            Double.parseDouble(field(r, w)));

                } catch (RuntimeException e) {

                    throw new IOException(
                            edgesFile + ":" + num + ": "
                                    + e.getMessage(), e);
                }
            }
        }

        g.prepareHeuristic();

        return g;
    }

    public void printInfo() {

        System.out.printf(
                Locale.ROOT,
                "V = %d | E = %d | E/V = %.4f | alpha = %.12f%n",
                V, E, (double) E / V, prepareHeuristic());
    }

    public long csvId(int u) {
        return indexToOriginal.isEmpty()
                ? u : indexToOriginal.get(u);
    }
}
