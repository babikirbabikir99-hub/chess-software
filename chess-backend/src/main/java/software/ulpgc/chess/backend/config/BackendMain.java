package software.ulpgc.chess.backend.config;

import com.sun.net.httpserver.HttpServer;
import software.ulpgc.chess.backend.adapter.in.web.RoomHttpHandler;
import software.ulpgc.chess.backend.adapter.out.persistence.LegacyRoomImporter;
import software.ulpgc.chess.backend.adapter.out.persistence.SqliteRoomStore;
import software.ulpgc.chess.backend.application.service.RoomService;
import software.ulpgc.chess.core.rules.ChessRules;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.file.Path;
import java.time.Clock;
import java.util.concurrent.Executors;

public final class BackendMain {
    public static void main(String[] args) throws IOException {
        start();
    }

    public static HttpServer start() throws IOException {
        var config = System.getenv();
        String host = config.getOrDefault("CHESS_BACKEND_HOST", "127.0.0.1");
        int port = Integer.parseInt(config.getOrDefault("CHESS_BACKEND_PORT", "8090"));
        String origin = config.getOrDefault("CHESS_FRONTEND_ORIGIN", "http://localhost:5180");
        Path directory = Path.of(config.getOrDefault("CHESS_DATA_DIR", "data"));

        Path database = directory.resolve("chess.db");
        var store = new SqliteRoomStore(database);
        int imported = LegacyRoomImporter.importFrom(directory, store);
        if (imported > 0) System.out.printf("Partidas importadas a SQLite: %d%n", imported);
        var service = new RoomService(store, new ChessRules(), Clock.systemUTC());
        HttpServer server = HttpServer.create(new InetSocketAddress(host, port), 0);
        server.createContext("/api/rooms", new RoomHttpHandler(service, origin));
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        server.start();
        System.out.printf("Backend en http://%s:%d · partidas en %s%n", host, server.getAddress().getPort(), database.toAbsolutePath().normalize());
        return server;
    }
}
