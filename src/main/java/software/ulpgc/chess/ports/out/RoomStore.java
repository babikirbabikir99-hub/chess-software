package software.ulpgc.chess.ports.out;

import software.ulpgc.chess.domain.model.Room;

import java.util.Optional;

public interface RoomStore {
    Optional<Room> find(String code);
    void save(Room room);
}
