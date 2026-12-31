# Battleship

![Tests](https://github.com/ViniciuscLemos/battleship-java/actions/workflows/tests.yml/badge.svg)

Battleship in the terminal, playing against the computer.

This project started as a `Main.java` with about 450 lines, everything in a single class. The idea was to refactor it and split the responsibilities into classes (board, ship, fleet, AI, printing...), loosely following SOLID.

## Running

You need JDK 17.

Linux/Mac:
```bash
javac -encoding UTF-8 -d out $(find src/main/java -name "*.java")
java -cp out battleship.Main
```

Windows (PowerShell):
```powershell
javac -encoding UTF-8 -d out (Get-ChildItem -Recurse src\main\java -Filter *.java).FullName
java -cp out battleship.Main
```

The tests don't use a framework, you just compile the whole `src` folder and run them:
```bash
javac -encoding UTF-8 -d out $(find src -name "*.java")
java -cp out battleship.BattleshipTest
```

## How to play

At the start it asks for a seed. If you leave it empty, the match is random (and it shows the seed it picked, so you can replay it); if you type a number, you can replay the same match later. Then it asks the difficulty (easy, normal or hard, more on that below). Then you choose if you want to place the ships yourself or let it place them for you. Placing them yourself, `A1 H` puts a ship at A1 going right in one line (`A1` alone asks the direction after), and `auto` at any point places the ships still left at random, so you can put the carrier and the battleship where you want and not bother with the rest. Put one in the wrong spot? `undo` takes back the last ship placed (and the one before it, if you type it again).

On your turn just type the coordinate, like `B7` (or `7B`), and it shoots. After a hit, `up`, `down`, `left` or `right` shoots the next cell that way from it, skipping the ones already hit, so following a ship is one word instead of counting columns. You can also see the match log or your board (`log`, `board`, or 2 and 3), ask for a hint (`hint` or 4: the cell where the enemy ships still afloat fit in the most ways, worked out from your own shots the same way the hard CPU does), or give up with `quit`, which asks first and then shows where the enemy ships were. Under the boards it lists the enemy ships still afloat, so you know if it's worth chasing that last cell or not. If you lose (or give up), it shows where the enemy ships were and how close you got: how many hits were still missing and on which ships (`Carrier (2 of 5 left)`). At the end it shows how many shots each side fired, the hit rate and the longest run of hits in a row (and how many hints you asked for), plus when each ship went down (`You sank: Destroyer (shot 12), Cruiser (shot 27)...`), so a long gap shows which one cost you the match. After a win it also says how many shots the hard CPU needed on that same enemy board (it plays a copy of it in the background), so 45 shots means something: on an easy board that's behind, on a tricky one it beats the machine. Then it asks if you want another match (it keeps the score while the program is open, and after a win says if it was your best: the fewest shots so far).

Type `2 salvo` instead of `2` at the difficulty question (it works with any of the three) and you play the salvo variant: each turn you fire one shot for every ship you still have afloat, five at the start, and so does the CPU. Losing a ship means shooting less from then on, so finishing one off matters more than finding the next. A ship sunk in your turn already doesn't shoot back in the answer.

A match halfway through (seed 42):

![A match in the terminal, with your board on the left and your shots on the right](docs/screenshot.png)

And the end of a match won in 34 shots, with the stats for both sides:

![The last shot sinks the enemy destroyer and the game shows the victory and the match stats](docs/screenshot-victory.png)

You can see the AI at work: after hitting the ships on rows 7 and 10, it kept shooting around them until they sank.

The boards are colored when the game runs in a terminal. If you redirect the output to a file it goes without colors, and `NO_COLOR=1` turns them off.

The fleet is the classic one: carrier (5), battleship (4), cruiser (3), submarine (3) and destroyer (2).

## The AI

On normal the computer uses the "hunt and target" strategy:
- while it hasn't hit anything, it shoots more or less at random, but prefers the checkerboard cells, since every ship takes at least 2 cells
- once it hits something, it tries the neighboring cells until the ship sinks
- after two hits side by side it knows which way the ship lies and keeps shooting along that line, which took its average from about 67 shots per match to 62

On hard (`ProbabilityStrategy`) it keeps a map of where the ships still afloat could be. Before every shot it counts, for each cell, in how many ways those ships fit over it without touching a miss or a sunk ship, and shoots the cell with the most. Once it hits something, only the ways that pass over that hit count. It never gets told which ship sank, so it guesses the size from the run of hits that ended on the sinking shot. Over the same 300 matches the test plays, it needs about 49 shots on average, against 62 on normal.

On easy it just shoots at random and forgets what it hit (`RandomStrategy`). It's good for a first match, or to see how much the hunting part actually helps.

## Structure

```
src/main/java/battleship/
  Main.java, Game.java
  model/    Board, Ship, Fleet, ShotResult
  engine/   CoordParser, GameLog
  cpu/      CpuStrategy, HuntTargetStrategy, RandomStrategy, ProbabilityStrategy
  ui/       BoardPrinter
```

`Game` depends on the `CpuStrategy` interface, so you can write another AI without touching the rest of the game.
