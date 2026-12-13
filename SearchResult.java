
import java.util.*;

/** Common measurement: valid queue removals (settling events),
 * including target if removed.
 */
public class SearchResult {

    public final double distance;

    public final List<Integer> path, visitedNodes;

    public final int visitedCount, uniqueVisitedCount;

    public final long executionTime;

    public SearchResult(
            double distance,
            List<Integer> path,
            List<Integer> visited,
            long elapsed) {

        this.distance = distance;
        this.path = path;
        this.visitedNodes = visited;

        this.visitedCount = visited.size();

        this.uniqueVisitedCount =
                new HashSet<>(visited).size();

        this.executionTime = elapsed;
    }

    static List<Integer> restore(
            int[] parent,
            int target,
            double distance) {

        List<Integer> path = new ArrayList<>();

        if (Double.isFinite(distance)) {

            for (int u = target; u != -1; u = parent[u]) {
                path.add(u);
            }

            Collections.reverse(path);
        }

        return path;
    }
}
