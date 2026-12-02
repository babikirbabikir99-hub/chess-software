package software.ulpgc.chess.application.port.out;

import software.ulpgc.chess.domain.Room;

import java.util.Optional;

public interface RoomStore {
    Optional<Room> find(String code);
    void save(Room room);
}
