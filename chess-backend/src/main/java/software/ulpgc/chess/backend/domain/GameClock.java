package software.ulpgc.chess.backend.domain;

import software.ulpgc.chess.core.model.board.Color;

import java.time.Duration;
import java.time.Instant;

public record GameClock(long whiteMillis, long blackMillis, Instant activeSince) {
    public static GameClock forMinutes(int minutes) {
        return switch (minutes) {
            case 0 -> null;
            case 1, 3, 5, 10 -> new GameClock(Duration.ofMinutes(minutes).toMillis(),
                    Duration.ofMinutes(minutes).toMillis(), null);
            default -> throw new IllegalArgumentException("Elige 1, 3, 5, 10 minutos o sin reloj.");
        };
    }

    public GameClock start(Instant at) {
        return new GameClock(whiteMillis, blackMillis, at);
    }

    public long remaining(Color side, Color turn, Instant now) {
        long bank = side == Color.White ? whiteMillis : blackMillis;
        if (activeSince == null || side != turn) return bank;
        long elapsed = Math.max(0, Duration.between(activeSince, now).toMillis());
        return Math.max(0, bank - elapsed);
    }

    public GameClock afterMove(Color side, Instant at) {
        return new GameClock(remaining(Color.White, side, at), remaining(Color.Black, side, at), at);
    }

    public GameClock stopped() {
        return new GameClock(whiteMillis, blackMillis, null);
    }
}
