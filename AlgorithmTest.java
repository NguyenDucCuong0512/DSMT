
import java.util.*;

/** Independent Floyd-Warshall reference,
 * for generated test cases only.
 */
public class AlgorithmTest {

    public static void main(String[] args) {

        Random r = new Random(12345);

        int cases = 0;

        // Generate 300 directed graphs
        for (int k = 0; k < 300; k++) {

            int n = 2 + r.nextInt(19);

            Graph g = new Graph(n);

            double[][] d = new double[n][n];

            for (int i = 0; i < n; i++) {

                Arrays.fill(
                        d[i],
                        Double.POSITIVE_INFINITY);

                d[i][i] = 0;

                g.lat[i] = 20 + r.nextDouble() / 100;

                g.lon[i] = 105 + r.nextDouble() / 100;
            }

            // Generate random weighted edges
            for (int i = 0; i < n * n / 2; i++) {

                if (r.nextBoolean()) {

                    int u = r.nextInt(n);
                    int v = r.nextInt(n);

                    double w = k % 3 == 0
                            ? r.nextInt(20)
                            : Graph.haversine(
                                    g.lat[u], g.lon[u],
                                    g.lat[v], g.lon[v])
                                    * (0.5 + r.nextDouble());

                    g.addEdge(u, v, w);

                    d[u][v] = Math.min(d[u][v], w);
                }
            }

            // Floyd-Warshall
            for (int m = 0; m < n; m++) {

                for (int i = 0; i < n; i++) {

                    for (int j = 0; j < n; j++) {

                        d[i][j] = Math.min(
                                d[i][j],
                                d[i][m] + d[m][j]);
                    }
                }
            }

            g.prepareHeuristic();

            // Compare all source-target pairs
            for (int s = 0; s < n; s++) {

                for (int t = 0; t < n; t++) {

                    SearchResult[] results = {

                        Dijkstra.findShortestPath(g, s, t),

                        BidirectionalDijkstra.findShortestPath(g, s, t),

                        AStar.findShortestPath(g, s, t)
                    };

                    for (SearchResult a : results) {

                        if (!Main.same(a.distance, d[s][t])
                                || !Main.validPath(g, s, t, a)) {

                            throw new AssertionError(
                                    "Failure graph " + k
                                    + " pair " + s + "," + t
                                    + " expected " + d[s][t]
                                    + " actual " + a.distance
                                    + " path " + a.path);
                        }
                    }

                    cases++;
                }
            }
        }

        System.out.println(
                "PASS: 300 directed graphs, "
                + cases
                + " source-target pairs, all 3 algorithms "
                + "vs Floyd-Warshall.");
    }
}

