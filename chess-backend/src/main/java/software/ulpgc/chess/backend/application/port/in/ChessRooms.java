package software.ulpgc.chess.backend.application.port.in;

import software.ulpgc.chess.core.model.GameStatus;
import software.ulpgc.chess.core.model.Move;
import software.ulpgc.chess.backend.domain.Room;
import software.ulpgc.chess.core.model.board.Color;

import java.util.UUID;

public interface ChessRooms {
    Seat create(String name);
    Seat join(String code, String name);
    View read(String code);
    View play(String code, UUID session, int expectedPly, Move move);

    record Seat(UUID session, Color color, View view) {}
    record View(Room room, GameStatus status) {}
}
