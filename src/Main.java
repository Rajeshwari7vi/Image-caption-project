import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.concurrent.Executors;

/**
 * Main Class - The entry point of our Image Caption Generator application.
 * 
 * Responsibilities:
 * 1. Initialize and start Java's built-in HttpServer on port 8080.
 * 2. Serve static frontend files (HTML, CSS, JS) from the "public" folder.
 * 3. Route API requests (/api/caption/generate) to CaptionHandler.
 */
public class Main {

    // Port number where our web server will listen
    private static final int PORT = 8080;

    public static void main(String[] args) {
        try {
            // Step 1: Create an HTTP server listening on port 8080
            HttpServer server = HttpServer.create(new InetSocketAddress(PORT), 0);

            // Step 2: Register API endpoint for caption generation
            server.createContext("/api/caption/generate", new CaptionHandler());

            // Step 3: Register root context to serve static frontend files (HTML, CSS, JS)
            server.createContext("/", new StaticFileHandler());

            // Step 4: Use a thread pool to handle multiple user requests concurrently
            server.setExecutor(Executors.newFixedThreadPool(10));

            // Step 5: Start the server
            server.start();

            System.out.println("=================================================");
            System.out.println("  Image Caption Generator Server is running!");
            System.out.println("  Open your browser and visit: http://localhost:" + PORT);
            System.out.println("=================================================");

        } catch (IOException e) {
            System.err.println("Failed to start server: " + e.getMessage());
            e.printStackTrace();
        }
    }

    /**
     * StaticFileHandler serves frontend files (index.html, style.css, script.js)
     * from the "public" directory.
     */
    static class StaticFileHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            // Get requested URI path (e.g., "/", "/style.css", "/script.js")
            String requestPath = exchange.getRequestURI().getPath();

            // If the user visits the root "/", serve "index.html" by default
            if (requestPath.equals("/") || requestPath.isEmpty()) {
                requestPath = "/index.html";
            }

            // Security check: prevent directory traversal attacks (e.g., /../secret.txt)
            if (requestPath.contains("..")) {
                sendResponse(exchange, 403, "text/plain", "403 Forbidden: Invalid Path".getBytes(StandardCharsets.UTF_8));
                return;
            }

            // Look for the requested file inside the "public" folder
            // Check both "public" and "ImageCaptionGenerator/public" so it works from any directory
            File file = new File("public" + requestPath);
            if (!file.exists()) {
                file = new File("ImageCaptionGenerator/public" + requestPath);
            }

            // If file does not exist or is a directory, return 404 Not Found
            if (!file.exists() || file.isDirectory()) {
                String notFoundHtml = "<h1>404 Not Found</h1><p>The requested file was not found.</p>";
                sendResponse(exchange, 404, "text/html", notFoundHtml.getBytes(StandardCharsets.UTF_8));
                return;
            }

            // Determine appropriate MIME Content-Type based on file extension
            String contentType = getContentType(file.getName());

            // Read file bytes and send response with HTTP 200 OK
            byte[] fileBytes = Files.readAllBytes(file.toPath());
            sendResponse(exchange, 200, contentType, fileBytes);
        }

        /**
         * Helper method to map file extensions to HTTP Content-Type headers.
         */
        private String getContentType(String fileName) {
            if (fileName.endsWith(".html")) {
                return "text/html; charset=UTF-8";
            } else if (fileName.endsWith(".css")) {
                return "text/css; charset=UTF-8";
            } else if (fileName.endsWith(".js")) {
                return "application/javascript; charset=UTF-8";
            } else if (fileName.endsWith(".png")) {
                return "image/png";
            } else if (fileName.endsWith(".jpg") || fileName.endsWith(".jpeg")) {
                return "image/jpeg";
            } else if (fileName.endsWith(".ico")) {
                return "image/x-icon";
            }
            return "application/octet-stream";
        }

        /**
         * Helper method to send HTTP response headers and body bytes.
         */
        private void sendResponse(HttpExchange exchange, int statusCode, String contentType, byte[] data) throws IOException {
            exchange.getResponseHeaders().set("Content-Type", contentType);
            exchange.sendResponseHeaders(statusCode, data.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(data);
            }
        }
    }
}
