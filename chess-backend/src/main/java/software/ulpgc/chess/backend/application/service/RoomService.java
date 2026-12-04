package software.ulpgc.chess.backend.application.service;

import software.ulpgc.chess.core.model.GameStatus;
import software.ulpgc.chess.core.model.Move;
import software.ulpgc.chess.backend.domain.Player;
import software.ulpgc.chess.core.model.Position;
import software.ulpgc.chess.backend.domain.Room;
import software.ulpgc.chess.core.model.board.Color;
import software.ulpgc.chess.core.rules.ChessRules;
import software.ulpgc.chess.backend.application.port.in.ChessRooms;
import software.ulpgc.chess.backend.application.port.out.RoomStore;

import java.time.Clock;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import static software.ulpgc.chess.backend.application.service.RoomException.Reason.*;

public final class RoomService implements ChessRooms {
    private final RoomStore store;
    private final ChessRules rules;
    private final Clock clock;

    public RoomService(RoomStore store, ChessRules rules, Clock clock) {
        this.store = store;
        this.rules = rules;
        this.clock = clock;
    }

    @Override
    public synchronized Seat create(String name) {
        Player player = Player.register(name);
        String code;
        do {
            code = UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
        } while (store.find(code).isPresent());
        Room room = new Room(code, player, null, clock.instant(), List.of());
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
        Room updated = room.withOpponent(opponent);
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
        checkPlayerCanMove(room, session, expectedPly);

        Position nextPosition = rules.play(room.position(), move);
        Room updated = room.record(move, nextPosition, clock.instant());
        store.save(updated);
        return view(updated);
    }

    // Estas comprobaciones pertenecen a la sala. Las reglas del tablero se aplican después.
    private void checkPlayerCanMove(Room room, UUID session, int expectedPly) {
        Color side = room.sideOf(session);
        if (side == null) throw new RoomException(FORBIDDEN, "Se necesita una sesión de jugador de esta sala.");
        if (room.history().size() != expectedPly) {
            throw new RoomException(CONFLICT, "La partida cambió. Actualiza el tablero e inténtalo de nuevo.");
        }
        GameStatus status = statusOf(room);
        if (status == GameStatus.WAITING) throw new RoomException(CONFLICT, "Falta el segundo jugador.");
        if (status.finished()) {
            throw new RoomException(CONFLICT, "La partida ya terminó.");
        }
        if (room.turn() != side) throw new RoomException(CONFLICT, "Es el turno de tu rival.");
    }

    private Room load(String code) {
        if (!Room.validCode(code)) throw new IllegalArgumentException("Código de sala inválido.");
        return store.find(code).orElseThrow(() -> new RoomException(NOT_FOUND, "La sala no existe."));
    }

    private GameStatus statusOf(Room room) {
        return room.black() == null ? GameStatus.WAITING : rules.status(room.position(), room.positions());
    }

    private View view(Room room) {
        return new View(room, statusOf(room));
    }
}
