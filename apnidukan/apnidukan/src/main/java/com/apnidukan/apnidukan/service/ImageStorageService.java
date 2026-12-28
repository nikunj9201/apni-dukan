package com.apnidukan.apnidukan.service;

import com.apnidukan.apnidukan.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.ImageOutputStream;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class ImageStorageService {
    private static final Logger LOGGER = LoggerFactory.getLogger(ImageStorageService.class);
    public static final long MAX_FILE_SIZE_BYTES = 5 * 1024 * 1024;
    private static final long MAX_PIXEL_COUNT = 20_000_000L;
    private static final int[] MAX_EDGE_BY_VARIANT = {320, 960, 1600};
    private static final String JPEG_CONTENT_TYPE = "image/jpeg";
    private static final String CACHE_CONTROL = "public, max-age=31536000, immutable";

    private final StorageService storageService;

    public ImageStorageService(StorageService storageService) {
        this.storageService = storageService;
    }

    public StoredImage store(String prefix, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw invalidImage("An image file is required");
        }
        if (file.getSize() > MAX_FILE_SIZE_BYTES) {
            throw invalidImage("Image size must not exceed 5 MB");
        }

        byte[] input;
        BufferedImage decoded;
        try {
            input = file.getBytes();
            if (input.length > MAX_FILE_SIZE_BYTES) {
                throw invalidImage("Image size must not exceed 5 MB");
            }
            decoded = decode(input, file.getContentType());
        } catch (IOException exception) {
            throw invalidImage("The uploaded image could not be decoded");
        }
        String base = prefix + "/" + UUID.randomUUID();
        List<String> uploadedKeys = new ArrayList<>();
        String thumbnailKey = base + "/thumbnail.jpg";
        String mediumKey = base + "/medium.jpg";
        String largeKey = base + "/large.jpg";
        try {
            byte[] thumbnail = encodeJpeg(resize(decoded, MAX_EDGE_BY_VARIANT[0]));
            storageService.upload(thumbnailKey, thumbnail, JPEG_CONTENT_TYPE, CACHE_CONTROL);
            uploadedKeys.add(thumbnailKey);

            byte[] medium = encodeJpeg(resize(decoded, MAX_EDGE_BY_VARIANT[1]));
            storageService.upload(mediumKey, medium, JPEG_CONTENT_TYPE, CACHE_CONTROL);
            uploadedKeys.add(mediumKey);

            BufferedImage largeImage = resize(decoded, MAX_EDGE_BY_VARIANT[2]);
            byte[] large = encodeJpeg(largeImage);
            storageService.upload(largeKey, large, JPEG_CONTENT_TYPE, CACHE_CONTROL);
            uploadedKeys.add(largeKey);
            return new StoredImage(thumbnailKey, mediumKey, largeKey, JPEG_CONTENT_TYPE,
                    large.length, largeImage.getWidth(), largeImage.getHeight());
        } catch (RuntimeException failure) {
            cleanupUploaded(uploadedKeys, failure);
            throw failure;
        } catch (IOException exception) {
            IllegalStateException failure = new IllegalStateException("Unable to create image variants", exception);
            cleanupUploaded(uploadedKeys, failure);
            throw failure;
        }
    }

    public void delete(StoredImage image) {
        List<String> keys = new ArrayList<>();
        addIfPresent(keys, image.thumbnailKey());
        addIfPresent(keys, image.mediumKey());
        addIfPresent(keys, image.largeKey());
        deleteKeys(keys);
    }

    public void deleteKeys(List<String> keys) {
        RuntimeException failure = null;
        for (String key : keys) {
            if (key == null || key.isBlank()) {
                continue;
            }
            try {
                storageService.delete(key);
            } catch (RuntimeException exception) {
                if (failure == null) {
                    failure = exception;
                } else {
                    failure.addSuppressed(exception);
                }
            }
        }
        if (failure != null) {
            throw failure;
        }
    }

    public String url(String key) {
        return key == null || key.isBlank() ? null : storageService.downloadUrl(key);
    }

    public String urlOrLegacy(String key, String legacyUrl) {
        return key == null || key.isBlank() ? legacyUrl : url(key);
    }

    private BufferedImage decode(byte[] input, String declaredContentType) throws IOException {
        try (ImageInputStream imageInput = ImageIO.createImageInputStream(new ByteArrayInputStream(input))) {
            if (imageInput == null) {
                throw invalidImage("Unsupported image format");
            }
            Iterator<ImageReader> readers = ImageIO.getImageReaders(imageInput);
            if (!readers.hasNext()) {
                throw invalidImage("Only JPEG and PNG images are supported");
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(imageInput, true, true);
                String format = reader.getFormatName().toLowerCase(Locale.ROOT);
                String actualType = switch (format) {
                    case "jpg", "jpeg" -> "image/jpeg";
                    case "png" -> "image/png";
                    default -> throw invalidImage("Only JPEG and PNG images are supported");
                };
                if (declaredContentType != null && !declaredContentType.isBlank()
                        && !"application/octet-stream".equalsIgnoreCase(declaredContentType)
                        && !actualType.equalsIgnoreCase(declaredContentType)) {
                    throw invalidImage("Declared content type does not match the image data");
                }
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width <= 0 || height <= 0 || width > 8000 || height > 8000
                        || (long) width * height > MAX_PIXEL_COUNT) {
                    throw invalidImage("Image dimensions exceed the supported limit");
                }
                BufferedImage decoded = reader.read(0);
                if (decoded == null) {
                    throw invalidImage("Unsupported or corrupt image data");
                }
                return decoded;
            } finally {
                reader.dispose();
            }
        }
    }

    private BufferedImage resize(BufferedImage source, int maxEdge) {
        double scale = Math.min(1.0, (double) maxEdge / Math.max(source.getWidth(), source.getHeight()));
        int width = Math.max(1, (int) Math.round(source.getWidth() * scale));
        int height = Math.max(1, (int) Math.round(source.getHeight() * scale));
        BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = result.createGraphics();
        try {
            graphics.setColor(java.awt.Color.WHITE);
            graphics.fillRect(0, 0, width, height);
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            graphics.drawImage(source, 0, 0, width, height, null);
        } finally {
            graphics.dispose();
        }
        return result;
    }

    private byte[] encodeJpeg(BufferedImage image) throws IOException {
        Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("jpeg");
        if (!writers.hasNext()) {
            throw new IOException("JPEG encoder is unavailable");
        }
        ImageWriter writer = writers.next();
        try (ByteArrayOutputStream bytes = new ByteArrayOutputStream();
             ImageOutputStream output = ImageIO.createImageOutputStream(bytes)) {
            writer.setOutput(output);
            ImageWriteParam parameters = writer.getDefaultWriteParam();
            if (parameters.canWriteCompressed()) {
                parameters.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                parameters.setCompressionQuality(0.78f);
            }
            writer.write(null, new IIOImage(image, null, null), parameters);
            output.flush();
            return bytes.toByteArray();
        } finally {
            writer.dispose();
        }
    }

    private void cleanupUploaded(List<String> keys, RuntimeException originalFailure) {
        try {
            deleteKeys(keys);
        } catch (RuntimeException cleanupFailure) {
            LOGGER.error("Unable to clean up partially uploaded R2 image variants", cleanupFailure);
            originalFailure.addSuppressed(cleanupFailure);
        }
    }

    private void addIfPresent(List<String> keys, String key) {
        if (key != null && !key.isBlank()) {
            keys.add(key);
        }
    }

    private ApiException invalidImage(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "INVALID_IMAGE", message);
    }

    public record StoredImage(String thumbnailKey, String mediumKey, String largeKey,
                              String contentType, long fileSize, int width, int height) {
    }
}
