package software.ulpgc.chess.bootstrap;

import com.sun.net.httpserver.HttpServer;
import software.ulpgc.chess.adapters.http.RoomHttpHandler;
import software.ulpgc.chess.adapters.persistence.TextRoomStore;
import software.ulpgc.chess.application.RoomService;
import software.ulpgc.chess.domain.rules.ChessRules;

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

        var service = new RoomService(new TextRoomStore(directory), new ChessRules(), Clock.systemUTC());
        HttpServer server = HttpServer.create(new InetSocketAddress(host, port), 0);
        server.createContext("/api/rooms", new RoomHttpHandler(service, origin));
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        server.start();
        System.out.printf("Backend en http://%s:%d · partidas en %s%n", host, server.getAddress().getPort(), directory);
        return server;
    }
}
