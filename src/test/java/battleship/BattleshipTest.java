package battleship;

import battleship.engine.CoordParser;
import battleship.model.*;

// tests without a framework: compile the src folder and run this class
public class BattleshipTest {

    private static int passed = 0;
    private static int failed = 0;

    public static void main(String[] args) {
        testCoordParserValid();
        testCoordParserInvalid();
        testCoordFormat();
        testDirection();
        testShipHit();
        testShipSunk();
        testBoardSetGet();
        testFleetCanPlace();
        testFleetReceiveShot();
        testFleetAllSunk();
        testFleetSunkShipName();
        testFleetAliveShips();
        testFleetRejectsRepeatedShot();
        testFleetRandomPlacementIsValid();
        testCpuNeverRepeatsAndWins();
        testCpuFollowsTheLineOfItsHits();
        testEasyCpuShootsEveryCellOnce();
        testHardCpu();
        testGivingUp();
        testHint();
        testBestWinOfTheSession();
        testHardCpuOnTheSameBoard();
        testHowCloseALossWas();
        testAutoPlacesTheRest();
        testStatsSayWhenEachShipSank();
        testUndoPlacement();
        testShootingNextToAHit();
        testSalvo();

        System.out.printf("%nResult: %d passed, %d failed.%n", passed, failed);
        if (failed > 0) System.exit(1);
    }

    static void testCoordParserValid() {
        assertArrayEquals("parse A1",  new int[]{0, 0},  CoordParser.parse("A1"));
        assertArrayEquals("parse J10", new int[]{9, 9},  CoordParser.parse("J10"));
        assertArrayEquals("parse a1 (lower)", new int[]{0, 0}, CoordParser.parse("a1"));
        assertArrayEquals("parse E5",  new int[]{4, 4},  CoordParser.parse("E5"));
        assertArrayEquals("parse 7b (number first)", new int[]{6, 1}, CoordParser.parse("7b"));
        assertArrayEquals("parse 10J (number first)", new int[]{9, 9}, CoordParser.parse("10J"));
    }

    static void testCoordParserInvalid() {
        assertNull("null input",   CoordParser.parse(null));
        assertNull("empty string", CoordParser.parse(""));
        assertNull("K1 out of col", CoordParser.parse("K1"));
        assertNull("A0 out of row", CoordParser.parse("A0"));
        assertNull("A11 out of row", CoordParser.parse("A11"));
        assertNull("letters only",  CoordParser.parse("AB"));
        assertNull("A+1 sign",      CoordParser.parse("A+1"));
        assertNull("digits only",   CoordParser.parse("12"));
        assertNull("1A1 mixed",     CoordParser.parse("1A1"));
    }

    static void testDirection() {
        assertEquals("h", Boolean.TRUE, CoordParser.parseDirection(" h "));
        assertEquals("Vertical", Boolean.FALSE, CoordParser.parseDirection("Vertical"));
        assertNull("diagonal", CoordParser.parseDirection("d"));
        assertNull("null direction", CoordParser.parseDirection(null));
    }

    static void testCoordFormat() {
        assertEquals("format 0,0", "A1",  CoordParser.format(0, 0));
        assertEquals("format 9,9", "J10", CoordParser.format(9, 9));
    }

    static void testShipHit() {
        Ship s = new Ship("Test", 3);
        s.hit();
        assertEquals("hp after 1 hit", 2, s.getHp());
        assertFalse("not sunk after 1 hit", s.isSunk());
    }

    static void testShipSunk() {
        Ship s = new Ship("Test", 2);
        s.hit(); s.hit();
        assertTrue("sunk after 2 hits", s.isSunk());
        // HP shouldn't go below 0
        s.hit();
        assertEquals("hp >= 0 after extra hit", 0, s.getHp());
    }

    static void testBoardSetGet() {
        Board b = new Board();
        assertEquals("initial cell is EMPTY", Board.Cell.EMPTY, b.get(0, 0));
        b.set(0, 0, Board.Cell.SHIP);
        assertEquals("cell is SHIP after set", Board.Cell.SHIP, b.get(0, 0));
    }

    static void testFleetCanPlace() {
        Board b = new Board();
        Ship[] ships = {new Ship("T", 3)};
        Fleet f = new Fleet(b, ships);

        assertTrue("can place horizontal",  f.canPlace(0, 0, 3, true));
        assertFalse("cannot place out of bounds", f.canPlace(0, 8, 3, true));
    }

    static void testFleetReceiveShot() {
        Board b = new Board();
        Ship[] ships = {new Ship("Destroyer", 2)};
        Fleet f = new Fleet(b, ships);
        f.place(0, 0, 0, true); // takes (0,0) and (0,1)

        ShotResult miss = f.receiveShot(5, 5);
        assertEquals("shot at empty = MISS", ShotResult.MISS, miss);

        ShotResult hit = f.receiveShot(0, 0);
        assertEquals("shot at ship = HIT", ShotResult.HIT, hit);
    }

    static void testFleetAllSunk() {
        Board b = new Board();
        Ship[] ships = {new Ship("Tiny", 1)};
        Fleet f = new Fleet(b, ships);
        f.place(0, 0, 0, true);

        assertFalse("not all sunk yet", f.allSunk());
        f.receiveShot(0, 0);
        assertTrue("all sunk after last shot", f.allSunk());
    }

    static void testFleetSunkShipName() {
        Board b = new Board();
        Ship[] ships = {new Ship("Destroyer", 2), new Ship("Submarine", 1)};
        Fleet f = new Fleet(b, ships);
        f.place(0, 0, 0, true);  // Destroyer at (0,0) and (0,1)
        f.place(1, 5, 5, true);  // Submarine at (5,5)

        assertEquals("first hit = HIT", ShotResult.HIT, f.receiveShot(0, 0));
        assertEquals("second hit = SUNK", ShotResult.SUNK, f.receiveShot(0, 1));
        assertEquals("sunk ship name", "Destroyer", f.shipNameAt(0, 1));
        assertEquals("other ship SUNK", ShotResult.SUNK, f.receiveShot(5, 5));
        assertEquals("first name preserved", "Destroyer", f.shipNameAt(0, 0));
        assertEquals("second name", "Submarine", f.shipNameAt(5, 5));
        assertNull("no ship at empty cell", f.shipNameAt(9, 9));
    }

    static void testFleetAliveShips() {
        Board b = new Board();
        Fleet f = new Fleet(b, new Ship[]{new Ship("Destroyer", 2), new Ship("Submarine", 1)});
        f.place(0, 0, 0, true);
        f.place(1, 5, 5, true);

        assertEquals("all afloat", "Destroyer (2), Submarine (1)", f.aliveShips());
        f.receiveShot(5, 5);
        assertEquals("sunk one leaves the list", "Destroyer (2)", f.aliveShips());
    }

    static void testFleetRejectsRepeatedShot() {
        Board b = new Board();
        Fleet f = new Fleet(b, new Ship[]{new Ship("Destroyer", 2)});
        f.place(0, 0, 0, true);
        f.receiveShot(0, 0);

        boolean threw = false;
        try { f.receiveShot(0, 0); } catch (IllegalStateException e) { threw = true; }
        assertTrue("repeated shot throws", threw);
        assertEquals("cell stays HIT", Board.Cell.HIT, b.get(0, 0));
    }

    static void testFleetRandomPlacementIsValid() {
        for (long seed = 0; seed < 50; seed++) {
            Board b = new Board();
            Fleet f = new Fleet(b, classicShips());
            f.placeAllRandom(new java.util.Random(seed));
            int cells = 0;
            for (int r = 0; r < Board.SIZE; r++)
                for (int c = 0; c < Board.SIZE; c++)
                    if (b.get(r, c) == Board.Cell.SHIP) cells++;
            if (cells != 17) {
                assertEquals("17 ship cells for seed " + seed, 17, cells);
                return;
            }
        }
        assertTrue("random placement always has 17 ship cells", true);
    }

    static void testCpuNeverRepeatsAndWins() {
        // plays whole matches: the CPU has to sink everything without repeating a cell
        for (long seed = 0; seed < 30; seed++) {
            java.util.Random rng = new java.util.Random(seed);
            Fleet f = new Fleet(new Board(), classicShips());
            f.placeAllRandom(rng);
            battleship.cpu.HuntTargetStrategy cpu = new battleship.cpu.HuntTargetStrategy(rng);

            boolean[][] seen = new boolean[Board.SIZE][Board.SIZE];
            int shots = 0;
            while (!f.allSunk()) {
                int[] t = cpu.chooseTarget();
                if (t == null || seen[t[0]][t[1]]) {
                    assertTrue("CPU repeated or gave up (seed " + seed + ")", false);
                    return;
                }
                seen[t[0]][t[1]] = true;
                cpu.registerResult(t[0], t[1], f.receiveShot(t[0], t[1]));
                shots++;
            }
            if (shots > 100) {
                assertTrue("CPU took more than 100 shots (seed " + seed + ")", false);
                return;
            }
        }
        assertTrue("CPU wins 30 games without repeating", true);
    }

    static void testCpuFollowsTheLineOfItsHits() {
        // over 300 matches the normal CPU needs fewer shots than it did when it tried the
        // four sides of every hit (about 67 on average then)
        long total = 0;
        for (long seed = 500; seed < 800; seed++) {
            java.util.Random rng = new java.util.Random(seed);
            Fleet f = new Fleet(new Board(), classicShips());
            f.placeAllRandom(rng);
            battleship.cpu.HuntTargetStrategy cpu = new battleship.cpu.HuntTargetStrategy(rng);
            while (!f.allSunk()) {
                int[] t = cpu.chooseTarget();
                cpu.registerResult(t[0], t[1], f.receiveShot(t[0], t[1]));
                total++;
            }
        }
        assertTrue("normal CPU averages under 64 shots (" + total / 300.0 + ")", total / 300.0 < 64);
    }

    static void testHardCpu() {
        // the same 300 matches as the normal CPU above; it has to win them all without
        // repeating a cell, and take clearly fewer shots
        long total = 0;
        for (long seed = 500; seed < 800; seed++) {
            java.util.Random rng = new java.util.Random(seed);
            Fleet f = new Fleet(new Board(), classicShips());
            f.placeAllRandom(rng);
            battleship.cpu.ProbabilityStrategy cpu = new battleship.cpu.ProbabilityStrategy(rng);
            boolean[][] seen = new boolean[Board.SIZE][Board.SIZE];
            while (!f.allSunk()) {
                int[] t = cpu.chooseTarget();
                if (t == null || seen[t[0]][t[1]]) {
                    assertTrue("hard CPU repeated or gave up (seed " + seed + ")", false);
                    return;
                }
                seen[t[0]][t[1]] = true;
                cpu.registerResult(t[0], t[1], f.receiveShot(t[0], t[1]));
                total++;
            }
        }
        assertTrue("hard CPU averages under 52 shots (" + total / 300.0 + ")", total / 300.0 < 52);
    }

    static void testEasyCpuShootsEveryCellOnce() {
        battleship.cpu.RandomStrategy cpu = new battleship.cpu.RandomStrategy(new java.util.Random(7));
        boolean[][] seen = new boolean[Board.SIZE][Board.SIZE];
        for (int i = 0; i < Board.SIZE * Board.SIZE; i++) {
            int[] t = cpu.chooseTarget();
            if (t == null || seen[t[0]][t[1]]) {
                assertTrue("easy CPU repeated or stopped early at shot " + (i + 1), false);
                return;
            }
            seen[t[0]][t[1]] = true;
        }
        assertNull("easy CPU has nothing left after 100 shots", cpu.chooseTarget());
    }

    private static Ship[] classicShips() {
        return new Ship[]{
            new Ship("Carrier", 5), new Ship("Battleship", 4),
            new Ship("Cruiser", 3), new Ship("Submarine", 3), new Ship("Destroyer", 2)
        };
    }

    static void testHowCloseALossWas() {
        Fleet f = new Fleet(new Board(), new Ship[]{new Ship("Destroyer", 2), new Ship("Submarine", 3), new Ship("Patrol", 1)});
        f.place(0, 0, 0, true);
        f.place(1, 5, 5, true);
        f.place(2, 9, 9, true);
        assertEquals("nothing hit yet", 6, f.cellsLeft());
        f.receiveShot(5, 5);
        f.receiveShot(5, 6);
        f.receiveShot(9, 9);
        assertEquals("cells left", 3, f.cellsLeft());
        assertEquals("sunk ships leave the list", "Destroyer (2 of 2 left), Submarine (1 of 3 left)", f.leftToSink());
        assertEquals("the line", "You were 3 hits away from winning: Destroyer (2 of 2 left), Submarine (1 of 3 left)",
                Game.closeLine(f));
        f.receiveShot(0, 0);
        f.receiveShot(0, 1);
        assertEquals("one hit", "You were 1 hit away from winning: Submarine (1 of 3 left)", Game.closeLine(f));
    }

    static void testBestWinOfTheSession() {
        assertEquals("first win", "Won in 60 shots.", Main.bestLine(null, 60));
        assertEquals("better", "Won in 52 shots, a new best (it was 60).", Main.bestLine(60, 52));
        assertEquals("worse", "Won in 70 shots. Best this session: 52.", Main.bestLine(52, 70));
    }

    static void testHardCpuOnTheSameBoard() {
        Fleet real = new Fleet(new Board(), classicShips());
        real.placeAllRandom(new java.util.Random(42));
        Fleet copy = real.freshCopy();
        int shots = Game.shotsToSink(copy);
        assertTrue("the copy gets sunk", copy.allSunk());
        assertTrue("the real fleet is untouched", real.shipsAlive() == 5);
        assertTrue("17 to 100 shots (" + shots + ")", shots >= 17 && shots <= 100);
        assertEquals("same board, same count", shots, Game.shotsToSink(real.freshCopy()));
        boolean sameCells = true;
        for (int r = 0; r < Board.SIZE; r++)
            for (int col = 0; col < Board.SIZE; col++)
                sameCells &= java.util.Objects.equals(real.shipNameAt(r, col), copy.shipNameAt(r, col));
        assertTrue("every ship in the same cells", sameCells);
        assertEquals("beat it", "The hard CPU needed 48 shots on this board. You beat it by 6.", Game.parLine(42, 48));
        assertEquals("tie", "The hard CPU needed 48 shots on this board, same as you.", Game.parLine(48, 48));
        assertEquals("behind", "The hard CPU needed 48 shots on this board, 12 fewer than you.", Game.parLine(60, 48));
    }

    static void testHint() {
        battleship.cpu.ProbabilityStrategy advisor = new battleship.cpu.ProbabilityStrategy(new java.util.Random(1));
        int[] first = advisor.suggest();
        assertArrayEquals("same board, same hint", first, advisor.suggest());
        // after a hit, the hint is one of the cells right next to it
        advisor.registerResult(4, 4, battleship.model.ShotResult.HIT);
        int[] next = advisor.suggest();
        assertEquals("hint next to the hit", 1, Math.abs(next[0] - 4) + Math.abs(next[1] - 4));

        // in a match: asking doesn't use the turn, and the stats say how many were asked
        String typed = "\nhint\n4\nquit\ny\n\n";
        java.io.PrintStream before = System.out;
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        try {
            System.setOut(new java.io.PrintStream(out, true, java.nio.charset.StandardCharsets.UTF_8));
            java.util.Random rng = new java.util.Random(7);
            new Game(new java.util.Scanner(typed), rng, new battleship.cpu.HuntTargetStrategy(rng)).run();
        } finally {
            System.setOut(before);
        }
        String text = out.toString(java.nio.charset.StandardCharsets.UTF_8);
        assertEquals("hint shown twice", 2, text.split("Hint: try ", -1).length - 1);
        assertEquals("no shot fired", true, text.contains("You:  0 shots"));
        assertEquals("counted", true, text.contains("Hints used: 2"));
    }

    static void testGivingUp() {
        // random fleet, "quit" but then no, "quit" and yes, no to the log
        String typed = "\nquit\nn\nquit\ny\n\n";
        java.io.PrintStream before = System.out;
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        boolean won;
        try {
            System.setOut(new java.io.PrintStream(out, true, java.nio.charset.StandardCharsets.UTF_8));
            java.util.Random rng = new java.util.Random(7);
            won = new Game(new java.util.Scanner(typed), rng, new battleship.cpu.HuntTargetStrategy(rng)).run();
        } finally {
            System.setOut(before);
        }
        String text = out.toString(java.nio.charset.StandardCharsets.UTF_8);
        assertEquals("giving up is a loss", false, won);
        assertEquals("says so", true, text.contains("You gave up."));
        assertEquals("shows where the enemy was", true, text.contains("WHERE THE ENEMY SHIPS WERE"));
        // the first quit was answered with no, so the confirmation shows up twice and no shot was fired
        assertEquals("asks every time", 2, text.split("Give up this match", -1).length - 1);
        assertEquals("no shot fired", true, text.contains("You:  0 shots"));
    }

    static void testAutoPlacesTheRest() {
        // the carrier by hand at A1 going right, then "auto" for the other four
        Fleet f = new Fleet(new Board(), classicShips());
        f.place(0, 0, 0, true);
        f.placeRestRandom(new java.util.Random(3), 1);
        int ships = 0;
        for (int r = 0; r < Board.SIZE; r++)
            for (int c = 0; c < Board.SIZE; c++)
                if (f.shipNameAt(r, c) != null) ships++;
        assertEquals("every ship on the board", 17, ships);
        for (int c = 0; c < 5; c++) assertEquals("carrier stayed at A" + (c + 1), "Carrier", f.shipNameAt(0, c));

        // and through the game: yes to placing by hand, the carrier, auto at the battleship, then give up
        String typed = "y\nA1 H\nAUTO\nquit\ny\n\n";
        java.io.PrintStream before = System.out;
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        try {
            System.setOut(new java.io.PrintStream(out, true, java.nio.charset.StandardCharsets.UTF_8));
            java.util.Random rng = new java.util.Random(7);
            new Game(new java.util.Scanner(typed), rng, new battleship.cpu.HuntTargetStrategy(rng)).run();
        } finally {
            System.setOut(before);
        }
        String text = out.toString(java.nio.charset.StandardCharsets.UTF_8);
        assertEquals("says how many", true, text.contains("The other 4 ship(s) placed automatically."));
        assertEquals("no question after auto", 2, text.split("Placing: ", -1).length - 1);
        assertEquals("the match went on", true, text.contains("You gave up."));
    }

    static void testStatsSayWhenEachShipSank() {
        // shoots every cell in order, against a CPU that does the same from the other corner
        StringBuilder typed = new StringBuilder("\n");
        for (int r = 0; r < Board.SIZE; r++)
            for (int c = 0; c < Board.SIZE; c++) typed.append(CoordParser.format(r, c)).append('\n');
        battleship.cpu.CpuStrategy backwards = new battleship.cpu.CpuStrategy() {
            private int next = Board.SIZE * Board.SIZE;
            public int[] chooseTarget() { next--; return new int[]{next / Board.SIZE, next % Board.SIZE}; }
            public void registerResult(int row, int col, ShotResult result) { }
        };
        java.io.PrintStream before = System.out;
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        try {
            System.setOut(new java.io.PrintStream(out, true, java.nio.charset.StandardCharsets.UTF_8));
            new Game(new java.util.Scanner(typed + "\n\n"), new java.util.Random(7), backwards).run();
        } finally {
            System.setOut(before);
        }
        String text = out.toString(java.nio.charset.StandardCharsets.UTF_8);
        checkSunkLine("you", text, "You sank: ", "> SUNK: ", "You:  ");
        checkSunkLine("cpu", text, "CPU sank: ", "\nCPU: SUNK: ", "CPU:  ");
    }

    /** The line lists as many ships as were announced, in order, none after the last shot. */
    private static void checkSunkLine(String who, String text, String line, String announced, String stats) {
        text = text.replace("\r", "");
        String[] news = text.split(announced, -1);
        int at = text.indexOf(line);
        assertTrue(who + ": the line is there", at >= 0);
        String[] listed = text.substring(at + line.length(), text.indexOf('\n', at)).split(", ");
        assertEquals(who + ": every ship announced", news.length - 1, listed.length);
        int total = Integer.parseInt(text.substring(text.lastIndexOf(stats) + stats.length()).split(" ")[0]);
        int last = 0;
        for (int i = 0; i < listed.length; i++) {
            String name = news[i + 1].substring(0, news[i + 1].indexOf(" at "));
            assertTrue(who + ": " + listed[i], listed[i].startsWith(name + " (shot "));
            int shot = Integer.parseInt(listed[i].replaceAll("\\D", ""));
            assertTrue(who + ": later than the one before", shot > last && shot <= total);
            last = shot;
        }
    }

    static void testShootingNextToAHit() {
        assertArrayEquals("up is a row less", new int[]{-1, 0}, CoordParser.parseStep(" UP "));
        assertNull("sideways", CoordParser.parseStep("sideways"));

        Board shots = new Board();
        shots.set(4, 4, Board.Cell.HIT);
        shots.set(4, 5, Board.Cell.HIT);
        shots.set(3, 4, Board.Cell.MISS);
        int[] hit = {4, 4};
        assertArrayEquals("right skips the hit", new int[]{4, 6}, Game.nextCell(shots, hit, new int[]{0, 1}));
        assertArrayEquals("left", new int[]{4, 3}, Game.nextCell(shots, hit, new int[]{0, -1}));
        assertNull("a miss above", Game.nextCell(shots, hit, new int[]{-1, 0}));
        shots.set(0, 0, Board.Cell.HIT);
        assertNull("the edge", Game.nextCell(shots, new int[]{0, 0}, new int[]{0, -1}));

        // the same seed places the same ships, so the test knows where the enemy carrier is
        java.util.Random same = new java.util.Random(7);
        new Fleet(new Board(), classicShips()).placeAllRandom(same);
        Fleet enemy = new Fleet(new Board(), classicShips());
        enemy.placeAllRandom(same);
        int row = -1, col = -1;
        for (int r = 9; r >= 0; r--)
            for (int c = 9; c >= 0; c--)
                if ("Carrier".equals(enemy.shipNameAt(r, c))) { row = r; col = c; }
        boolean across = col < 9 && "Carrier".equals(enemy.shipNameAt(row, col + 1));
        String way = across ? "right" : "down";

        // before any hit there's nothing to follow; then one coordinate and four words sink it
        String typed = "n\n" + way + "\n" + CoordParser.format(row, col) + "\n" + (way + "\n").repeat(4)
                + way + "\nquit\ny\n\n";
        java.io.PrintStream before = System.out;
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        try {
            System.setOut(new java.io.PrintStream(out, true, java.nio.charset.StandardCharsets.UTF_8));
            java.util.Random rng = new java.util.Random(7);
            new Game(new java.util.Scanner(typed), rng, new battleship.cpu.HuntTargetStrategy(rng)).run();
        } finally {
            System.setOut(before);
        }
        String text = out.toString(java.nio.charset.StandardCharsets.UTF_8);
        assertTrue("carrier sunk in five shots", text.contains("You sank: Carrier (shot 5)"));
        assertTrue("says from where", text.contains("from your hit at " + CoordParser.format(row, col)));
        // once before the first hit and once after the ship went down
        assertEquals("nothing to follow", 2, text.split("No ship to follow yet", -1).length - 1);
    }

    static void testSalvo() {
        // the same seed places the same ships, so the test knows where the destroyer is
        java.util.Random same = new java.util.Random(7);
        new Fleet(new Board(), classicShips()).placeAllRandom(same);
        Fleet enemy = new Fleet(new Board(), classicShips());
        enemy.placeAllRandom(same);
        java.util.List<String> destroyer = new java.util.ArrayList<>(), water = new java.util.ArrayList<>();
        for (int r = 0; r < Board.SIZE; r++)
            for (int c = 0; c < Board.SIZE; c++) {
                String ship = enemy.shipNameAt(r, c);
                if ("Destroyer".equals(ship)) destroyer.add(CoordParser.format(r, c));
                else if (ship == null) water.add(CoordParser.format(r, c));
            }

        // two shots sink the destroyer, a repeated cell and a hint don't use up a shot, three
        // more finish the turn, and the CPU answers with the four ships it has left
        String typed = "n\n" + String.join("\n", destroyer) + "\n" + destroyer.get(0) + "\nhint\n"
                + String.join("\n", water.subList(0, 3)) + "\nquit\ny\n\n";
        java.io.PrintStream before = System.out;
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        try {
            System.setOut(new java.io.PrintStream(out, true, java.nio.charset.StandardCharsets.UTF_8));
            java.util.Random rng = new java.util.Random(7);
            new Game(new java.util.Scanner(typed), rng, new battleship.cpu.HuntTargetStrategy(rng), true).run();
        } finally {
            System.setOut(before);
        }
        String text = out.toString(java.nio.charset.StandardCharsets.UTF_8);
        assertTrue("five ships, five shots", text.contains("Your turn: shot 1 of 5"));
        assertEquals("still the third shot after a repeat and a hint", 3, text.split("shot 3 of 5", -1).length - 1);
        assertTrue("the sunk ship doesn't shoot back", text.contains("CPU turn: 4 shots"));
        assertTrue("both sides counted", text.contains("You:  5 shots, 2 hits") && text.contains("CPU:  4 shots"));
        assertEquals("one CPU turn", 1, text.split("CPU turn", -1).length - 1);
    }

    static void testUndoPlacement() {
        Fleet f = new Fleet(new Board(), classicShips());
        f.place(0, 0, 0, true);
        f.place(1, 1, 0, true);
        f.remove(1);
        assertNull("battleship gone", f.shipNameAt(1, 0));
        assertEquals("carrier stays", "Carrier", f.shipNameAt(0, 4));
        assertTrue("row free again", f.canPlace(1, 0, 4, true));

        // undo before anything is placed, carrier on row 1, battleship on row 2, undo, battleship
        // going down from A3, auto, give up
        String typed = "y\nundo\nA1 H\nA2 H\nundo\nA3 V\nauto\nquit\ny\n\n";
        java.io.PrintStream before = System.out;
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        try {
            System.setOut(new java.io.PrintStream(out, true, java.nio.charset.StandardCharsets.UTF_8));
            java.util.Random rng = new java.util.Random(7);
            new Game(new java.util.Scanner(typed), rng, new battleship.cpu.HuntTargetStrategy(rng)).run();
        } finally {
            System.setOut(before);
        }
        String text = out.toString(java.nio.charset.StandardCharsets.UTF_8);
        assertTrue("nothing to undo at first", text.contains("No ship placed yet."));
        assertTrue("says which one", text.contains("Took back the Battleship."));
        assertTrue("offers it", text.contains("undo takes back the Carrier"));
        // the cruiser is the one left to auto, so the battleship went in the second time
        assertTrue("then the rest", text.contains("The other 3 ship(s) placed automatically."));
        assertTrue("the match went on", text.contains("You gave up."));
    }

    static void assertEquals(String label, Object expected, Object actual) {
        if (expected.equals(actual)) {
            System.out.printf("  PASS  %s%n", label);
            passed++;
        } else {
            System.out.printf("  FAIL  %s: expected <%s> but was <%s>%n", label, expected, actual);
            failed++;
        }
    }

    static void assertEquals(String label, int expected, int actual) {
        assertEquals(label, (Integer) expected, (Integer) actual);
    }

    static void assertTrue(String label, boolean cond) {
        assertEquals(label, true, cond);
    }

    static void assertFalse(String label, boolean cond) {
        assertEquals(label, false, cond);
    }

    static void assertNull(String label, Object obj) {
        if (obj == null) {
            System.out.printf("  PASS  %s%n", label);
            passed++;
        } else {
            System.out.printf("  FAIL  %s: expected null but was <%s>%n", label, obj);
            failed++;
        }
    }

    static void assertArrayEquals(String label, int[] expected, int[] actual) {
        if (actual != null && actual.length == expected.length
                && actual[0] == expected[0] && actual[1] == expected[1]) {
            System.out.printf("  PASS  %s%n", label);
            passed++;
        } else {
            String e = expected == null ? "null" : "[" + expected[0] + "," + expected[1] + "]";
            String a = actual   == null ? "null" : "[" + actual[0]   + "," + actual[1]   + "]";
            System.out.printf("  FAIL  %s: expected %s but was %s%n", label, e, a);
            failed++;
        }
    }
}
