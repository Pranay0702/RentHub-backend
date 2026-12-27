package com.rentHub.shared.service;

import com.rentHub.shared.exception.BadRequestException;
import net.coobird.thumbnailator.Thumbnails;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Iterator;
import java.util.concurrent.Semaphore;

/**
 * Re-saves photos as JPEG at a sensible size. This keeps pages light and also removes hidden data,
 * such as the GPS position a phone stores in every photo.
 */
final class ImageProcessor {

    static final int SMALL = 640;
    private static final long MAX_PIXELS = 60_000_000L;
    /** Decoding needs a lot of memory, so only a few photos are handled at the same time. */
    private static final Semaphore SLOTS = new Semaphore(2);

    static {
        System.setProperty("thumbnailator.conserveMemoryWorkaround", "true");
        ImageIO.setUseCache(false);
    }

    private ImageProcessor() {}

    static void save(Path source, Path target, int maxSide) {
        SLOTS.acquireUninterruptibly();
        try {
            int[] size = readSize(source);
            BufferedImage image = Thumbnails.of(source.toFile())
                    .size(Math.min(maxSide, Math.max(size[0], size[1])), Math.min(maxSide, Math.max(size[0], size[1])))
                    .addFilter(ImageProcessor::onWhite)
                    .asBufferedImage();
            Files.createDirectories(target.getParent());
            Thumbnails.of(image).scale(1).outputFormat("jpg").outputQuality(0.82).toFile(target.toFile());
        } catch (IOException | IllegalArgumentException | IndexOutOfBoundsException ex) {
            throw new BadRequestException("This photo could not be read. Please try another file");
        } finally {
            SLOTS.release();
        }
    }

    /** Reads only the header: a tiny file can claim a huge size to use up the server's memory. */
    private static int[] readSize(Path source) throws IOException {
        try (ImageInputStream in = ImageIO.createImageInputStream(source.toFile())) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext()) throw new IOException("Unknown image");
            ImageReader reader = readers.next();
            try {
                reader.setInput(in, true, true);
                int width = reader.getWidth(0), height = reader.getHeight(0);
                if ((long) width * height > MAX_PIXELS) {
                    throw new BadRequestException("This photo is too large. Please use one under 60 megapixels");
                }
                return new int[]{width, height};
            } finally {
                reader.dispose();
            }
        }
    }

    /** JPEG has no transparency; without this, clear areas of a PNG turn black. */
    private static BufferedImage onWhite(BufferedImage image) {
        if (!image.getColorModel().hasAlpha()) return image;
        BufferedImage flat = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_RGB);
        var g = flat.createGraphics();
        g.drawImage(image, 0, 0, Color.WHITE, null);
        g.dispose();
        return flat;
    }
}
