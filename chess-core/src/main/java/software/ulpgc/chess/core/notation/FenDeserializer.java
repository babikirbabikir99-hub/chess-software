package software.ulpgc.chess.core.notation;

import software.ulpgc.chess.core.model.Board;
import software.ulpgc.chess.core.model.Position;
import software.ulpgc.chess.core.model.board.Color;
import software.ulpgc.chess.core.model.board.Piece;
import software.ulpgc.chess.core.model.board.Square;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Set;

public final class FenDeserializer implements Deserializer<Position> {
    @Override
    public Position deserialize(String text) {
        if (text == null) throw invalid("falta la posición");
        String[] fields = text.strip().split("\\s+");
        if (fields.length != 6) throw invalid("se esperan seis campos");

        Board board = readBoard(fields[0]);
        Color turn = switch (fields[1]) {
            case "w" -> Color.White;
            case "b" -> Color.Black;
            default -> throw invalid("color en turno");
        };
        Set<Position.Castling> rights = readCastling(fields[2], board);
        Square enPassant = readEnPassant(fields[3], board, turn);
        int halfmoves = counter(fields[4], 0);
        counter(fields[5], 1); // El número de turno se valida. El motor calcula su propio historial.
        return new Position(board, turn, rights, enPassant, halfmoves);
    }

    private Board readBoard(String placement) {
        String[] ranks = placement.split("/", -1);
        if (ranks.length != 8) throw invalid("el tablero debe tener ocho filas");
        var pieces = new HashMap<Square, Piece>();
        for (int row = 0; row < ranks.length; row++) {
            int file = 0;
            for (char symbol : ranks[row].toCharArray()) {
                if (symbol >= '1' && symbol <= '8') {
                    file += symbol - '0';
                } else {
                    Piece piece = Piece.of(symbol);
                    if (piece == null || file >= 8) throw invalid("pieza o fila inválida");
                    pieces.put(Square.of(file++, 7 - row), piece);
                }
            }
            if (file != 8) throw invalid("cada fila debe tener ocho casillas");
        }
        for (Color side : Color.values()) {
            Piece king = Piece.of(side, 'K');
            if (pieces.values().stream().filter(piece -> piece == king).count() != 1) {
                throw invalid("debe haber un rey por bando");
            }
        }
        return new Board(pieces);
    }

    private Set<Position.Castling> readCastling(String field, Board board) {
        var rights = EnumSet.noneOf(Position.Castling.class);
        if (field.equals("-")) return rights;
        for (char symbol : field.toCharArray()) {
            Position.Castling right = switch (symbol) {
                case 'K' -> Position.Castling.WHITE_SHORT;
                case 'Q' -> Position.Castling.WHITE_LONG;
                case 'k' -> Position.Castling.BLACK_SHORT;
                case 'q' -> Position.Castling.BLACK_LONG;
                default -> throw invalid("derecho de enroque");
            };
            Square king = Square.of(4, right.rookHome().rankIndex());
            if (board.pieces().get(king) != Piece.of(right.color(), 'K')
                    || board.pieces().get(right.rookHome()) != Piece.of(right.color(), 'R')
                    || !rights.add(right)) throw invalid("derecho de enroque inconsistente");
        }
        return rights;
    }

    private Square readEnPassant(String field, Board board, Color turn) {
        if (field.equals("-")) return null;
        Square square = Square.of(field);
        int forward = turn == Color.White ? 1 : -1;
        int targetRank = turn == Color.White ? 5 : 2;
        if (square.rankIndex() != targetRank || board.pieceAt(square).isPresent()
                || board.pieces().get(Square.of(square.fileIndex(), targetRank - forward)) != Piece.of(turn.opposite(), 'P')
                || board.pieceAt(Square.of(square.fileIndex(), targetRank + forward)).isPresent()) {
            throw invalid("casilla de captura al paso inconsistente");
        }
        return square;
    }

    private int counter(String text, int minimum) {
        try {
            int value = Integer.parseInt(text);
            if (value >= minimum) return value;
        } catch (NumberFormatException ignored) {
            // Una cifra mal formada o fuera de rango tiene la misma respuesta.
        }
        throw invalid("contador de jugadas");
    }

    private IllegalArgumentException invalid(String reason) {
        return new IllegalArgumentException("FEN inválido: " + reason + ".");
    }
}
