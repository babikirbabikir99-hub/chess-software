package software.ulpgc.chess.launcher;

import com.sun.net.httpserver.HttpServer;
import software.ulpgc.chess.bootstrap.BackendMain;
import software.ulpgc.chess.web.FrontendMain;

import java.io.IOException;

public final class StudioMain {
    private StudioMain() {}

    public static void main(String[] args) throws IOException {
        HttpServer backend = BackendMain.start();
        HttpServer frontend;
        try {
            frontend = FrontendMain.start();
        } catch (IOException | RuntimeException error) {
            backend.stop(0);
            throw error;
        }

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            frontend.stop(0);
            backend.stop(0);
        }, "chess-studio-shutdown"));
    }
}
