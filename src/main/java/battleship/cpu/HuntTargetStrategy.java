package battleship.cpu;

import battleship.model.Board;
import battleship.model.ShotResult;

import java.util.ArrayDeque;
import java.util.Random;

/**
 * Hunt-and-Target strategy.
 *
 * How it plays:
 * <ol>
 *   <li><b>Hunt:</b> shoots at random, preferring cells whose index sum
 *       is even, which lowers the average number of shots needed.</li>
 *   <li><b>Target:</b> after hitting a ship, queues the four neighboring
 *       cells to try next. Two hits side by side show which way the ship lies,
 *       so the two ends of that line jump to the front of the queue.</li>
 *   <li>After sinking a ship, drops the target queue (60% of the time)
 *       and goes back to hunting, so it doesn't waste shots around the wreck.</li>
 * </ol>
 */
public class HuntTargetStrategy implements CpuStrategy {

    private final Random             rng;
    private final boolean[][]        tried;
    private final ArrayDeque<int[]>  targets;
    private final boolean[][]        hit;  // hits on ships that aren't sunk yet

    public HuntTargetStrategy(Random rng) {
        this.rng     = rng;
        this.tried   = new boolean[Board.SIZE][Board.SIZE];
        this.targets = new ArrayDeque<>();
        this.hit     = new boolean[Board.SIZE][Board.SIZE];
    }

    @Override
    public int[] chooseTarget() {
        // Target phase: use up the pending targets from earlier hits
        while (!targets.isEmpty()) {
            int[] t = targets.removeFirst();
            int r = t[0], c = t[1];
            if (Board.SIZE > r && r >= 0 && Board.SIZE > c && c >= 0 && !tried[r][c]) {
                return t;
            }
        }

        // Hunt phase: random, preferring the checkerboard cells
        for (int attempt = 0; attempt < 5_000; attempt++) {
            int r = rng.nextInt(Board.SIZE);
            int c = rng.nextInt(Board.SIZE);
            if (!tried[r][c] && ((r + c) % 2 == 0 || rng.nextInt(100) < 25)) {
                return new int[]{r, c};
            }
        }

        // Fallback: first cell not tried yet
        for (int r = 0; r < Board.SIZE; r++)
            for (int c = 0; c < Board.SIZE; c++)
                if (!tried[r][c]) return new int[]{r, c};

        return null; // all 100 cells were tried, the game is about to end
    }

    @Override
    public void registerResult(int row, int col, ShotResult result) {
        tried[row][col] = true;

        if (result == ShotResult.HIT) {
            hit[row][col] = true;
            enqueueNeighbors(row, col);
            followLine(row, col);
        } else if (result == ShotResult.SUNK) {
            // the cells of the sunk ship aren't leads anymore; the ones next to it may still be
            // another ship, so only this run of hits is forgotten
            hit[row][col] = false;
            for (int[] d : new int[][]{{0, 1}, {0, -1}, {1, 0}, {-1, 0}}) {
                for (int r = row + d[0], c = col + d[1]; inside(r, c) && hit[r][c]; r += d[0], c += d[1]) {
                    hit[r][c] = false;
                }
            }
            if (rng.nextInt(100) < 60) {
                targets.clear(); // drop the wreck, go back to hunting
            } else {
                enqueueNeighbors(row, col);
            }
        }
    }

    private static boolean inside(int r, int c) {
        return r >= 0 && r < Board.SIZE && c >= 0 && c < Board.SIZE;
    }

    // with a hit next to this one, the ship runs along that line: the first untried cell
    // past each end of the run goes to the front, so it doesn't wander off sideways
    private void followLine(int row, int col) {
        for (int[] d : new int[][]{{0, 1}, {1, 0}}) {
            boolean before = inside(row - d[0], col - d[1]) && hit[row - d[0]][col - d[1]];
            boolean after = inside(row + d[0], col + d[1]) && hit[row + d[0]][col + d[1]];
            if (!before && !after) continue;
            for (int sign : new int[]{-1, 1}) {
                int r = row, c = col;
                while (inside(r, c) && hit[r][c]) { r += sign * d[0]; c += sign * d[1]; }
                if (inside(r, c) && !tried[r][c]) targets.addFirst(new int[]{r, c});
            }
        }
    }

    private void enqueueNeighbors(int row, int col) {
        targets.addLast(new int[]{row + 1, col});
        targets.addLast(new int[]{row - 1, col});
        targets.addLast(new int[]{row, col + 1});
        targets.addLast(new int[]{row, col - 1});
    }
}
