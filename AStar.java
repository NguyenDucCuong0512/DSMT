
import java.util.*;

public class AStar {

    private static class State {

        final int vertex;

        final double g, f;

        State(int v, double g, double f) {

            vertex = v;

            this.g = g;
            this.f = f;
        }
    }

    public static class Result extends SearchResult {

        Result(
                double d,
                List<Integer> p,
                List<Integer> v,
                long ns) {

            super(d, p, v, ns);
        }
    }

    public static Result findShortestPath(
            Graph graph, int source, int target) {

        graph.checkVertex(source);
        graph.checkVertex(target);

        // Prepare heuristic outside timed search
        graph.prepareHeuristic();

        long start = System.nanoTime();

        double[] g = new double[graph.V];

        int[] parent = new int[graph.V];

        Arrays.fill(g, Double.POSITIVE_INFINITY);
        Arrays.fill(parent, -1);

        List<Integer> visited = new ArrayList<>();

        PriorityQueue<State> pq =
                new PriorityQueue<>(
                        Comparator.comparingDouble(
                                (State a) -> a.f)
                                .thenComparingInt(a -> a.vertex));

        g[source] = 0;

        pq.offer(
                new State(
                        source,
                        0,
                        graph.heuristic(source, target)));

        while (!pq.isEmpty()) {

            State curr = pq.poll();

            int u = curr.vertex;

            // Stale entries; allow reopening if improved
            if (curr.g > g[u])
                continue;

            visited.add(u);

            if (u == target)
                break;

            for (Graph.Edge e : graph.getNeighbors(u)) {

                int v = e.to;

                double next = g[u] + e.weight;

                if (next < g[v]) {

                    g[v] = next;

                    parent[v] = u;

                    pq.offer(
                            new State(
                                    v,
                                    next,
                                    next + graph.heuristic(v, target)));
                }
            }
        }

        long elapsed = System.nanoTime() - start;

        return new Result(
                g[target],
                SearchResult.restore(
                        parent, target, g[target]),
                visited,
                elapsed);
    }
}
