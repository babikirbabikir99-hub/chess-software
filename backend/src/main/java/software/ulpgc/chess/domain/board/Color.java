package software.ulpgc.chess.domain.board;

public enum Color {
	White,
	Black;

	public Color opposite() {
		return this == White ? Black : White;
	}
}
