package com.dbu.noncafe.registration;

import com.dbu.noncafe.common.ApiException;
import com.dbu.noncafe.common.ErrorCode;
import com.dbu.noncafe.config.AppProperties;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

/**
 * Validates uploads by their CONTENT, never by file name or the browser's Content-Type alone:
 * size limit, real file signature (PDF/JPEG/PNG only), consistent declared type, PDF active-content check,
 * image size limit (decompression-bomb guard). The original file name is only sanitised for display and never used on disk.
 * NOT included: antivirus scanning. For production, add ClamAV (or the university's scanner) before storage.
 */
@Component
public class FileInspector {
    public enum Type {
        PDF("application/pdf"), JPEG("image/jpeg"), PNG("image/png");
        public final String mime;
        Type(String mime) { this.mime = mime; }
    }

    public record Inspected(Type type, byte[] bytes, String sha256, String displayName) {}

    private static final Pattern PDF_ACTIVE =
            Pattern.compile("/(JavaScript|JS|Launch|EmbeddedFile|RichMedia|XFA)(?![A-Za-z])");
    private static final long MAX_PIXELS = 40_000_000L;

    private final long maxBytes;
    private final int maxFiles;

    public FileInspector(AppProperties props) {
        this.maxBytes = props.uploads().maxFileBytes();
        this.maxFiles = props.uploads().maxFiles();
    }

    public List<Inspected> inspectAll(List<MultipartFile> files) {
        List<MultipartFile> real = files == null ? List.of() : files.stream().filter(f -> f != null && !f.isEmpty()).toList();
        if (real.isEmpty()) {
            throw reject("At least one document is required.");
        }
        if (real.size() > maxFiles) {
            throw reject("Too many documents.");
        }
        List<Inspected> out = new ArrayList<>();
        for (MultipartFile f : real) {
            out.add(inspect(f));
        }
        return out;
    }

    public Inspected inspect(MultipartFile file) {
        if (file.getSize() > maxBytes) {
            throw reject("A document is too large.");
        }
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw reject("A document could not be read.");
        }
        if (bytes.length == 0 || bytes.length > maxBytes) {
            throw reject("A document is empty or too large.");
        }
        Type type = detect(bytes);
        String declared = file.getContentType();
        if (declared != null && !declared.isBlank() && !declared.equalsIgnoreCase("application/octet-stream")
                && !declared.toLowerCase(Locale.ROOT).startsWith(type.mime)) {
            throw reject("The file type does not match its content.");
        }
        if (type == Type.PDF) {
            checkPdf(bytes);
        } else {
            checkImage(bytes, type);
        }
        return new Inspected(type, bytes, sha256(bytes), displayName(file.getOriginalFilename(), type));
    }

    static Type detect(byte[] b) {
        if (b.length >= 5 && b[0] == '%' && b[1] == 'P' && b[2] == 'D' && b[3] == 'F' && b[4] == '-') {
            return Type.PDF;
        }
        if (b.length >= 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) {
            return Type.JPEG;
        }
        byte[] png = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A};
        if (b.length >= 8) {
            boolean ok = true;
            for (int i = 0; i < 8; i++) {
                ok &= b[i] == png[i];
            }
            if (ok) {
                return Type.PNG;
            }
        }
        throw reject("Only PDF, JPG and PNG files are accepted.");
    }

    private static void checkPdf(byte[] bytes) {
        String s = new String(bytes, StandardCharsets.ISO_8859_1);
        String tail = s.substring(Math.max(0, s.length() - 2048));
        if (!tail.contains("%%EOF")) {
            throw reject("The PDF appears to be damaged.");
        }
        if (PDF_ACTIVE.matcher(s).find()) {
            throw reject("PDF files with scripts or embedded files are not accepted.");
        }
    }

    private static void checkImage(byte[] bytes, Type type) {
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext()) {
                throw reject("The image could not be read.");
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(in);
                String format = reader.getFormatName().toLowerCase(Locale.ROOT);
                boolean formatOk = type == Type.JPEG ? (format.contains("jpeg") || format.contains("jpg")) : format.contains("png");
                long w = reader.getWidth(0);
                long h = reader.getHeight(0);
                if (!formatOk || w <= 0 || h <= 0 || w * h > MAX_PIXELS) {
                    throw reject("The image is not acceptable.");
                }
            } finally {
                reader.dispose();
            }
        } catch (IOException | RuntimeException e) {
            if (e instanceof ApiException api) {
                throw api;
            }
            throw reject("The image could not be read.");
        }
    }

    static String displayName(String original, Type type) {
        String n = original == null ? "" : original;
        n = n.substring(Math.max(n.lastIndexOf('/'), n.lastIndexOf('\\')) + 1);
        n = n.replaceAll("[^A-Za-z0-9._ -]", "_").trim();
        if (n.length() > 100) {
            n = n.substring(n.length() - 100);
        }
        return n.isBlank() ? "document." + type.name().toLowerCase(Locale.ROOT) : n;
    }

    private static String sha256(byte[] b) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(b));
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static ApiException reject(String message) {
        return new ApiException(ErrorCode.FILE_REJECTED, message);
    }
}
