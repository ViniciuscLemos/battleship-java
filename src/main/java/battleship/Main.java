package battleship;

import battleship.cpu.CpuStrategy;
import battleship.cpu.HuntTargetStrategy;
import battleship.cpu.ProbabilityStrategy;
import battleship.cpu.RandomStrategy;

import java.util.Locale;
import java.util.NoSuchElementException;
import java.util.Random;
import java.util.Scanner;

public class Main {

    public static void main(String[] args) {
        Scanner sc = new Scanner(System.in);

        System.out.print("Seed (empty for random): ");
        String seedStr = sc.nextLine().trim();
        long seed;
        if (seedStr.isEmpty()) {
            // a random seed, but shown, so a good match can be played again
            seed = new Random().nextInt(1_000_000);
            System.out.println("Seed for this match: " + seed + " (type it next time to replay it)");
        } else {
            try { seed = Long.parseLong(seedStr); }
            catch (NumberFormatException e) { seed = seedStr.hashCode(); }
        }
        Random rng = new Random(seed);

        int wins = 0, losses = 0;
        // the fewest shots it took to win, while the program is open
        Integer best = null;
        try {
            System.out.println("Add \"salvo\" (like 2 salvo) to fire one shot per ship you still have afloat, every turn. So does the CPU.");
            System.out.print("Difficulty: 1) Easy  2) Normal  3) Hard (default 2): ");
            String answer = sc.nextLine().trim().toLowerCase(Locale.ROOT);
            boolean salvo = answer.endsWith("salvo");
            String level = salvo ? answer.substring(0, answer.length() - "salvo".length()).trim() : answer;
            do {
                CpuStrategy cpu = switch (level) {
                    case "1" -> new RandomStrategy(rng);
                    case "3" -> new ProbabilityStrategy(rng);
                    default -> new HuntTargetStrategy(rng);
                };
                Game game = new Game(sc, rng, cpu, salvo);
                if (game.run()) {
                    wins++;
                    System.out.println(bestLine(best, game.playerShots()));
                    if (best == null || game.playerShots() < best) best = game.playerShots();
                } else {
                    losses++;
                }
                System.out.printf("%nScore: you %d x %d CPU%n", wins, losses);
                System.out.print("Play again? (y/N): ");
            } while (yes(sc.nextLine()));
        } catch (NoSuchElementException e) {
            // Ctrl+D / Ctrl+Z
            System.out.println("\nInput closed. See you next time!");
        } finally {
            sc.close();
        }
    }

    /** What to say after a win, compared with the best one so far (null before the first). */
    static String bestLine(Integer best, int shots) {
        if (best == null) return "Won in " + shots + " shots.";
        if (shots < best) return "Won in " + shots + " shots, a new best (it was " + best + ").";
        return "Won in " + shots + " shots. Best this session: " + best + ".";
    }

    private static boolean yes(String answer) {
        String s = answer.trim().toLowerCase(Locale.ROOT);
        return s.equals("y") || s.equals("yes");
    }
}
