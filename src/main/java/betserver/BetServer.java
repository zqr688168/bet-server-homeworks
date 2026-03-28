package betserver;

import betserver.http.ApiHandler;
import betserver.session.SessionManager;
import betserver.stakes.BetStakeRepository;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class BetServer {
    private BetServer() {}

    public static void main(String[] args) throws IOException {
        int port = 8001;
        if (args.length >= 1) {
            port = Integer.parseInt(args[0]);
        }

        SessionManager sessionManager = new SessionManager();
        BetStakeRepository stakeRepository = new BetStakeRepository();

        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        int threads = Math.max(4, Runtime.getRuntime().availableProcessors() * 2);
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        server.setExecutor(executor);

        server.createContext("/", new ApiHandler(sessionManager, stakeRepository));
        server.start();

        System.out.println("BetServer started on port " + port);
    }
}
