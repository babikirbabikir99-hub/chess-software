package software.ulpgc.chess.backend.application.service;

import software.ulpgc.chess.backend.domain.GameClock;
import software.ulpgc.chess.core.model.Difficulty;
import software.ulpgc.chess.core.model.GameStatus;
import software.ulpgc.chess.core.model.Move;
import software.ulpgc.chess.backend.domain.Player;
import software.ulpgc.chess.core.model.Position;
import software.ulpgc.chess.backend.domain.Room;
import software.ulpgc.chess.core.model.board.Color;
import software.ulpgc.chess.core.rules.ChessRules;
import software.ulpgc.chess.core.rules.ComputerOpponent;
import software.ulpgc.chess.backend.application.port.in.ChessRooms;
import software.ulpgc.chess.backend.application.port.out.RoomStore;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import static software.ulpgc.chess.backend.application.service.RoomException.Reason.*;

public final class RoomService implements ChessRooms {
    private final RoomStore store;
    private final ChessRules rules;
    private final Clock clock;
    private final ComputerOpponent computer;

    public RoomService(RoomStore store, ChessRules rules, Clock clock) {
        this.store = store;
        this.rules = rules;
        this.clock = clock;
        this.computer = new ComputerOpponent(rules);
    }

    @Override
    public synchronized Seat create(String name, Difficulty difficulty, int minutes) {
        Player player = Player.register(name);
        GameClock gameClock = GameClock.forMinutes(minutes);
        String code;
        do {
            code = UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
        } while (store.find(code).isPresent());
        Instant now = clock.instant();
        Room room = new Room(code, player, null, now, List.of(), difficulty, gameClock);
        if (difficulty != null) room = room.withOpponent(Player.register("Máquina"), now);
        store.save(room);
        return new Seat(player.session(), Color.White, view(room));
    }

    @Override
    public synchronized Seat join(String code, String name) {
        Room room = load(code);
        if (room.black() != null) {
            throw new RoomException(CONFLICT, "La sala ya tiene dos jugadores. Puedes verla como espectador.");
        }
        Player opponent = Player.register(name);
        Room updated = room.withOpponent(opponent, clock.instant());
        store.save(updated);
        return new Seat(opponent.session(), Color.Black, view(updated));
    }

    @Override
    public synchronized View read(String code) {
        return view(load(code));
    }

    @Override
    public synchronized View play(String code, UUID session, int expectedPly, Move move) {
        Room room = load(code);
        Instant receivedAt = clock.instant();
        checkPlayerCanMove(room, session, expectedPly, receivedAt);

        Room updated = applyMove(room, move, receivedAt);
        if (updated.difficulty() != null && !statusOf(updated, receivedAt).finished()) {
            Move reply = computer.choose(updated.position(), updated.difficulty());
            Instant replyAt = clock.instant();
            if (!statusOf(updated, replyAt).finished()) updated = applyMove(updated, reply, replyAt);
        }
        store.save(updated);
        return view(updated);
    }

    private Room applyMove(Room room, Move move, Instant at) {
        Position nextPosition = rules.play(room.position(), move);
        Room updated = room.record(move, nextPosition, at);
        return statusOf(updated, at).finished() ? updated.stopClock() : updated;
    }

    // Estas comprobaciones pertenecen a la sala. Las reglas del tablero se aplican después.
    private void checkPlayerCanMove(Room room, UUID session, int expectedPly, Instant now) {
        Color side = room.sideOf(session);
        if (side == null) throw new RoomException(FORBIDDEN, "Se necesita una sesión de jugador de esta sala.");
        if (room.history().size() != expectedPly) {
            throw new RoomException(CONFLICT, "La partida cambió. Actualiza el tablero e inténtalo de nuevo.");
        }
        GameStatus status = statusOf(room, now);
        if (status == GameStatus.WAITING) throw new RoomException(CONFLICT, "Falta el segundo jugador.");
        if (status.finished()) {
            throw new RoomException(CONFLICT, status == GameStatus.TIMEOUT || status == GameStatus.DRAW_TIMEOUT
                    ? "El reloj se agotó." : "La partida ya terminó.");
        }
        if (room.turn() != side) throw new RoomException(CONFLICT, "Es el turno de tu rival.");
    }

    private Room load(String code) {
        if (!Room.validCode(code)) throw new IllegalArgumentException("Código de sala inválido.");
        return store.find(code).orElseThrow(() -> new RoomException(NOT_FOUND, "La sala no existe."));
    }

    private GameStatus statusOf(Room room, Instant now) {
        if (room.black() == null) return GameStatus.WAITING;
        GameStatus boardStatus = rules.status(room.position(), room.positions());
        if (boardStatus.finished() || room.clock() == null
                || room.clock().remaining(room.turn(), room.turn(), now) > 0) return boardStatus;

        Color opponent = room.turn().opposite();
        boolean opponentHasMaterial = room.position().board().pieces().values().stream()
                .anyMatch(piece -> piece.color() == opponent && !piece.isKing());
        return opponentHasMaterial ? GameStatus.TIMEOUT : GameStatus.DRAW_TIMEOUT;
    }

    private View view(Room room) {
        Instant now = clock.instant();
        return new View(room, statusOf(room, now), now);
    }
}
