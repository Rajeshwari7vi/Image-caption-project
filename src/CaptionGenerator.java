/**
 * CaptionGenerator Class
 * 
 * Responsibilities:
 * 1. Takes the Computer Vision AnalysisResult produced by ImageAnalyzer.
 * 2. Optionally incorporates any user-provided focus tag (e.g. "flower", "cat", "car").
 * 3. Applies natural sentence templates combining:
 *    - Composition style (e.g., "A vivid close-up capture", "An expansive wide-angle landscape")
 *    - Focal subject & dominant hues (e.g., "highlighting vibrant organic tones")
 *    - Background setting (e.g., "framed against a lush green natural environment")
 *    - Lighting atmosphere (e.g., "illuminated by bright natural daylight")
 * 4. Synthesizes both a Full Descriptive Caption and a Concise Web Alt-Text.
 */
public class CaptionGenerator {

    public record GeneratedCaptionOutput(
        String fullCaption,
        String altText
    ) {}

    /**
     * Generates an intelligent, natural-sounding caption based on detected visual metrics.
     * 
     * @param analysis The computer vision metrics extracted from the image pixels.
     * @param userTag  Optional hint or subject label (can be null or blank).
     * @return GeneratedCaptionOutput containing the descriptive caption and alt-text.
     */
    public static GeneratedCaptionOutput generate(ImageAnalyzer.AnalysisResult analysis, String userTag) {
        StringBuilder caption = new StringBuilder();
        StringBuilder alt = new StringBuilder();

        boolean hasTag = userTag != null && !userTag.trim().isEmpty();
        String subject = hasTag ? userTag.trim().toLowerCase() : "";

        // 1. Photographic / Composition Opening
        if (analysis.isCloseUpOrBokeh()) {
            if (hasTag) {
                caption.append("A detailed close-up photograph of a ").append(subject);
            } else {
                caption.append("A focused close-up capture highlighting a prominent subject");
            }
            alt.append("Close-up shot");
        } else if ("Landscape".equals(analysis.orientation())) {
            if (hasTag) {
                caption.append("An expansive landscape photograph featuring a ").append(subject);
            } else {
                caption.append("An expansive scenic landscape photograph");
            }
            alt.append("Scenic landscape");
        } else if ("Portrait".equals(analysis.orientation())) {
            if (hasTag) {
                caption.append("A centered portrait capture of a ").append(subject);
            } else {
                caption.append("A well-framed vertical portrait composition");
            }
            alt.append("Portrait composition");
        } else {
            if (hasTag) {
                caption.append("A balanced, beautifully composed capture of a ").append(subject);
            } else {
                caption.append("A balanced photographic composition");
            }
            alt.append("Photograph");
        }

        // 2. Center & Color Accent
        if (!hasTag) {
            String colorPhrase = getColorPhrase(analysis.dominantSubjectHue());
            if (!colorPhrase.isEmpty()) {
                caption.append(" enriched with ").append(colorPhrase);
            }
        }

        // 3. Background Description
        String bgPhrase = getBackgroundPhrase(analysis.backgroundType(), analysis.isCloseUpOrBokeh());
        caption.append(", ").append(bgPhrase);

        // 4. Lighting & Atmospheric Finish
        String lightingPhrase = getLightingPhrase(analysis.lightingCondition());
        caption.append(", ").append(lightingPhrase).append(".");

        // Build concise Alt-Text
        if (hasTag) {
            alt.append(" of ").append(subject);
        }
        alt.append(" set in ").append(analysis.backgroundType().toLowerCase())
           .append(" under ").append(analysis.lightingCondition().toLowerCase()).append(".");

        return new GeneratedCaptionOutput(caption.toString(), alt.toString());
    }

    private static String getColorPhrase(String hue) {
        return switch (hue) {
            case "Lush Green" -> "vibrant green natural hues";
            case "Vibrant Red / Pink" -> "striking crimson and warm tones";
            case "Cyan / Sky Blue" -> "refreshing sky-blue accents";
            case "Deep Ocean Blue" -> "deep oceanic tones";
            case "Golden Yellow", "Warm Orange / Earth Tone" -> "warm earthy and golden highlights";
            case "Pure White" -> "clean high-key highlights";
            case "Deep Shadow / Black" -> "deep dramatic contrast";
            default -> "harmonious natural tones";
        };
    }

    private static String getBackgroundPhrase(String backgroundType, boolean isBokeh) {
        if (isBokeh) {
            return switch (backgroundType) {
                case "Lush Nature & Foliage" -> "contrasted against a soft, softly blurred background of lush foliage";
                case "Open Sky & Outdoor Horizon" -> "standing out against a serene, softly focused open sky";
                case "Warm Indoor / Golden Setting" -> "framed against a cozy, gently blurred interior ambiance";
                case "Moody Low-Light / Night Setting" -> "isolated against a deep, moody dark background";
                default -> "isolated gracefully against a smooth, shallow-depth-of-field background";
            };
        }

        return switch (backgroundType) {
            case "Lush Nature & Foliage" -> "framed by a vibrant outdoor setting rich in natural foliage";
            case "Open Sky & Outdoor Horizon" -> "extending toward an open horizon beneath a clear sky";
            case "Coastal Water / Aquatic Environment" -> "overlooking serene coastal water and aquatic scenery";
            case "Warm Indoor / Golden Setting" -> "situated in a warm, welcoming indoor environment";
            case "Cozy Ambient Environment" -> "captured in a cozy, ambient atmosphere";
            case "Moody Low-Light / Night Setting" -> "immersed in a dramatic low-light setting with deep shadows";
            case "Clean Minimal / Studio Backdrop" -> "presented against a clean, minimalist studio backdrop";
            default -> "set in a balanced and peaceful natural environment";
        };
    }

    private static String getLightingPhrase(String lighting) {
        return switch (lighting) {
            case "Bright High-Key Natural Daylight" -> "bathed in bright, high-key natural daylight";
            case "Warm Golden Hour Sunlight" -> "glowing with the soft radiance of golden hour sunlight";
            case "Soft Balanced Ambient Lighting" -> "illuminated by gentle, even ambient light";
            case "Gentle Interior Ambient Light" -> "lit with warm, gentle interior lighting";
            case "Atmospheric Low-Key Lighting with Deep Shadows" -> "emphasized by moody low-key lighting and deep shadows";
            default -> "showcasing pleasant natural illumination";
        };
    }
}
