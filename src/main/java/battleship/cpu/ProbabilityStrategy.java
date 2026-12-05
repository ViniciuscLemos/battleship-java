package battleship.cpu;

import battleship.model.Board;
import battleship.model.ShotResult;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Hard mode. Before each shot it counts, for every cell, in how many ways the ships still
 * afloat could be lying over it, given what it already knows (misses, hits, sunk ships), and
 * shoots the cell with the most. With a hit still open, only the ways that pass over that hit
 * count, and they count more, so it finishes a ship before going hunting again.
 *
 * It isn't told which ship sank, so it guesses the size from the run of hits that ended on
 * the sinking shot.
 */
public class ProbabilityStrategy implements CpuStrategy {

    private static final int[] FLEET = {5, 4, 3, 3, 2};

    private final Random rng;
    private final boolean[][] tried = new boolean[Board.SIZE][Board.SIZE];
    private final boolean[][] miss = new boolean[Board.SIZE][Board.SIZE];
    // hits of ships that haven't sunk yet
    private final boolean[][] open = new boolean[Board.SIZE][Board.SIZE];
    private final List<Integer> afloat = new ArrayList<>();

    public ProbabilityStrategy(Random rng) {
        this.rng = rng;
        for (int size : FLEET) afloat.add(size);
    }

    @Override
    public int[] chooseTarget() {
        List<int[]> best = bestCells();
        // ties are common at the start; picking one at random keeps it from opening the same way every match
        return best.isEmpty() ? null : best.get(rng.nextInt(best.size()));
    }

    /**
     * The best cell without the random pick among ties, so the same board always gets the same
     * answer. It's what the player's hint uses, fed with the player's own shots.
     */
    public int[] suggest() {
        List<int[]> best = bestCells();
        return best.isEmpty() ? null : best.get(0);
    }

    private List<int[]> bestCells() {
        int[][] score = heat();
        List<int[]> best = new ArrayList<>();
        int top = -1;
        for (int r = 0; r < Board.SIZE; r++) {
            for (int c = 0; c < Board.SIZE; c++) {
                if (tried[r][c]) continue;
                if (score[r][c] > top) {
                    top = score[r][c];
                    best.clear();
                }
                if (score[r][c] == top) best.add(new int[]{r, c});
            }
        }
        return best;
    }

    /** How many placements of the remaining ships cover each cell. */
    int[][] heat() {
        int[][] score = new int[Board.SIZE][Board.SIZE];
        boolean hunting = anyOpen();
        for (int size : afloat) {
            for (int r = 0; r < Board.SIZE; r++) {
                for (int c = 0; c < Board.SIZE; c++) {
                    addPlacement(score, r, c, size, 0, 1, hunting);
                    addPlacement(score, r, c, size, 1, 0, hunting);
                }
            }
        }
        return score;
    }

    private void addPlacement(int[][] score, int row, int col, int size, int dr, int dc, boolean hunting) {
        int endR = row + dr * (size - 1);
        int endC = col + dc * (size - 1);
        if (endR >= Board.SIZE || endC >= Board.SIZE) return;
        int hits = 0;
        for (int i = 0; i < size; i++) {
            int r = row + dr * i, c = col + dc * i;
            // a miss, or a hit that belongs to a ship already sunk, rules the placement out
            if (miss[r][c] || (tried[r][c] && !open[r][c])) return;
            if (open[r][c]) hits++;
        }
        if (hunting && hits == 0) return;
        // more open hits on the line means it's more likely the real one
        int weight = hunting ? hits * hits * 10 : 1;
        for (int i = 0; i < size; i++) {
            int r = row + dr * i, c = col + dc * i;
            if (!tried[r][c]) score[r][c] += weight;
        }
    }

    private boolean anyOpen() {
        for (boolean[] row : open)
            for (boolean cell : row)
                if (cell) return true;
        return false;
    }

    @Override
    public void registerResult(int row, int col, ShotResult result) {
        tried[row][col] = true;
        if (result == ShotResult.MISS) {
            miss[row][col] = true;
            return;
        }
        open[row][col] = true;
        if (result == ShotResult.SUNK) closeSunkShip(row, col);
    }

    /** Takes the sunk ship's cells out of the open hits and its size out of the fleet. */
    private void closeSunkShip(int row, int col) {
        int[] across = run(row, col, 0, 1);
        int[] down = run(row, col, 1, 0);
        int lengthAcross = across[1] - across[0] + 1;
        int lengthDown = down[1] - down[0] + 1;
        // the run whose length is a ship still afloat; when both or neither fit, the longer one
        boolean horizontal = afloat.contains(lengthAcross) != afloat.contains(lengthDown)
            ? afloat.contains(lengthAcross)
            : lengthAcross >= lengthDown;
        int[] span = horizontal ? across : down;
        int size = Math.min(span[1] - span[0] + 1, maxAfloat());
        // the ship ends on the sinking shot, so the cells taken are the ones next to it
        int first = (horizontal ? col : row) == span[1] ? span[1] - size + 1 : Math.max(span[0], (horizontal ? col : row) - size + 1);
        for (int i = first; i < first + size; i++) {
            if (horizontal) open[row][i] = false;
            else open[i][col] = false;
        }
        afloat.remove(Integer.valueOf(closestAfloat(size)));
    }

    /** Where the run of open hits through (row, col) starts and ends along one direction. */
    private int[] run(int row, int col, int dr, int dc) {
        int start = dr == 0 ? col : row;
        int end = start;
        while (start - 1 >= 0 && (dr == 0 ? open[row][start - 1] : open[start - 1][col])) start--;
        while (end + 1 < Board.SIZE && (dr == 0 ? open[row][end + 1] : open[end + 1][col])) end++;
        return new int[]{start, end};
    }

    private int maxAfloat() {
        return afloat.stream().mapToInt(Integer::intValue).max().orElse(1);
    }

    private int closestAfloat(int size) {
        int best = afloat.get(0);
        for (int s : afloat) if (Math.abs(s - size) < Math.abs(best - size)) best = s;
        return best;
    }
}
