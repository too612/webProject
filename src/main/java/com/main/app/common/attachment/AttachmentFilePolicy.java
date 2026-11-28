package com.main.app.common.attachment;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;

import org.springframework.http.HttpStatus;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

public final class AttachmentFilePolicy {
    public static final long MAX_FILE_SIZE = 20L * 1024 * 1024;
    public static final Set<String> IMAGES = Set.of("jpg", "jpeg", "png", "gif", "webp");
    public static final Set<String> DOCUMENTS_AND_IMAGES =
            Set.of("jpg", "jpeg", "png", "gif", "pdf", "doc", "docx", "hwp");
    public static final Set<String> NOTICE_FILES = Set.of("jpg", "jpeg", "png", "pdf");

    private AttachmentFilePolicy() {}

    public static void validate(List<MultipartFile> files, Set<String> allowedExtensions) {
        if (files == null) return;
        for (MultipartFile file : files) {
            if (file == null || file.isEmpty()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "빈 파일은 업로드할 수 없습니다.");
            }
            if (file.getSize() > MAX_FILE_SIZE) {
                throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "파일은 20MB 이하만 업로드할 수 있습니다.");
            }
            String name = file.getOriginalFilename();
            int dot = name == null ? -1 : name.lastIndexOf('.');
            String extension = dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
            if (!allowedExtensions.contains(extension)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "허용되지 않은 파일 확장자입니다.");
            }
            try (var input = file.getInputStream()) {
                if (!matchesHeader(extension, input.readNBytes(20), file.getSize())) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "파일 확장자와 내용이 일치하지 않습니다.");
                }
            } catch (IOException exception) {
                throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "파일을 확인하지 못했습니다.", exception);
            }
            if (Set.of("jpg", "jpeg", "png", "gif").contains(extension)) {
                validateImage(file, extension);
            }
        }
    }

    private static void validateImage(MultipartFile file, String extension) {
        try (var input = file.getInputStream(); var image = new MemoryCacheImageInputStream(input)) {
            var readers = ImageIO.getImageReaders(image);
            if (!readers.hasNext()) throw invalidImage();
            var reader = readers.next();
            try {
                reader.setInput(image, true, true);
                String actual = reader.getFormatName().toLowerCase(Locale.ROOT);
                if (!(actual.equals(extension) || (extension.equals("jpg") && actual.equals("jpeg")))) {
                    throw invalidImage();
                }
                long pixels = (long) reader.getWidth(0) * reader.getHeight(0);
                if (pixels <= 0 || pixels > 20_000_000L || reader.read(0) == null) throw invalidImage();
            } finally {
                reader.dispose();
            }
        } catch (IOException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "이미지 파일이 손상되었습니다.", exception);
        }
    }

    private static ResponseStatusException invalidImage() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "이미지 파일이 올바르지 않거나 해상도가 너무 큽니다.");
    }

    private static boolean matchesHeader(String extension, byte[] header, long size) {
        return switch (extension) {
            case "jpg", "jpeg" -> startsWith(header, (byte) 0xff, (byte) 0xd8, (byte) 0xff);
            case "png" -> startsWith(header, (byte) 0x89, (byte) 'P', (byte) 'N', (byte) 'G',
                    (byte) 0x0d, (byte) 0x0a, (byte) 0x1a, (byte) 0x0a);
            case "gif" -> startsWithText(header, "GIF87a") || startsWithText(header, "GIF89a");
            case "webp" -> header.length >= 20 && startsWithText(header, "RIFF")
                    && new String(header, 8, 4, StandardCharsets.US_ASCII).equals("WEBP")
                    && Set.of("VP8 ", "VP8L", "VP8X").contains(
                            new String(header, 12, 4, StandardCharsets.US_ASCII))
                    && Integer.toUnsignedLong(java.nio.ByteBuffer.wrap(header, 4, 4)
                            .order(java.nio.ByteOrder.LITTLE_ENDIAN).getInt()) + 8 == size;
            case "pdf" -> startsWithText(header, "%PDF-");
            case "docx" -> startsWith(header, (byte) 'P', (byte) 'K', (byte) 3, (byte) 4);
            case "doc", "hwp" -> startsWith(header, (byte) 0xd0, (byte) 0xcf, (byte) 0x11, (byte) 0xe0,
                    (byte) 0xa1, (byte) 0xb1, (byte) 0x1a, (byte) 0xe1);
            default -> false;
        };
    }

    private static boolean startsWithText(byte[] actual, String expected) {
        return startsWith(actual, expected.getBytes(StandardCharsets.US_ASCII));
    }

    private static boolean startsWith(byte[] actual, byte... expected) {
        return actual.length >= expected.length
                && Arrays.equals(actual, 0, expected.length, expected, 0, expected.length);
    }
}
