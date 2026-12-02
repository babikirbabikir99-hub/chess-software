package software.ulpgc.chess.domain.model.board;

public record Square(File file, Rank rank) {

	public static Square of(String value) {
		if (value == null || !value.matches("[a-h][1-8]")) throw new IllegalArgumentException("Casilla inválida.");
        File file = File.of(value.charAt(0));
		Rank rank = Rank.of(value.charAt(1));
		return new Square(file, rank);
	}

	public static Square of(File file, Rank rank) {
		return new Square(file, rank);
	}

	public static Square of(int file, int rank) {
		return Square.of(File.values()[file], Rank.values()[rank]);
	}

	public String value() {
		return "" + file.symbol() + rank.symbol();
	}

	public int fileIndex() {
		return file.ordinal();
	}

	public int rankIndex() {
		return rank.ordinal();
	}

	public boolean isLastRank() {
		return rankIndex() == 0 || rankIndex() == 7;
	}

	public Square towards(Square to) {
		if (this.equals(to)) return this;
		int fileStep = Integer.compare(to.fileIndex(), this.fileIndex());
		int rankStep = Integer.compare(to.rankIndex(), this.rankIndex());
		return Square.of(this.fileIndex() + fileStep, this.rankIndex() + rankStep);
	}
}
