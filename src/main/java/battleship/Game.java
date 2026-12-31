package battleship;

import battleship.cpu.CpuStrategy;
import battleship.cpu.ProbabilityStrategy;
import battleship.engine.CoordParser;
import battleship.engine.GameLog;
import battleship.model.*;
import battleship.ui.BoardPrinter;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Scanner;

/** Runs the match. The AI lives in CpuStrategy and the printing in BoardPrinter. */
public class Game {

    private static final String[] SHIP_NAMES = {
            "Carrier", "Battleship", "Cruiser", "Submarine", "Destroyer"
    };
    private static final int[] SHIP_SIZES = {5, 4, 3, 3, 2};

    // one shot per ship still afloat each turn, instead of always one
    private final boolean     salvo;
    private final Scanner     sc;
    private final Random      rng;
    private final CpuStrategy cpuStrategy;
    private final GameLog     log;

    private final Board playerBoard;
    private final Board playerShotsBoard;  // where the player already shot
    private final Board cpuBoard;

    private final Fleet playerFleet;
    private final Fleet cpuFleet;

    private int playerShots, playerHits, cpuShots, cpuHits;
    // hits in a row; a miss resets the current one
    private int playerStreak, playerBestStreak, cpuStreak, cpuBestStreak;
    // a lost match can be ended early instead of only by closing the program
    private boolean gaveUp;
    // the hard CPU's way of thinking, but looking at the player's shots, for the hint
    private final ProbabilityStrategy advisor = new ProbabilityStrategy(new Random(0));
    private int hints;
    // how many shots the hard CPU takes on the enemy board, to compare at the end
    private int hardCpuShots;
    // "Destroyer (shot 12)" for each ship sunk, in order, for the stats
    private final List<String> playerSunk = new ArrayList<>(), cpuSunk = new ArrayList<>();

    // the last hit on a ship still afloat, where "right" and the others start from
    private int[] lastHit;

    public Game(Scanner sc, Random rng, CpuStrategy cpuStrategy) {
        this(sc, rng, cpuStrategy, false);
    }

    public Game(Scanner sc, Random rng, CpuStrategy cpuStrategy, boolean salvo) {
        this.salvo       = salvo;
        this.sc          = sc;
        this.rng         = rng;
        this.cpuStrategy = cpuStrategy;
        this.log         = new GameLog();

        playerBoard      = new Board();
        playerShotsBoard = new Board();
        cpuBoard         = new Board();

        playerFleet = new Fleet(playerBoard, buildShips());
        cpuFleet    = new Fleet(cpuBoard,    buildShips());
    }

    /** How many shots the player fired, for the best win of the session. */
    public int playerShots() {
        return playerShots;
    }

    /** Plays one match. Returns {@code true} if the player won (giving up counts as a loss). */
    public boolean run() {
        System.out.println("=== BATTLESHIP ===");
        setupPlayerFleet();
        cpuFleet.placeAllRandom(rng);
        // played now, on a copy, so the number is ready for the stats at the end
        hardCpuShots = shotsToSink(cpuFleet.freshCopy());
        playLoop();
        printStats();
        askShowLog();
        return cpuFleet.allSunk();
    }

    private void setupPlayerFleet() {
        System.out.println("\nFleet placement. Coordinates: A-J and 1-10 (e.g. A1, J10).");
        System.out.print("Place the ships yourself? (y/N): ");
        String answer = sc.nextLine().trim().toLowerCase(Locale.ROOT);

        if (answer.equals("y") || answer.equals("yes")) {
            placeManually();
        } else {
            playerFleet.placeAllRandom(rng);
            System.out.println("Fleet placed automatically.");
        }
    }

    private void placeManually() {
        int id = 0;
        while (id < SHIP_NAMES.length) {
            boolean placed = false;
            while (!placed) {
                System.out.println();
                BoardPrinter.printSingle("YOUR BOARD", playerBoard, true);
                System.out.printf("Placing: %s (size %d)%n", SHIP_NAMES[id], SHIP_SIZES[id]);

                System.out.print("Starting coordinate (e.g. A1, or A1 H to give the direction too; auto places the rest"
                        + (id > 0 ? ", undo takes back the " + SHIP_NAMES[id - 1] : "") + "): ");
                String line = sc.nextLine().trim();
                // a ship put in the wrong place used to stay there for the whole match
                if (line.equalsIgnoreCase("undo")) {
                    if (id == 0) { System.out.println("No ship placed yet."); continue; }
                    id--;
                    playerFleet.remove(id);
                    System.out.println("Took back the " + SHIP_NAMES[id] + ".");
                    log.add("Player took back the " + SHIP_NAMES[id]);
                    continue;
                }
                // the big ships are the ones worth thinking about; the small ones can go anywhere
                if (line.equalsIgnoreCase("auto")) {
                    playerFleet.placeRestRandom(rng, id);
                    System.out.println("The other " + (SHIP_NAMES.length - id) + " ship(s) placed automatically.");
                    log.add("Player placed the rest automatically, from the " + SHIP_NAMES[id]);
                    return;
                }
                // "A1 H" in one line saves a question; the direction is the last word
                String[] parts = line.split("\s+");
                Boolean direction = parts.length > 1 ? CoordParser.parseDirection(parts[parts.length - 1]) : null;
                String coord = direction == null ? String.join("", parts)
                                                 : String.join("", java.util.Arrays.copyOf(parts, parts.length - 1));
                int[] rc = CoordParser.parse(coord);
                if (rc == null) { System.out.println("Invalid coordinate."); continue; }

                if (direction == null) {
                    System.out.print("Direction (H=horizontal / V=vertical): ");
                    direction = CoordParser.parseDirection(sc.nextLine());
                    if (direction == null) { System.out.println("Invalid direction."); continue; }
                }

                boolean horiz = direction;
                if (!playerFleet.canPlace(rc[0], rc[1], SHIP_SIZES[id], horiz)) {
                    System.out.println("It doesn't fit or overlaps another ship. Try again.");
                    continue;
                }
                playerFleet.place(id, rc[0], rc[1], horiz);
                log.add("Player placed " + SHIP_NAMES[id] + " at " + CoordParser.format(rc[0], rc[1]));
                placed = true;
            }
            id++;
        }
    }

    private void playLoop() {
        boolean playerTurn = true;
        int salvoSize = shotsPerTurn(playerFleet), fired = 0;
        // the boards are shown once per round, before the player's shot. An invalid
        // coordinate or opening the log doesn't print everything again
        boolean showBoards = true;

        while (true) {
            if (gaveUp) {
                System.out.println("\n*** You gave up. ***");
                System.out.println(closeLine(cpuFleet));
                System.out.println();
                BoardPrinter.printSingle("WHERE THE ENEMY SHIPS WERE", cpuBoard, true);
                log.add("End: player gave up");
                break;
            }
            if (cpuFleet.allSunk()) {
                printStatus();
                System.out.println("\n*** VICTORY! You sank the whole enemy fleet. ***");
                log.add("End: player wins");
                break;
            }
            if (playerFleet.allSunk()) {
                printStatus();
                System.out.println("\n*** DEFEAT. Your fleet was sunk. ***");
                System.out.println(closeLine(cpuFleet));
                // after losing you want to know where they were hiding
                System.out.println();
                BoardPrinter.printSingle("WHERE THE ENEMY SHIPS WERE", cpuBoard, true);
                log.add("End: CPU wins");
                break;
            }

            if (playerTurn) {
                if (showBoards) printStatus();
                boolean used = doPlayerTurn(fired + 1, salvoSize);
                if (used) fired++;
                playerTurn = fired < salvoSize; // turn used up, switch
                showBoards = false;
            } else {
                // counted now: the ships the player just sank don't shoot back
                doCpuTurn(shotsPerTurn(cpuFleet));
                playerTurn = true;
                salvoSize = shotsPerTurn(playerFleet);
                fired = 0;
                showBoards = true;
            }
        }
    }

    private int shotsPerTurn(Fleet fleet) {
        return salvo ? fleet.shipsAlive() : 1;
    }

    private void printStatus() {
        System.out.println();
        BoardPrinter.printSideBySide(playerBoard, playerShotsBoard);
        System.out.printf("Ships left: you %d | CPU %d%n",
                playerFleet.shipsAlive(), cpuFleet.shipsAlive());
        if (!cpuFleet.allSunk()) System.out.println("Still afloat: " + cpuFleet.aliveShips());
    }

    /**
     * Handles one shot of the player's turn.
     *
     * @param shot which shot of the turn this is, from 1
     * @param of   how many shots the turn has (always 1 outside salvo)
     * @return {@code true} if a shot was fired,
     *         {@code false} if the player picked another action (log, board)
     */
    private boolean doPlayerTurn(int shot, int of) {
        System.out.println(salvo ? "\n--- Your turn: shot " + shot + " of " + of + " ---" : "\n--- Your turn ---");
        System.out.println("Type the coordinate to shoot (e.g. B7), or: 2/log) Show log   3/board) Show your board   4/hint) Best cell   quit) Give up");
        if (lastHit != null) System.out.println("Or up, down, left, right: the next cell that way from your hit at "
                + CoordParser.format(lastHit[0], lastHit[1]));
        System.out.print("> ");
        String opt = sc.nextLine().trim();
        // the words work too, nobody remembers which number was the log
        String word = opt.toLowerCase(Locale.ROOT);

        if ("2".equals(opt) || "log".equals(word))   { log.printTail(10);                                         return false; }
        if ("3".equals(opt) || "board".equals(word)) { BoardPrinter.printSingle("YOUR BOARD", playerBoard, true); return false; }
        if ("4".equals(opt) || "hint".equals(word)) {
            int[] cell = advisor.suggest();
            hints++;
            System.out.println("Hint: try " + CoordParser.format(cell[0], cell[1])
                    + " (the cell the ships still afloat can cover in the most ways)");
            return false;
        }
        if ("quit".equals(word) || "q".equals(word)) {
            // asks first: a stray q while typing a coordinate shouldn't end the match
            System.out.print("Give up this match? (y/N): ");
            String sure = sc.nextLine().trim().toLowerCase(Locale.ROOT);
            gaveUp = sure.equals("y") || sure.equals("yes");
            return false;
        }

        // you can shoot by typing the coordinate right away; the "1" from the old menu still works
        int[] step = CoordParser.parseStep(opt);
        if (step != null && lastHit == null) {
            System.out.println("No ship to follow yet, hit one first."); return false;
        }
        int[] rc = step == null ? CoordParser.parse(opt) : nextCell(playerShotsBoard, lastHit, step);
        if (step != null && rc == null) {
            System.out.println("Nothing left to shoot that way."); return false;
        }
        if (rc == null && "1".equals(opt)) {
            System.out.print("Coordinate to shoot (e.g. B7): ");
            rc = CoordParser.parse(sc.nextLine());
        }
        if (rc == null) { System.out.println("Invalid coordinate."); return false; }

        if (playerShotsBoard.get(rc[0], rc[1]) != Board.Cell.EMPTY) {
            System.out.println("You already shot there."); return false;
        }

        ShotResult result = cpuFleet.receiveShot(rc[0], rc[1]);
        advisor.registerResult(rc[0], rc[1], result);
        playerShotsBoard.set(rc[0], rc[1],
                result == ShotResult.MISS ? Board.Cell.MISS : Board.Cell.HIT);
        playerShots++;
        if (result != ShotResult.MISS) {
            playerHits++;
            playerBestStreak = Math.max(playerBestStreak, ++playerStreak);
        } else {
            playerStreak = 0;
        }

        String ship = cpuFleet.shipNameAt(rc[0], rc[1]);
        // a miss keeps the last hit: the ship is still there, just not on that side
        if (result == ShotResult.HIT) lastHit = rc;
        if (result == ShotResult.SUNK) lastHit = null;
        if (result == ShotResult.SUNK) playerSunk.add(ship + " (shot " + playerShots + ")");
        String msg = formatResult(result, ship);
        System.out.println(msg + " at " + CoordParser.format(rc[0], rc[1]));
        log.add("Player: " + msg + " at " + CoordParser.format(rc[0], rc[1]));
        return true;
    }

    /**
     * Walks from a hit in one direction, over the hits already there, to the first cell not
     * shot yet. {@code null} when it runs into a miss or the edge: the ship doesn't go on there.
     */
    static int[] nextCell(Board shots, int[] from, int[] step) {
        int r = from[0], c = from[1];
        while (shots.inBounds(r, c) && shots.get(r, c) == Board.Cell.HIT) {
            r += step[0];
            c += step[1];
        }
        return shots.inBounds(r, c) && shots.get(r, c) == Board.Cell.EMPTY ? new int[]{r, c} : null;
    }

    private void doCpuTurn(int shots) {
        System.out.println(salvo ? "\n--- CPU turn: " + shots + (shots == 1 ? " shot ---" : " shots ---") : "\n--- CPU turn ---");
        for (int i = 0; i < shots && !playerFleet.allSunk(); i++) cpuShot();
    }

    private void cpuShot() {
        int[] target = cpuStrategy.chooseTarget();
        if (target == null) return;

        ShotResult result = playerFleet.receiveShot(target[0], target[1]);
        cpuStrategy.registerResult(target[0], target[1], result);
        cpuShots++;
        if (result != ShotResult.MISS) {
            cpuHits++;
            cpuBestStreak = Math.max(cpuBestStreak, ++cpuStreak);
        } else {
            cpuStreak = 0;
        }

        String ship = playerFleet.shipNameAt(target[0], target[1]);
        if (result == ShotResult.SUNK) cpuSunk.add(ship + " (shot " + cpuShots + ")");
        String msg = formatResult(result, ship);
        System.out.println("CPU: " + msg + " at " + CoordParser.format(target[0], target[1]));
        log.add("CPU: " + msg + " at " + CoordParser.format(target[0], target[1]));
    }

    private void askShowLog() {
        System.out.print("\nShow the full log? (y/N): ");
        String s = sc.nextLine().trim().toLowerCase(Locale.ROOT);
        if (s.equals("y") || s.equals("yes")) log.printAll();
    }

    private static String formatResult(ShotResult r, String shipName) {
        return switch (r) {
            case MISS -> "MISS";
            case HIT  -> "HIT";
            case SUNK -> "SUNK: " + shipName;
        };
    }

    private void printStats() {
        System.out.println("\n--- Match stats ---");
        System.out.printf("You:  %d shots, %d hits (%s), best streak %d%n",
                playerShots, playerHits, percent(playerHits, playerShots), playerBestStreak);
        System.out.printf("CPU:  %d shots, %d hits (%s), best streak %d%n",
                cpuShots, cpuHits, percent(cpuHits, cpuShots), cpuBestStreak);
        if (!playerSunk.isEmpty()) System.out.println("You sank: " + String.join(", ", playerSunk));
        if (!cpuSunk.isEmpty())    System.out.println("CPU sank: " + String.join(", ", cpuSunk));
        if (hints > 0) System.out.println("Hints used: " + hints);
        if (cpuFleet.allSunk()) System.out.println(parLine(playerShots, hardCpuShots));
    }

    /** Lets the hard CPU play a fleet to the end, always with the same seed, and counts its shots. */
    static int shotsToSink(Fleet fleet) {
        ProbabilityStrategy hard = new ProbabilityStrategy(new Random(0));
        int shots = 0;
        while (!fleet.allSunk()) {
            int[] t = hard.chooseTarget();
            hard.registerResult(t[0], t[1], fleet.receiveShot(t[0], t[1]));
            shots++;
        }
        return shots;
    }

    /** After a loss: how many hits were still missing, and on which ships. */
    static String closeLine(Fleet enemy) {
        int left = enemy.cellsLeft();
        return "You were " + left + (left == 1 ? " hit" : " hits") + " away from winning: " + enemy.leftToSink();
    }

    /** After a win: the shots compared with what the hard CPU needed on the very same board. */
    static String parLine(int yours, int hard) {
        String base = "The hard CPU needed " + hard + " shots on this board";
        if (yours < hard) return base + ". You beat it by " + (hard - yours) + ".";
        if (yours == hard) return base + ", same as you.";
        return base + ", " + (yours - hard) + " fewer than you.";
    }

    private static String percent(int part, int total) {
        return total == 0 ? "-" : String.format("%.0f%%", 100.0 * part / total);
    }

    private static Ship[] buildShips() {
        Ship[] arr = new Ship[SHIP_NAMES.length];
        for (int i = 0; i < arr.length; i++) arr[i] = new Ship(SHIP_NAMES[i], SHIP_SIZES[i]);
        return arr;
    }
}
