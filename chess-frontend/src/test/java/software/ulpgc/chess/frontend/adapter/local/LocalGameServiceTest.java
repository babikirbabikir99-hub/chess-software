package software.ulpgc.chess.frontend.adapter.local;

import org.junit.jupiter.api.Test;
import software.ulpgc.chess.core.model.Move;
import software.ulpgc.chess.core.model.Position;
import software.ulpgc.chess.core.model.board.Color;
import software.ulpgc.chess.core.model.board.Piece;
import software.ulpgc.chess.core.model.board.Square;
import software.ulpgc.chess.frontend.application.port.GameService;

import static org.junit.jupiter.api.Assertions.*;

final class LocalGameServiceTest {
    @Test
    void consolePortUsesTheSameRulesAsTheWebServer() {
        GameService game = new LocalGameService(Position.initial());
        assertThrows(IllegalArgumentException.class, () -> game.play(Move.parse("e2", "e5")));
        game.play(Move.parse("e2", "e4"));
        assertEquals(Color.Black, game.position().turn());
        assertEquals(Piece.WhitePawn, game.position().board().pieceAt(Square.of("e4")).orElseThrow());
    }
}
