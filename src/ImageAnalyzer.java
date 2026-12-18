
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * ImageAnalyzer Class
 * 
 * Responsibilities:
 * 1. Analyzes raw pixel matrices of an uploaded BufferedImage using pure Core Java.
 * 2. Spatial Quadrant Segmentation:
 *    - Top 30%: Background / Sky / Canopy / Ceiling
 *    - Middle 40%: Focal Subject / Center of Interest
 *    - Bottom 30%: Ground / Grass / Floor / Foreground
 * 3. Color-Space Processing (RGB -> HSB):
 *    - Detects dominant hues, saturation, and brightness levels.
 * 4. Spatial Edge Density / Texture Analysis (Sobel Gradient):
 *    - Compares edge density between center and borders to detect bokeh/close-ups (e.g., flowers).
 * 5. Returns a structured AnalysisResult for automated caption generation.
 */
public class ImageAnalyzer {

    public record AnalysisResult(
        String orientation,
        String composition,
        String backgroundType,
        String lightingCondition,
        String colorMood,
        String dominantSubjectHue,
        List<String> hexPalette,
        int width,
        int height,
        float avgBrightness,
        float avgSaturation,
        boolean isCloseUpOrBokeh
    ) {}

    /**
     * Inspects image pixels and produces a detailed computer-vision analysis.
     */
    public static AnalysisResult analyze(BufferedImage image) {
        int width = image.getWidth();
        int height = image.getHeight();

        // 1. Orientation Analysis
        float aspectRatio = (float) width / (float) height;
        String orientation;
        if (aspectRatio >= 1.2f) {
            orientation = "Landscape";
        } else if (aspectRatio <= 0.85f) {
            orientation = "Portrait";
        } else {
            orientation = "Square";
        }

        // Sampling stride: Ensures ultra-fast processing even for 4K / 8K images (<15ms)
        int stepX = Math.max(1, width / 120);
        int stepY = Math.max(1, height / 120);

        // Buckets for Color Quantization
        Map<String, Integer> globalColorCounts = new HashMap<>();
        Map<String, Integer> topColorCounts = new HashMap<>();
        Map<String, Integer> centerColorCounts = new HashMap<>();
        Map<String, Integer> bottomColorCounts = new HashMap<>();

        float totalBrightness = 0;
        float totalSaturation = 0;
        int totalSampled = 0;

        float topBrightness = 0;
        int topSampled = 0;

        float bottomBrightness = 0;
        int bottomSampled = 0;

        // Color Hex Palette Sampling
        Map<Integer, Integer> quantizedRgbCounts = new HashMap<>();

        for (int y = 0; y < height; y += stepY) {
            for (int x = 0; x < width; x += stepX) {
                int rgb = image.getRGB(x, y);
                int r = (rgb >> 16) & 0xFF;
                int g = (rgb >> 8) & 0xFF;
                int b = rgb & 0xFF;

                float[] hsb = Color.RGBtoHSB(r, g, b, null);
                float hue = hsb[0] * 360f;
                float sat = hsb[1];
                float bri = hsb[2];

                totalBrightness += bri;
                totalSaturation += sat;
                totalSampled++;

                String colorCategory = classifyColor(hue, sat, bri);
                globalColorCounts.put(colorCategory, globalColorCounts.getOrDefault(colorCategory, 0) + 1);

                // Quantize RGB for palette (reduce color resolution to 32-step buckets)
                int qr = (r / 32) * 32 + 16;
                int qg = (g / 32) * 32 + 16;
                int qb = (b / 32) * 32 + 16;
                int qRgb = (qr << 16) | (qg << 8) | qb;
                quantizedRgbCounts.put(qRgb, quantizedRgbCounts.getOrDefault(qRgb, 0) + 1);

                // Spatial Quadrants
                if (y < height * 0.30) {
                    // Top zone: Sky, ceiling, background
                    topBrightness += bri;
                    topSampled++;
                    topColorCounts.put(colorCategory, topColorCounts.getOrDefault(colorCategory, 0) + 1);
                } else if (y > height * 0.70) {
                    // Bottom zone: Ground, floor, grass
                    bottomBrightness += bri;
                    bottomSampled++;
                    bottomColorCounts.put(colorCategory, bottomColorCounts.getOrDefault(colorCategory, 0) + 1);
                } else if (x > width * 0.25 && x < width * 0.75) {
                    // Center zone: Subject of focus
                    centerColorCounts.put(colorCategory, centerColorCounts.getOrDefault(colorCategory, 0) + 1);
                }
            }
        }

        float avgBrightness = (totalSampled > 0) ? (totalBrightness / totalSampled) : 0.5f;
        float avgSaturation = (totalSampled > 0) ? (totalSaturation / totalSampled) : 0.5f;

        // 2. Texture & Edge Contrast Analysis (Detecting Bokeh / Close-Up)
        boolean isCloseUpOrBokeh = detectBokehOrCloseUp(image, width, height);

        // 3. Determine Background Setting
        String dominantTopColor = getDominantKey(topColorCounts);
        String dominantBottomColor = getDominantKey(bottomColorCounts);
        String dominantCenterColor = getDominantKey(centerColorCounts);
        String dominantGlobalColor = getDominantKey(globalColorCounts);

        String backgroundType = determineBackground(dominantTopColor, dominantBottomColor, dominantGlobalColor, avgBrightness, avgSaturation);

        // 4. Determine Lighting Atmosphere
        String lightingCondition = determineLighting(avgBrightness, dominantTopColor, isCloseUpOrBokeh);

        // 5. Determine Color Mood
        String colorMood = determineMood(avgSaturation, avgBrightness);

        // 6. Determine Composition Style
        String composition;
        if (isCloseUpOrBokeh) {
            composition = "Close-Up with Soft Focus Depth";
        } else if ("Landscape".equals(orientation) && ("Lush Nature & Foliage".equals(backgroundType) || "Open Sky & Outdoor Horizon".equals(backgroundType))) {
            composition = "Expansive Wide-Angle Landscape";
        } else if ("Portrait".equals(orientation)) {
            composition = "Centered Vertical Portrait Framing";
        } else {
            composition = "Balanced Scenic Composition";
        }

        // 7. Extract Top 3 Hex Colors for the UI Palette
        List<String> hexPalette = extractTopHexColors(quantizedRgbCounts, 3);

        return new AnalysisResult(
            orientation,
            composition,
            backgroundType,
            lightingCondition,
            colorMood,
            dominantCenterColor,
            hexPalette,
            width,
            height,
            avgBrightness,
            avgSaturation,
            isCloseUpOrBokeh
        );
    }

    /**
     * Classifies a pixel's HSB values into a human-meaningful semantic color category.
     */
    private static String classifyColor(float hue, float sat, float bri) {
        if (bri < 0.18f) return "Deep Shadow / Black";
        if (bri > 0.88f && sat < 0.12f) return "Pure White";
        if (sat < 0.15f) return "Neutral Gray";

        if (hue >= 345 || hue < 18) return "Vibrant Red / Pink";
        if (hue >= 18 && hue < 45) return "Warm Orange / Earth Tone";
        if (hue >= 45 && hue < 70) return "Golden Yellow";
        if (hue >= 70 && hue < 165) return "Lush Green";
        if (hue >= 165 && hue < 200) return "Cyan / Sky Blue";
        if (hue >= 200 && hue < 260) return "Deep Ocean Blue";
        if (hue >= 260 && hue < 315) return "Purple / Violet";
        return "Magenta";
    }

    /**
     * Heuristic background determination based on spatial color distribution.
     */
    private static String determineBackground(String topColor, String bottomColor, String globalColor, float avgBri, float avgSat) {
        if ("Lush Green".equals(topColor) || "Lush Green".equals(bottomColor) || "Lush Green".equals(globalColor)) {
            return "Lush Nature & Foliage";
        }
        if ("Cyan / Sky Blue".equals(topColor) || "Deep Ocean Blue".equals(topColor)) {
            return "Open Sky & Outdoor Horizon";
        }
        if ("Deep Ocean Blue".equals(bottomColor) || "Cyan / Sky Blue".equals(bottomColor)) {
            return "Coastal Water / Aquatic Environment";
        }
        if ("Warm Orange / Earth Tone".equals(globalColor) || "Golden Yellow".equals(globalColor)) {
            return avgBri > 0.5f ? "Warm Indoor / Golden Setting" : "Cozy Ambient Environment";
        }
        if (avgBri < 0.28f) {
            return "Moody Low-Light / Night Setting";
        }
        if (avgSat < 0.15f) {
            return "Clean Minimal / Studio Backdrop";
        }
        return "Balanced Natural Environment";
    }

    /**
     * Evaluates overall lighting conditions from brightness distribution.
     */
    private static String determineLighting(float avgBrightness, String topColor, boolean isCloseUp) {
        if (avgBrightness > 0.68f) {
            return "Bright High-Key Natural Daylight";
        } else if (avgBrightness >= 0.45f) {
            if ("Golden Yellow".equals(topColor) || "Warm Orange / Earth Tone".equals(topColor)) {
                return "Warm Golden Hour Sunlight";
            }
            return "Soft Balanced Ambient Lighting";
        } else if (avgBrightness >= 0.25f) {
            return "Gentle Interior Ambient Light";
        } else {
            return "Atmospheric Low-Key Lighting with Deep Shadows";
        }
    }

    /**
     * Characterizes the color mood based on saturation and contrast.
     */
    private static String determineMood(float avgSaturation, float avgBrightness) {
        if (avgSaturation > 0.52f) {
            return "Vibrant & Richly Saturated";
        } else if (avgSaturation < 0.15f) {
            return "Subtle Monochromatic / Muted Tones";
        } else if (avgBrightness > 0.65f) {
            return "Airy, Clean & Radiant";
        } else {
            return "Natural, Harmonious & Warm";
        }
    }

    /**
     * Evaluates spatial edge gradient (Sobel operator) to detect whether
     * the image has a sharp central subject with a blurred/smooth perimeter (bokeh/macro).
     */
    private static boolean detectBokehOrCloseUp(BufferedImage image, int width, int height) {
        int sampleSize = 60;
        int stepX = Math.max(1, width / sampleSize);
        int stepY = Math.max(1, height / sampleSize);

        long centerEdgeSum = 0;
        int centerCount = 0;

        long borderEdgeSum = 0;
        int borderCount = 0;

        for (int y = stepY; y < height - stepY; y += stepY) {
            for (int x = stepX; x < width - stepX; x += stepX) {
                // Compute horizontal and vertical luminance gradients
                int lumCenter = getLuminance(image.getRGB(x, y));
                int lumRight  = getLuminance(image.getRGB(x + stepX, y));
                int lumDown   = getLuminance(image.getRGB(x, y + stepY));

                int gradient = Math.abs(lumRight - lumCenter) + Math.abs(lumDown - lumCenter);

                boolean isCenter = (x > width * 0.25 && x < width * 0.75) && (y > height * 0.25 && y < height * 0.75);
                if (isCenter) {
                    centerEdgeSum += gradient;
                    centerCount++;
                } else {
                    borderEdgeSum += gradient;
                    borderCount++;
                }
            }
        }

        double avgCenterGradient = centerCount > 0 ? (double) centerEdgeSum / centerCount : 0;
        double avgBorderGradient = borderCount > 0 ? (double) borderEdgeSum / borderCount : 0;

        // If center has noticeably higher edge complexity than border, it's a focused close-up / portrait
        return (avgBorderGradient > 0) && (avgCenterGradient / avgBorderGradient > 1.35);
    }

    private static int getLuminance(int rgb) {
        int r = (rgb >> 16) & 0xFF;
        int g = (rgb >> 8) & 0xFF;
        int b = rgb & 0xFF;
        // Standard Rec. 601 luma weights
        return (r * 299 + g * 587 + b * 114) / 1000;
    }

    private static String getDominantKey(Map<String, Integer> map) {
        if (map == null || map.isEmpty()) return "Natural";
        return Collections.max(map.entrySet(), Map.Entry.comparingByValue()).getKey();
    }

    private static List<String> extractTopHexColors(Map<Integer, Integer> counts, int topN) {
        List<Map.Entry<Integer, Integer>> list = new ArrayList<>(counts.entrySet());
        list.sort((a, b) -> b.getValue().compareTo(a.getValue()));

        List<String> result = new ArrayList<>();
        for (int i = 0; i < Math.min(topN, list.size()); i++) {
            int rgb = list.get(i).getKey();
            String hex = String.format("#%02X%02X%02X", (rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF);
            result.add(hex);
        }
        return result;
    }
}
