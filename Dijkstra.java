
import java.util.*;

public class Dijkstra {

    private static class State {

        final int vertex;
        final double distance;

        State(int v, double d) {
            vertex = v;
            distance = d;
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

        long start = System.nanoTime();

        double[] dist = new double[graph.V];
        int[] parent = new int[graph.V];
        boolean[] settled = new boolean[graph.V];

        Arrays.fill(dist, Double.POSITIVE_INFINITY);
        Arrays.fill(parent, -1);

        List<Integer> visited = new ArrayList<>();

        PriorityQueue<State> pq = new PriorityQueue<>(
                Comparator.comparingDouble(
                        (State a) -> a.distance)
                        .thenComparingInt(a -> a.vertex));

        dist[source] = 0;

        pq.offer(new State(source, 0));

        while (!pq.isEmpty()) {

            State curr = pq.poll();

            int u = curr.vertex;

            if (settled[u])
                continue;

            settled[u] = true;

            visited.add(u);

            // Stop when target is settled
            if (u == target)
                break;

            for (Graph.Edge e : graph.getNeighbors(u)) {

                int v = e.to;

                double next = dist[u] + e.weight;

                // Relaxation
                if (!settled[v] && next < dist[v]) {

                    dist[v] = next;

                    parent[v] = u;

                    pq.offer(new State(v, next));
                }
            }
        }

        long elapsed = System.nanoTime() - start;

        return new Result(
                dist[target],
                SearchResult.restore(
                        parent, target, dist[target]),
                visited,
                elapsed);
    }
}
