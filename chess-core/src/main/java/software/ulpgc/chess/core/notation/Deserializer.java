package software.ulpgc.chess.core.notation;

public interface Deserializer<T> {
    T deserialize(String text);
}
