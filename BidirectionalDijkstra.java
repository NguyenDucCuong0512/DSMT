
import java.util.*;

public class BidirectionalDijkstra {

    private static class State {

        final int vertex;
        final double distance;

        State(int v, double d) {
            vertex = v;
            distance = d;
        }
    }

    private static class Search {

        final double[] dist;
        final int[] parent;
        final boolean[] settled;

        final List<Integer> visited = new ArrayList<>();

        final PriorityQueue<State> pq =
                new PriorityQueue<>(
                        Comparator.comparingDouble(
                                (State a) -> a.distance)
                                .thenComparingInt(a -> a.vertex));

        Search(int n, int start) {

            dist = new double[n];
            parent = new int[n];
            settled = new boolean[n];

            Arrays.fill(dist, Double.POSITIVE_INFINITY);
            Arrays.fill(parent, -1);

            dist[start] = 0;

            pq.offer(new State(start, 0));
        }

        double minimum() {

            while (!pq.isEmpty()) {

                State s = pq.peek();

                if (settled[s.vertex]
                        || s.distance > dist[s.vertex]) {

                    pq.poll();

                } else {

                    return s.distance;
                }
            }

            return Double.POSITIVE_INFINITY;
        }
    }

    public static class Result extends SearchResult {

        public final List<Integer> forwardVisited;
        public final List<Integer> backwardVisited;

        public final int meetingNode;

        Result(
                double d,
                List<Integer> path,
                List<Integer> visits,
                List<Integer> f,
                List<Integer> b,
                int meet,
                long ns) {

            super(d, path, visits, ns);

            forwardVisited = f;
            backwardVisited = b;
            meetingNode = meet;
        }
    }

    public static Result findShortestPath(
            Graph graph, int source, int target) {

        graph.checkVertex(source);
        graph.checkVertex(target);

        long start = System.nanoTime();

        // Source equals target
        if (source == target) {

            List<Integer> one =
                    Collections.singletonList(source);

            return new Result(
                    0,
                    one,
                    one,
                    one,
                    Collections.emptyList(),
                    source,
                    System.nanoTime() - start);
        }

        // Forward and backward searches
        Search f = new Search(graph.V, source);
        Search b = new Search(graph.V, target);

        List<Integer> visits = new ArrayList<>();

        double mu = Double.POSITIVE_INFINITY;

        int meet = -1;

        while (true) {

            double minF = f.minimum();
            double minB = b.minimum();

            // Optimal stopping condition
            if (!Double.isFinite(minF)
                    || !Double.isFinite(minB)
                    || minF + minB >= mu) {

                break;
            }

            boolean forward = minF <= minB;

            Search a = forward ? f : b;
            Search other = forward ? b : f;

            int u = a.pq.poll().vertex;

            a.settled[u] = true;

            a.visited.add(u);

            visits.add(u);

            // Update best known path
            double candidate =
                    a.dist[u] + other.dist[u];

            if (candidate < mu) {

                mu = candidate;

                meet = u;
            }

            // Select original or reversed graph
            List<Graph.Edge> edges = forward
                    ? graph.getNeighbors(u)
                    : graph.getReverseNeighbors(u);

            // Relaxation
            for (Graph.Edge e : edges) {

                int v = e.to;

                if (a.settled[v])
                    continue;

                double next = a.dist[u] + e.weight;

                if (next < a.dist[v]) {

                    a.dist[v] = next;

                    a.parent[v] = u;

                    a.pq.offer(new State(v, next));

                    candidate = next + other.dist[v];

                    if (candidate < mu) {

                        mu = candidate;

                        meet = v;
                    }
                }
            }
        }

        long elapsed = System.nanoTime() - start;

        // Restore shortest path
        List<Integer> path = new ArrayList<>();

        if (meet != -1) {

            // From meeting node back to source
            for (int u = meet; u != -1; u = f.parent[u]) {

                path.add(u);
            }

            Collections.reverse(path);

            // From meeting node toward target
            for (int u = b.parent[meet];
                    u != -1;
                    u = b.parent[u]) {

                path.add(u);
            }
        }

        return new Result(
                mu,
                path,
                visits,
                f.visited,
                b.visited,
                meet,
                elapsed);
    }
}
