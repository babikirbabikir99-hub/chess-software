package software.ulpgc.chess.backend.adapter.out.persistence;

import software.ulpgc.chess.backend.application.port.out.RoomStore;
import software.ulpgc.chess.backend.domain.GameClock;
import software.ulpgc.chess.backend.domain.Player;
import software.ulpgc.chess.backend.domain.Room;
import software.ulpgc.chess.core.history.PlayedMove;
import software.ulpgc.chess.core.model.Difficulty;
import software.ulpgc.chess.core.model.Move;
import software.ulpgc.chess.core.model.Position;
import software.ulpgc.chess.core.rules.ChessRules;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class SqliteRoomStore implements RoomStore {
    private final String url;

    public SqliteRoomStore(Path database) throws IOException {
        Path file = database.toAbsolutePath().normalize();
        Files.createDirectories(file.getParent());
        url = "jdbc:sqlite:" + file;
        initialize();
    }

    private Connection connect() throws SQLException {
        Connection connection = DriverManager.getConnection(url);
        try (var statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys = ON");
            statement.execute("PRAGMA busy_timeout = 5000");
            return connection;
        } catch (SQLException failure) {
            connection.close();
            throw failure;
        }
    }

    private void initialize() {
        try (var connection = connect(); var sql = connection.createStatement()) {
            sql.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS rooms (
                        code TEXT PRIMARY KEY NOT NULL,
                        created_at TEXT NOT NULL,
                        white_name TEXT NOT NULL,
                        white_session TEXT NOT NULL,
                        black_name TEXT,
                        black_session TEXT,
                        CHECK ((black_name IS NULL) = (black_session IS NULL))
                    )
                    """);
            sql.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS room_options (
                        room_code TEXT PRIMARY KEY NOT NULL REFERENCES rooms(code) ON DELETE CASCADE,
                        difficulty TEXT CHECK (difficulty IN ('FACIL', 'MEDIA', 'DIFICIL')),
                        white_ms INTEGER CHECK (white_ms >= 0),
                        black_ms INTEGER CHECK (black_ms >= 0),
                        active_since TEXT,
                        CHECK ((white_ms IS NULL) = (black_ms IS NULL))
                    )
                    """);
            sql.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS moves (
                        room_code TEXT NOT NULL REFERENCES rooms(code) ON DELETE CASCADE,
                        ply INTEGER NOT NULL CHECK (ply > 0),
                        origin TEXT NOT NULL,
                        destination TEXT NOT NULL,
                        played_at TEXT NOT NULL,
                        promotion TEXT CHECK (promotion IN ('Q', 'R', 'B', 'N')),
                        PRIMARY KEY (room_code, ply)
                    )
                    """);
        } catch (SQLException error) {
            throw new IllegalStateException("No se pudo inicializar la base de datos de partidas.", error);
        }
    }

    @Override
    public Optional<Room> find(String code) {
        try (var connection = connect()) {
            connection.setAutoCommit(false);
            Optional<Room> room = readRoom(connection, code);
            connection.commit();
            return room;
        } catch (SQLException error) {
            throw new IllegalStateException("No se pudo leer la sala " + code + ".", error);
        }
    }

    @Override
    public void save(Room room) {
        try (var connection = connect()) {
            connection.setAutoCommit(false);
            try {
                saveRoom(connection, room);
                saveOptions(connection, room);
                saveHistory(connection, room);
                connection.commit();
            } catch (SQLException error) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackError) {
                    error.addSuppressed(rollbackError);
                }
                throw error;
            }
        } catch (SQLException error) {
            throw new IllegalStateException("No se pudo guardar la sala " + room.code() + ".", error);
        }
    }

    private Optional<Room> readRoom(Connection connection, String code) throws SQLException {
        try (var query = connection.prepareStatement("""
                SELECT rooms.*, difficulty, white_ms, black_ms, active_since
                FROM rooms LEFT JOIN room_options ON rooms.code = room_options.room_code
                WHERE code = ?
                """)) {
            query.setString(1, code);
            try (var row = query.executeQuery()) {
                if (!row.next()) return Optional.empty();
                String difficulty = row.getString("difficulty");
                long whiteMillis = row.getLong("white_ms");
                boolean timed = !row.wasNull();
                String activeSince = row.getString("active_since");
                GameClock clock = !timed ? null : new GameClock(whiteMillis, row.getLong("black_ms"),
                        activeSince == null ? null : Instant.parse(activeSince));
                return Optional.of(new Room(code, player(row, "white"), player(row, "black"),
                        Instant.parse(row.getString("created_at")), readHistory(connection, code),
                        difficulty == null ? null : Difficulty.valueOf(difficulty), clock));
            }
        }
    }

    private List<PlayedMove> readHistory(Connection connection, String code) throws SQLException {
        List<PlayedMove> history = new ArrayList<>();
        Position position = Room.INITIAL_POSITION;
        try (var query = connection.prepareStatement("""
                SELECT origin, destination, played_at, promotion
                FROM moves WHERE room_code = ? ORDER BY ply
                """)) {
            query.setString(1, code);
            try (var rows = query.executeQuery()) {
                while (rows.next()) {
                    Move move = Move.parse(rows.getString("origin"), rows.getString("destination"),
                            rows.getString("promotion"));
                    position = ChessRules.advance(position, move);
                    history.add(new PlayedMove(move, Instant.parse(rows.getString("played_at")), position));
                }
            }
        }
        return history;
    }

    private void saveRoom(Connection connection, Room room) throws SQLException {
        try (var command = connection.prepareStatement("""
                INSERT INTO rooms (code, created_at, white_name, white_session, black_name, black_session)
                VALUES (?, ?, ?, ?, ?, ?)
                ON CONFLICT(code) DO UPDATE SET
                    created_at = excluded.created_at,
                    white_name = excluded.white_name,
                    white_session = excluded.white_session,
                    black_name = excluded.black_name,
                    black_session = excluded.black_session
                """)) {
            command.setString(1, room.code());
            command.setString(2, room.createdAt().toString());
            setPlayer(command, 3, room.white());
            setPlayer(command, 5, room.black());
            command.executeUpdate();
        }
    }

    private void saveOptions(Connection connection, Room room) throws SQLException {
        GameClock clock = room.clock();
        if (room.difficulty() == null && clock == null) return;
        try (var command = connection.prepareStatement("""
                INSERT INTO room_options (room_code, difficulty, white_ms, black_ms, active_since)
                VALUES (?, ?, ?, ?, ?)
                ON CONFLICT(room_code) DO UPDATE SET
                    white_ms = excluded.white_ms,
                    black_ms = excluded.black_ms,
                    active_since = excluded.active_since
                """)) {
            command.setString(1, room.code());
            command.setString(2, room.difficulty() == null ? null : room.difficulty().name());
            command.setObject(3, clock == null ? null : clock.whiteMillis());
            command.setObject(4, clock == null ? null : clock.blackMillis());
            command.setString(5, clock == null || clock.activeSince() == null ? null : clock.activeSince().toString());
            command.executeUpdate();
        }
    }

    private void saveHistory(Connection connection, Room room) throws SQLException {
        try (var delete = connection.prepareStatement("DELETE FROM moves WHERE room_code = ?");
             var insert = connection.prepareStatement("""
                     INSERT INTO moves (room_code, ply, origin, destination, played_at, promotion)
                     VALUES (?, ?, ?, ?, ?, ?)
                     """)) {
            delete.setString(1, room.code());
            delete.executeUpdate();
            int ply = 0;
            for (PlayedMove played : room.history()) {
                Move move = played.move();
                insert.setString(1, room.code());
                insert.setInt(2, ++ply);
                insert.setString(3, move.from().value());
                insert.setString(4, move.to().value());
                insert.setString(5, played.at().toString());
                insert.setString(6, move.promotion() == null ? null : move.promotion().name());
                insert.addBatch();
            }
            insert.executeBatch();
        }
    }

    private Player player(ResultSet row, String side) throws SQLException {
        String name = row.getString(side + "_name");
        return name == null ? null : new Player(name, UUID.fromString(row.getString(side + "_session")));
    }

    private void setPlayer(PreparedStatement command, int index, Player player) throws SQLException {
        command.setString(index, player == null ? null : player.name());
        command.setString(index + 1, player == null ? null : player.session().toString());
    }
}
