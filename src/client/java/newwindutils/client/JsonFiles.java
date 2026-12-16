package newwindutils.client;

import java.io.IOException;
import java.nio.file.*;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.LoggerFactory;

public final class JsonFiles {
    private static final Set<Path> blocked = ConcurrentHashMap.newKeySet();

    private JsonFiles() {}

    public static void preserve(Path file) {
        try {
            Path backup = Files.createTempFile(file.getParent(), file.getFileName() + ".", ".bak");
            Files.copy(file, backup, StandardCopyOption.REPLACE_EXISTING);
            LoggerFactory.getLogger("newwindutils").warn("Saved unreadable data at {}", backup);
        } catch (IOException e) {
            blocked.add(file);
            LoggerFactory.getLogger("newwindutils").error("Backup failed. Writes disabled for {}", file, e);
        }
    }

    public static void write(Path file, String json) throws IOException {
        if (blocked.contains(file)) throw new IOException("Original file has no recovery copy");
        Files.createDirectories(file.getParent());
        Path tmp = Files.createTempFile(file.getParent(), file.getFileName() + ".", ".tmp");
        try {
            Files.writeString(tmp, json);
            try {
                Files.move(tmp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(tmp);
        }
    }
}
