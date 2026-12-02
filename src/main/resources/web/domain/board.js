export const initialBoard = "rnbqkbnrpppppppp................................PPPPPPPPRNBQKBNR";

export function squareAt(index) {
    return "abcdefgh"[index % 8] + (8 - Math.floor(index / 8));
}

export function colorOf(piece) {
    if (piece === ".") return null;
    return piece === piece.toUpperCase() ? "White" : "Black";
}

export function boardAt(room, ply) {
    const initial = room?.initial ?? initialBoard;
    return ply === 0 ? initial : room.moves[ply - 1].board;
}
