package software.ulpgc.chess.backend.domain;

import java.util.UUID;

public record Player(String name, UUID session) {
    public Player {
        if (name == null || name.isBlank() || name.length() > 30
                || name.codePoints().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("Escribe un alias de 1 a 30 caracteres sin saltos ni tabulaciones.");
        }
    }

    public static Player register(String name) {
        return new Player(name == null ? null : name.strip(), UUID.randomUUID());
    }
}
