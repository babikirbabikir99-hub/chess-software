package software.ulpgc.chess.frontend.ui.console;

import software.ulpgc.chess.core.model.Board;
import software.ulpgc.chess.core.model.Move;
import software.ulpgc.chess.core.model.board.Square;
import software.ulpgc.chess.frontend.application.port.GameService;

import java.io.PrintStream;
import java.util.Scanner;

public final class ConsoleGame {
    private final GameService game;

    public ConsoleGame(GameService game) {
        this.game = game;
    }

    public void run(Scanner input, PrintStream output) {
        while (true) {
            printBoard(game.position().board(), output);
            var status = game.status();
            output.printf("%s · %s%n", game.position().turn(), status);
            if (status.finished()) return;

            output.println("Indica origen y destino, por ejemplo e2 e4. Para cerrar, escribe salir.");
            if (!input.hasNextLine()) return;
            String line = input.nextLine().strip();
            if (line.equalsIgnoreCase("salir")) return;

            String[] fields = line.split("\\s+");
            if (fields.length < 2 || fields.length > 3) {
                output.println("Usa origen destino y, para promover, Q, R, B o N.");
                continue;
            }
            try {
                game.play(Move.parse(fields[0], fields[1], fields.length == 3 ? fields[2] : null));
            } catch (IllegalArgumentException | IllegalStateException error) {
                output.println(error.getMessage());
            }
        }
    }

    private void printBoard(Board board, PrintStream output) {
        for (int rank = 7; rank >= 0; rank--) {
            output.print((rank + 1) + " ");
            for (int file = 0; file < 8; file++) {
                char symbol = board.pieceAt(Square.of(file, rank)).map(piece -> piece.symbol()).orElse('.');
                output.print(symbol + " ");
            }
            output.println();
        }
        output.println("  a b c d e f g h");
    }
}
