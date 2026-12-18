import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;

/**
 * ImageValidator Class
 * 
 * Responsibilities:
 * 1. Checks that an image file was actually provided and is not empty.
 * 2. Enforces a maximum file size limit (5MB) to protect server memory.
 * 3. Validates file extension (.jpg, .jpeg, .png, .gif, .bmp).
 * 4. Uses Java ImageIO to decode the actual image bytes.
 *    (This verifies the file is genuinely an image, not a renamed text or exe file).
 * 5. Verifies image dimensions (width > 0, height > 0).
 */
public class ImageValidator {

    // Maximum allowed file size: 5 Megabytes (in bytes)
    public static final long MAX_FILE_SIZE = 5 * 1024 * 1024;

    /**
     * A clean record holding the result of the image validation.
     * 
     * @param isValid      True if the image passed all checks; false otherwise
     * @param errorMessage Descriptive error message if invalid; null if valid
     * @param width        Width of the image in pixels (0 if invalid)
     * @param height       Height of the image in pixels (0 if invalid)
     */
    public record ValidationResult(boolean isValid, String errorMessage, int width, int height) {
        public static ValidationResult success(int width, int height) {
            return new ValidationResult(true, null, width, height);
        }

        public static ValidationResult failure(String errorMessage) {
            return new ValidationResult(false, errorMessage, 0, 0);
        }
    }

    /**
     * Validates image bytes and file name.
     *
     * @param imageBytes The raw binary data of the uploaded file
     * @param fileName   The original name of the file (e.g. "photo.jpg")
     * @return ValidationResult indicating success or reason for failure
     */
    public static ValidationResult validate(byte[] imageBytes, String fileName) {
        // Check 1: Ensure data is not null or empty
        if (imageBytes == null || imageBytes.length == 0) {
            return ValidationResult.failure("No image file was received. Please select an image.");
        }

        // Check 2: File size check (prevent memory overload)
        if (imageBytes.length > MAX_FILE_SIZE) {
            return ValidationResult.failure("Image exceeds maximum allowed size of 5 MB.");
        }

        // Check 3: Check file extension
        if (fileName != null && !fileName.isBlank()) {
            String lowerName = fileName.toLowerCase();
            boolean hasValidExtension = lowerName.endsWith(".jpg") ||
                                       lowerName.endsWith(".jpeg") ||
                                       lowerName.endsWith(".png") ||
                                       lowerName.endsWith(".gif") ||
                                       lowerName.endsWith(".bmp");
            if (!hasValidExtension) {
                return ValidationResult.failure("Unsupported file format. Please upload JPG, PNG, GIF, or BMP.");
            }
        }

        // Check 4: Deep content inspection with ImageIO
        // This is crucial: ImageIO decodes the image headers and pixel data.
        // If someone renames 'malicious.exe' to 'dog.png', ImageIO.read() will return null!
        try (ByteArrayInputStream bais = new ByteArrayInputStream(imageBytes)) {
            BufferedImage bufferedImage = ImageIO.read(bais);

            if (bufferedImage == null) {
                return ValidationResult.failure("Corrupted or invalid image file. Could not decode image.");
            }

            // Check 5: Verify image dimensions
            int width = bufferedImage.getWidth();
            int height = bufferedImage.getHeight();

            if (width <= 0 || height <= 0) {
                return ValidationResult.failure("Invalid image dimensions (0x0).");
            }

            // All checks passed!
            return ValidationResult.success(width, height);

        } catch (IOException e) {
            return ValidationResult.failure("Error reading image data: " + e.getMessage());
        }
    }
}
