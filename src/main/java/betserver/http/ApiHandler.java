package betserver.http;

import betserver.session.SessionManager;
import betserver.stakes.BetStakeRepository;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

public final class ApiHandler implements HttpHandler {
    private final SessionManager sessionManager;
    private final BetStakeRepository stakeRepository;

    public ApiHandler(SessionManager sessionManager, BetStakeRepository stakeRepository) {
        this.sessionManager = sessionManager;
        this.stakeRepository = stakeRepository;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try {
            dispatch(exchange);
        } catch (Exception e) {
            writeResponse(exchange, 400, "");
        }
    }

    private void dispatch(HttpExchange exchange) throws IOException {
        String method = exchange.getRequestMethod();
        URI uri = exchange.getRequestURI();
        String path = uri.getPath();
        if (path == null) path = "";
        if (path.endsWith("/") && path.length() > 1) {
            path = path.substring(0, path.length() - 1);
        }

        String[] segments = splitPath(path);
        if (segments.length == 2 && "session".equals(segments[1]) && "GET".equals(method)) {
            int customerId = parseInt(segments[0], "customerId");
            handleGetSession(exchange, customerId);
            return;
        }

        if (segments.length == 2 && "stake".equals(segments[1]) && "POST".equals(method)) {
            int betOfferId = parseInt(segments[0], "betofferid");
            String sessionKey = getQueryParam(uri, "sessionkey");
            handlePostStake(exchange, betOfferId, sessionKey);
            return;
        }

        if (segments.length == 2 && "highstakes".equals(segments[1]) && "GET".equals(method)) {
            int betOfferId = parseInt(segments[0], "betofferid");
            handleGetHighStakes(exchange, betOfferId);
            return;
        }

        writeResponse(exchange, 404, "");
    }

    private void handleGetSession(HttpExchange exchange, int customerId) throws IOException {
        String sessionKey = sessionManager.getOrCreateSessionKey(customerId);
        writeResponse(exchange, 200, sessionKey);
    }

    private void handlePostStake(HttpExchange exchange, int betOfferId, String sessionKey) throws IOException {
        SessionManager.SessionRecord record = sessionManager.validate(sessionKey);
        if (record == null) {
            writeResponse(exchange, 200, "");
            return;
        }

        String body = readBodyAsString(exchange);
        int stake = parseInt(body, "stake");
        if (stake < 0) {
            writeResponse(exchange, 400, "");
            return;
        }
        stakeRepository.putStake(betOfferId, record.customerId, stake);
        writeResponse(exchange, 200, "");
    }

    private void handleGetHighStakes(HttpExchange exchange, int betOfferId) throws IOException {
        String csv = stakeRepository.getHighStakesCsv(betOfferId);
        writeResponse(exchange, 200, csv);
    }

    private String readBodyAsString(HttpExchange exchange) throws IOException {
        InputStream is = exchange.getRequestBody();
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        while (true) {
            int n = is.read(buf);
            if (n < 0) break;
            if (n == 0) continue;
            baos.write(buf, 0, n);
        }
        return new String(baos.toByteArray(), StandardCharsets.UTF_8).trim();
    }

    private void writeResponse(HttpExchange exchange, int statusCode, String body) throws IOException {
        byte[] bytes = body == null ? new byte[0] : body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "text/plain; charset=utf-8");
        exchange.sendResponseHeaders(statusCode, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }

    private static String[] splitPath(String path) {
        if (path == null) return new String[0];
        String p = path;
        if (p.startsWith("/")) p = p.substring(1);
        if (p.isEmpty()) return new String[0];
        return p.split("/");
    }

    private static int parseInt(String value, String fieldName) {
        if (value == null) {
            throw new IllegalArgumentException("Missing " + fieldName);
        }
        return Integer.parseInt(value.trim());
    }

    private static String getQueryParam(URI uri, String key) {
        String query = uri.getRawQuery();
        if (query == null || query.isEmpty()) return null;
        Map<String, String> params = parseQuery(query);
        return params.get(key);
    }

    private static Map<String, String> parseQuery(String query) {
        Map<String, String> out = new HashMap<>();
        String[] pairs = query.split("&");
        for (String pair : pairs) {
            if (pair.isEmpty()) continue;
            int idx = pair.indexOf('=');
            if (idx < 0) {
                out.put(urlDecode(pair), "");
            } else {
                String k = urlDecode(pair.substring(0, idx));
                String v = urlDecode(pair.substring(idx + 1));
                out.put(k, v);
            }
        }
        return out;
    }

    private static String urlDecode(String s) {
        return java.net.URLDecoder.decode(s, StandardCharsets.UTF_8);
    }
}
