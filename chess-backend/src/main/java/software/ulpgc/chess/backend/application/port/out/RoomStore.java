package software.ulpgc.chess.backend.application.port.out;

import software.ulpgc.chess.backend.domain.Room;

import java.util.Optional;

public interface RoomStore {
    Optional<Room> find(String code);
    void save(Room room);
}
