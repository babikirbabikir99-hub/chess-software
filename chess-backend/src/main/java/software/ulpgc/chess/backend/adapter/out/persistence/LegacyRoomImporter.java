package software.ulpgc.chess.backend.adapter.out.persistence;

import software.ulpgc.chess.core.history.PlayedMove;
import software.ulpgc.chess.core.model.Move;
import software.ulpgc.chess.backend.domain.Player;
import software.ulpgc.chess.core.model.Position;
import software.ulpgc.chess.backend.domain.Room;
import software.ulpgc.chess.core.rules.ChessRules;
import software.ulpgc.chess.backend.application.port.out.RoomStore;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Importa las partidas de versiones anteriores al iniciar el backend. */
public final class LegacyRoomImporter {
    private static final String VERSION = "CHESS-ROOM-1";

    private LegacyRoomImporter() {}

    public static int importFrom(Path directory, RoomStore destination) throws IOException {
        int imported = 0;
        try (var files = Files.list(directory)) {
            for (Path file : files.filter(Files::isRegularFile).toList()) {
                String name = file.getFileName().toString();
                if (!name.endsWith(".txt")) continue;
                String code = name.substring(0, name.length() - 4);
                if (!Room.validCode(code) || destination.find(code).isPresent()) continue;

                Room room;
                try {
                    room = decode(code, Files.readAllLines(file, StandardCharsets.UTF_8));
                } catch (IOException | RuntimeException error) {
                    System.getLogger(LegacyRoomImporter.class.getName()).log(System.Logger.Level.WARNING,
                            "No se pudo importar " + name + ". Se conservó el archivo original.", error);
                    continue;
                }
                destination.save(room);
                imported++;
            }
        }
        return imported;
    }

    private static Room decode(String code, List<String> lines) {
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

    private static Player readPlayer(String line, String color) {
        String[] row = fields(line, color, 3);
        return new Player(row[2], UUID.fromString(row[1]));
    }

    private static String[] fields(String line, String type, int count) {
        String[] fields = line.split("\t", -1);
        if (fields.length != count || !fields[0].equals(type)) {
            throw new IllegalArgumentException("Se esperaba un registro " + type);
        }
        return fields;
    }
}
