package software.ulpgc.chess.adapters.persistence;

import software.ulpgc.chess.domain.history.PlayedMove;
import software.ulpgc.chess.domain.model.Move;
import software.ulpgc.chess.domain.model.Player;
import software.ulpgc.chess.domain.model.Position;
import software.ulpgc.chess.domain.model.Room;
import software.ulpgc.chess.domain.rules.ChessRules;
import software.ulpgc.chess.ports.out.RoomStore;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class TextRoomStore implements RoomStore {
    private static final String VERSION = "CHESS-ROOM-1";
    private final Path directory;

    public TextRoomStore(Path directory) throws IOException {
        this.directory = Files.createDirectories(directory);
    }

    @Override
    public Optional<Room> find(String code) {
        try {
            return Optional.of(decode(code, Files.readAllLines(file(code), StandardCharsets.UTF_8)));
        } catch (NoSuchFileException e) {
            return Optional.empty();
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo leer la sala " + code, e);
        } catch (RuntimeException e) {
            throw new IllegalStateException("El archivo de la sala " + code + " es inválido.", e);
        }
    }

    @Override
    public void save(Room room) {
        try {
            Path temporary = Files.createTempFile(directory, room.code(), ".tmp");
            try {
                Files.write(temporary, encode(room), StandardCharsets.UTF_8);
                Files.move(temporary, file(room.code()), StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(temporary);
            }
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo guardar la sala " + room.code(), e);
        }
    }

    private Path file(String code) {
        if (!Room.validCode(code)) throw new IllegalArgumentException("Código de sala inválido.");
        return directory.resolve(code + ".txt");
    }

    private List<String> encode(Room room) {
        List<String> lines = new ArrayList<>();
        lines.add(String.join("\t", VERSION, room.code(), room.createdAt().toString()));
        lines.add(playerLine("WHITE", room.white()));
        if (room.black() != null) lines.add(playerLine("BLACK", room.black()));
        for (PlayedMove played : room.history()) {
            Move move = played.move();
            String row = String.join("\t", "MOVE", move.from().value(), move.to().value(), played.at().toString());
            lines.add(move.promotion() == null ? row : row + "\t" + move.promotion().name());
        }
        return lines;
    }

    private Room decode(String code, List<String> lines) {
        String[] header = fields(lines.getFirst(), VERSION, 3);
        if (!header[1].equals(code)) throw new IllegalArgumentException("Código inconsistente.");
        Player white = readPlayer(lines.get(1), "WHITE");
        Player black = null;
        int firstMove = 2;
        if (lines.size() > 2) {
            black = readPlayer(lines.get(2), "BLACK");
            firstMove++;
        }

        List<PlayedMove> history = new ArrayList<>();
        Position position = Room.INITIAL_POSITION;
        for (int i = firstMove; i < lines.size(); i++) {
            String[] row = lines.get(i).split("\t", -1);
            if ((row.length != 4 && row.length != 5) || !row[0].equals("MOVE")) {
                throw new IllegalArgumentException("Se esperaba un registro MOVE");
            }
            Move move = Move.parse(row[1], row[2], row.length == 5 ? row[4] : null);
            position = ChessRules.advance(position, move);
            history.add(new PlayedMove(move, Instant.parse(row[3]), position));
        }
        return new Room(code, white, black, Instant.parse(header[2]), history);
    }

    private String playerLine(String color, Player player) {
        return String.join("\t", color, player.session().toString(), player.name());
    }

    private Player readPlayer(String line, String color) {
        String[] row = fields(line, color, 3);
        return new Player(row[2], UUID.fromString(row[1]));
    }

    private String[] fields(String line, String type, int count) {
        String[] fields = line.split("\t", -1);
        if (fields.length != count || !fields[0].equals(type)) {
            throw new IllegalArgumentException("Se esperaba un registro " + type);
        }
        return fields;
    }
}
