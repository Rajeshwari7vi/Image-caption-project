import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * CaptionHandler Class - Hybrid Vision Engine
 * 
 * Responsibilities:
 * 1. Handles HTTP POST requests to "/api/caption/generate".
 * 2. Parses multipart/form-data using pure Core Java.
 * 3. Inspects the selected mode:
 *    - Mode "ai": Calls VisionAIService (Gemini AI Vision API for exact object/flower/human detection).
 *    - Mode "local": Runs pure Core Java ImageAnalyzer + CaptionGenerator (offline fallback).
 * 4. Extracts image pixel palette & dimensions regardless of mode.
 * 5. Returns structured JSON containing captions, detected objects, and palette swatches.
 */
public class CaptionHandler implements HttpHandler {

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        exchange.getResponseHeaders().set("Access-Control-Allow-Methods", "POST, OPTIONS");
        exchange.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type, X-API-Key");

        if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
            exchange.sendResponseHeaders(204, -1);
            return;
        }

        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendErrorResponse(exchange, 405, "Method Not Allowed. Use POST.");
            return;
        }

        try {
            String contentType = exchange.getRequestHeaders().getFirst("Content-Type");
            if (contentType == null || !contentType.toLowerCase().contains("multipart/form-data")) {
                sendErrorResponse(exchange, 400, "Invalid Content-Type. Must be multipart/form-data.");
                return;
            }

            String boundary = extractBoundary(contentType);
            if (boundary == null || boundary.isBlank()) {
                sendErrorResponse(exchange, 400, "Missing boundary in multipart request.");
                return;
            }

            byte[] bodyBytes;
            try (InputStream is = exchange.getRequestBody()) {
                bodyBytes = is.readAllBytes();
            }

            MultipartData multipartData = parseMultipart(bodyBytes, boundary);

            if (multipartData.fileBytes == null || multipartData.fileBytes.length == 0) {
                sendErrorResponse(exchange, 400, "Please upload an image file to analyze.");
                return;
            }

            // Validate image file integrity
            ImageValidator.ValidationResult validation = ImageValidator.validate(multipartData.fileBytes, multipartData.fileName);
            if (!validation.isValid()) {
                sendErrorResponse(exchange, 400, validation.errorMessage());
                return;
            }

            // Decode BufferedImage for pixel metrics (Dimensions & Color Palette)
            BufferedImage image;
            try (ByteArrayInputStream bais = new ByteArrayInputStream(multipartData.fileBytes)) {
                image = ImageIO.read(bais);
            }

            if (image == null) {
                sendErrorResponse(exchange, 400, "Failed to decode image data.");
                return;
            }

            // Run Core Java ImageAnalyzer for palette & dimensions
            ImageAnalyzer.AnalysisResult localAnalysis = ImageAnalyzer.analyze(image);

            String mode = multipartData.fields.getOrDefault("mode", "ai");
            String apiKey = multipartData.fields.get("apiKey");
            if (apiKey == null || apiKey.trim().isEmpty()) {
                apiKey = exchange.getRequestHeaders().getFirst("X-API-Key");
            }
            if (apiKey == null || apiKey.trim().isEmpty()) {
                apiKey = System.getenv("GEMINI_API_KEY");
            }

            String finalCaption;
            String finalAltText;
            String engineUsed;
            Map<String, String> details = new HashMap<>();

            // -------------------------------------------------------------
            // Path 2: AI Vision Mode (Semantic Recognition)
            // -------------------------------------------------------------
            if ("ai".equalsIgnoreCase(mode) && apiKey != null && !apiKey.trim().isEmpty()) {
                try {
                    String mimeType = (multipartData.fileName != null && multipartData.fileName.toLowerCase().endsWith(".png")) ? "image/png" : "image/jpeg";
                    VisionAIService.VisionResult aiResult = VisionAIService.analyzeImageWithAI(multipartData.fileBytes, mimeType, apiKey.trim());
                    
                    finalCaption = aiResult.caption();
                    finalAltText = aiResult.altText();
                    engineUsed = "Cloud Vision AI (Gemini 1.5 Flash)";

                    details.put("detectedObjects", aiResult.detectedObjects());
                    details.put("composition", localAnalysis.composition());
                    details.put("backgroundType", localAnalysis.backgroundType());
                    details.put("lightingCondition", localAnalysis.lightingCondition());

                } catch (Exception ex) {
                    System.err.println("AI Vision API failed, falling back to local Java engine: " + ex.getMessage());
                    // Graceful fallback to Core Java local engine!
                    CaptionGenerator.GeneratedCaptionOutput localOutput = CaptionGenerator.generate(localAnalysis, multipartData.fields.get("tag"));
                    finalCaption = localOutput.fullCaption();
                    finalAltText = localOutput.altText();
                    engineUsed = "Core Java Local Engine (Fallback: " + ex.getMessage() + ")";

                    details.put("composition", localAnalysis.composition());
                    details.put("backgroundType", localAnalysis.backgroundType());
                    details.put("lightingCondition", localAnalysis.lightingCondition());
                    details.put("colorMood", localAnalysis.colorMood());
                }

            } else {
                // ---------------------------------------------------------
                // Path 1: Pure Core Java Local Heuristic Engine
                // ---------------------------------------------------------
                CaptionGenerator.GeneratedCaptionOutput localOutput = CaptionGenerator.generate(localAnalysis, multipartData.fields.get("tag"));
                finalCaption = localOutput.fullCaption();
                finalAltText = localOutput.altText();
                engineUsed = "Core Java Heuristic Engine (Offline)";

                details.put("composition", localAnalysis.composition());
                details.put("backgroundType", localAnalysis.backgroundType());
                details.put("lightingCondition", localAnalysis.lightingCondition());
                details.put("colorMood", localAnalysis.colorMood());
                details.put("dominantSubjectHue", localAnalysis.dominantSubjectHue());
            }

            details.put("engineUsed", engineUsed);
            details.put("orientation", localAnalysis.orientation());
            details.put("imageWidth", String.valueOf(localAnalysis.width()));
            details.put("imageHeight", String.valueOf(localAnalysis.height()));

            sendSuccessResponse(exchange, finalCaption, finalAltText, details, localAnalysis.hexPalette());

        } catch (Exception e) {
            e.printStackTrace();
            sendErrorResponse(exchange, 500, "Internal Server Error: " + e.getMessage());
        }
    }

    private String extractBoundary(String contentType) {
        Pattern pattern = Pattern.compile("boundary=([^;]+)", Pattern.CASE_INSENSITIVE);
        Matcher matcher = pattern.matcher(contentType);
        if (matcher.find()) {
            String boundary = matcher.group(1).trim();
            if (boundary.startsWith("\"") && boundary.endsWith("\"")) {
                boundary = boundary.substring(1, boundary.length() - 1);
            }
            return boundary;
        }
        return null;
    }

    private static class MultipartData {
        Map<String, String> fields = new HashMap<>();
        String fileName = null;
        byte[] fileBytes = null;
    }

    private MultipartData parseMultipart(byte[] body, String boundaryStr) {
        MultipartData result = new MultipartData();
        byte[] boundary = ("--" + boundaryStr).getBytes(StandardCharsets.ISO_8859_1);
        int pos = 0;

        while (pos < body.length) {
            int boundaryIndex = indexOf(body, boundary, pos, body.length);
            if (boundaryIndex == -1) break;

            int partStart = boundaryIndex + boundary.length;

            if (partStart + 1 < body.length && body[partStart] == '-' && body[partStart + 1] == '-') {
                break;
            }

            if (partStart + 1 < body.length && body[partStart] == '\r' && body[partStart + 1] == '\n') {
                partStart += 2;
            } else if (partStart < body.length && body[partStart] == '\n') {
                partStart += 1;
            }

            int nextBoundaryIndex = indexOf(body, boundary, partStart, body.length);
            int partEnd = (nextBoundaryIndex != -1) ? nextBoundaryIndex : body.length;

            byte[] crlf2 = "\r\n\r\n".getBytes(StandardCharsets.ISO_8859_1);
            int headerEnd = indexOf(body, crlf2, partStart, partEnd);
            int bodyStartOffset = 4;

            if (headerEnd == -1) {
                byte[] lf2 = "\n\n".getBytes(StandardCharsets.ISO_8859_1);
                headerEnd = indexOf(body, lf2, partStart, partEnd);
                bodyStartOffset = 2;
            }

            if (headerEnd != -1) {
                String headerText = new String(body, partStart, headerEnd - partStart, StandardCharsets.UTF_8);
                int dataStart = headerEnd + bodyStartOffset;
                int dataEnd = partEnd;

                if (dataEnd >= 2 && body[dataEnd - 2] == '\r' && body[dataEnd - 1] == '\n') {
                    dataEnd -= 2;
                } else if (dataEnd >= 1 && body[dataEnd - 1] == '\n') {
                    dataEnd -= 1;
                }

                String name = extractHeaderValue(headerText, "name");
                String filename = extractHeaderValue(headerText, "filename");

                if (name != null) {
                    int length = Math.max(0, dataEnd - dataStart);
                    if (filename != null) {
                        result.fileName = filename;
                        byte[] fileData = new byte[length];
                        System.arraycopy(body, dataStart, fileData, 0, length);
                        result.fileBytes = fileData;
                    } else {
                        String value = new String(body, dataStart, length, StandardCharsets.UTF_8);
                        result.fields.put(name, value);
                    }
                }
            }

            pos = (nextBoundaryIndex != -1) ? nextBoundaryIndex : body.length;
        }

        return result;
    }

    private String extractHeaderValue(String headerText, String key) {
        Pattern pattern = Pattern.compile(key + "=\"([^\"]*)\"", Pattern.CASE_INSENSITIVE);
        Matcher matcher = pattern.matcher(headerText);
        if (matcher.find()) {
            return matcher.group(1);
        }
        return null;
    }

    private int indexOf(byte[] source, byte[] target, int start, int end) {
        if (target.length == 0 || end - start < target.length) return -1;
        for (int i = start; i <= end - target.length; i++) {
            boolean match = true;
            for (int j = 0; j < target.length; j++) {
                if (source[i + j] != target[j]) {
                    match = false;
                    break;
                }
            }
            if (match) return i;
        }
        return -1;
    }

    private void sendSuccessResponse(HttpExchange exchange, String caption, String altText, Map<String, String> details, List<String> palette) throws IOException {
        StringBuilder json = new StringBuilder();
        json.append("{");
        json.append("\"success\":true,");
        json.append("\"caption\":\"").append(escapeJson(caption)).append("\",");
        json.append("\"altText\":\"").append(escapeJson(altText)).append("\",");

        json.append("\"details\":{");
        boolean firstDetail = true;
        for (Map.Entry<String, String> entry : details.entrySet()) {
            if (!firstDetail) json.append(",");
            json.append("\"").append(escapeJson(entry.getKey())).append("\":\"")
                .append(escapeJson(entry.getValue())).append("\"");
            firstDetail = false;
        }
        json.append("},");

        json.append("\"palette\":[");
        for (int i = 0; i < palette.size(); i++) {
            if (i > 0) json.append(",");
            json.append("\"").append(escapeJson(palette.get(i))).append("\"");
        }
        json.append("]");

        json.append("}");

        sendBytes(exchange, 200, json.toString().getBytes(StandardCharsets.UTF_8));
    }

    private void sendErrorResponse(HttpExchange exchange, int statusCode, String message) throws IOException {
        String json = "{\"success\":false,\"message\":\"" + escapeJson(message) + "\"}";
        sendBytes(exchange, statusCode, json.getBytes(StandardCharsets.UTF_8));
    }

    private void sendBytes(HttpExchange exchange, int statusCode, byte[] data) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        exchange.sendResponseHeaders(statusCode, data.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(data);
        }
    }

    private String escapeJson(String input) {
        if (input == null) return "";
        return input.replace("\\", "\\\\")
                    .replace("\"", "\\\"")
                    .replace("\b", "\\b")
                    .replace("\f", "\\f")
                    .replace("\n", "\\n")
                    .replace("\r", "\\r")
                    .replace("\t", "\\t");
    }
}
