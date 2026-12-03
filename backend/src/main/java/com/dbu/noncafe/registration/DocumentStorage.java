package com.dbu.noncafe.registration;

import com.dbu.noncafe.config.AppProperties;
import com.dbu.noncafe.crypto.FieldCipher;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Protected storage: files live OUTSIDE any web-served folder, under random names, encrypted with AES-GCM
 * (key from DATA_ENCRYPTION_KEY, record id bound as AAD). The only way to read one is through a role- and
 * ownership-checked, audited endpoint. Mount the directory on a dedicated volume with backups.
 */
@Component
public class DocumentStorage {
    private static final Logger log = LoggerFactory.getLogger(DocumentStorage.class);
    private final Path root;
    private final FieldCipher cipher;

    public DocumentStorage(AppProperties props, FieldCipher cipher) {
        this.cipher = cipher;
        this.root = Path.of(props.uploads().dir()).toAbsolutePath().normalize();
        try {
            Files.createDirectories(root);
            try {
                Files.setPosixFilePermissions(root, PosixFilePermissions.fromString("rwx------"));
            } catch (UnsupportedOperationException ignored) {
                // not a POSIX file system (e.g. Windows): rely on OS permissions
            }
        } catch (IOException e) {
            throw new IllegalStateException("Cannot create uploads directory " + root, e);
        }
    }

    /** @return the random stored name (never derived from user input) */
    public String store(UUID documentId, byte[] plain) {
        String name = UUID.randomUUID() + ".enc";
        try {
            Files.write(resolve(name), cipher.encrypt(plain, documentId.toString()), StandardOpenOption.CREATE_NEW);
        } catch (IOException e) {
            throw new IllegalStateException("Could not store a document", e);
        }
        return name;
    }

    public byte[] load(String storedName, UUID documentId) {
        try {
            return cipher.decrypt(Files.readAllBytes(resolve(storedName)), documentId.toString());
        } catch (IOException e) {
            throw new IllegalStateException("Could not read a stored document", e);
        }
    }

    public void deleteQuietly(String storedName) {
        try {
            Files.deleteIfExists(resolve(storedName));
        } catch (IOException | RuntimeException e) {
            log.warn("Could not delete an orphaned upload");
        }
    }

    private Path resolve(String storedName) {
        Path p = root.resolve(storedName).normalize();
        if (!p.startsWith(root) || !storedName.matches("[0-9a-f-]{36}\\.enc")) { // path-traversal guard
            throw new IllegalArgumentException("Invalid stored name");
        }
        return p;
    }
}
