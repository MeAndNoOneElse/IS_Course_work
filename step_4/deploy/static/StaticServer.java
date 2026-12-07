import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.concurrent.Executors;
import java.util.HashMap;
import java.util.Map;

/**
 * Раздача собранного SPA (dist) со SPA-fallback на helios (Node там нет,
 * Java 21 есть). Запуск: java -cp . StaticServer <port> <rootDir>
 */
public class StaticServer {
    private static final Map<String, String> MIME = new HashMap<>();

    static {
        MIME.put(".html", "text/html; charset=utf-8");
        MIME.put(".js", "text/javascript; charset=utf-8");
        MIME.put(".mjs", "text/javascript; charset=utf-8");
        MIME.put(".css", "text/css; charset=utf-8");
        MIME.put(".json", "application/json; charset=utf-8");
        MIME.put(".svg", "image/svg+xml");
        MIME.put(".png", "image/png");
        MIME.put(".jpg", "image/jpeg");
        MIME.put(".jpeg", "image/jpeg");
        MIME.put(".gif", "image/gif");
        MIME.put(".ico", "image/x-icon");
        MIME.put(".woff", "font/woff");
        MIME.put(".woff2", "font/woff2");
        MIME.put(".ttf", "font/ttf");
        MIME.put(".txt", "text/plain; charset=utf-8");
    }

    public static void main(String[] args) throws Exception {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 8080;
        Path root = Paths.get(args.length > 1 ? args[1] : ".").toAbsolutePath().normalize();
        if (!Files.exists(root.resolve("index.html"))) {
            System.err.println("[gp] index.html не найден в " + root);
            System.exit(1);
        }
        com.sun.net.httpserver.HttpServer server =
                com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress(port), 32);
        server.createContext("/", exchange -> {
            try {
                String raw = exchange.getRequestURI().getRawPath();
                String path = java.net.URLDecoder.decode(raw, "UTF-8");
                if (path.contains("..")) {
                    send(exchange, 400, "Bad request", "text/plain");
                    return;
                }
                Path file = root.resolve(path.equals("/") ? "index.html" : path.substring(1)).normalize();
                if (!file.startsWith(root) || !Files.isRegularFile(file)) {
                    // SPA fallback: неизвестные пути отдают index.html.
                    file = root.resolve("index.html");
                }
                byte[] body = Files.readAllBytes(file);
                String name = file.getFileName().toString().toLowerCase();
                String dot = name.lastIndexOf('.') >= 0 ? name.substring(name.lastIndexOf('.')) : "";
                exchange.getResponseHeaders().set("Content-Type",
                        MIME.getOrDefault(dot, "application/octet-stream"));
                exchange.getResponseHeaders().set("Cache-Control",
                        dot.equals(".html") ? "no-cache" : "max-age=86400");
                exchange.sendResponseHeaders(200, body.length);
                try (OutputStream out = exchange.getResponseBody()) {
                    out.write(body);
                }
            } catch (Exception error) {
                System.err.println("[gp] ошибка раздачи: " + error);
                send(exchange, 500, "Internal error", "text/plain");
            }
        });
        server.setExecutor(Executors.newFixedThreadPool(8));
        server.start();
        System.out.println("[gp] фронт на http://0.0.0.0:" + port + " из " + root);
    }

    private static void send(com.sun.net.httpserver.HttpExchange exchange, int status,
                             String body, String type) throws IOException {
        byte[] bytes = body.getBytes("UTF-8");
        exchange.getResponseHeaders().set("Content-Type", type);
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }
}
