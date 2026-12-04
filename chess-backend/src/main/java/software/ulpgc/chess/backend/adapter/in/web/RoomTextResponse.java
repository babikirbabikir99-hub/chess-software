package software.ulpgc.chess.backend.adapter.in.web;

import software.ulpgc.chess.backend.application.port.in.ChessRooms.Seat;
import software.ulpgc.chess.backend.application.port.in.ChessRooms.View;
import software.ulpgc.chess.core.model.Board;
import software.ulpgc.chess.core.history.PlayedMove;
import software.ulpgc.chess.backend.domain.Room;
import software.ulpgc.chess.core.model.board.Piece;
import software.ulpgc.chess.core.model.board.Square;

final class RoomTextResponse {
    private RoomTextResponse() {}

    static String encode(Seat seat) {
        return "SESSION\t" + seat.session() + "\t" + seat.color() + "\n" + encode(seat.view());
    }

    static String encode(View view) {
        Room room = view.room();
        String black = room.black() == null ? "" : room.black().name();
        StringBuilder text = new StringBuilder();
        text.append(String.join("\t", "ROOM", room.code(), room.createdAt().toString(),
                view.status().name(), room.turn().name(), room.white().name(), black)).append('\n');
        text.append("INITIAL\t").append(board(Room.INITIAL_BOARD)).append('\n');
        for (PlayedMove played : room.history()) {
            text.append(String.join("\t", "MOVE", played.move().from().value(), played.move().to().value(),
                    played.at().toString(), board(played.board()),
                    played.move().promotion() == null ? "" : played.move().promotion().name())).append('\n');
        }
        return text.toString();
    }

    private static String board(Board board) {
        StringBuilder result = new StringBuilder(64);
        for (int rank = 7; rank >= 0; rank--) {
            for (int file = 0; file < 8; file++) {
                Piece piece = board.pieces().get(Square.of(file, rank));
                result.append(piece == null ? '.' : piece.symbol());
            }
        }
        return result.toString();
    }
}
