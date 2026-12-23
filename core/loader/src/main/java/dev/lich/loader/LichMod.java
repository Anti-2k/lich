package dev.lich.loader;

import java.io.IOException;
import java.io.InputStream;
import java.net.MalformedURLException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** A Lich mod Lich found: its descriptor and where it came from (a jar, or a directory in development). */
public record LichMod(ModDescriptor descriptor, Path source) {
    public String id() {
        return descriptor.id();
    }

    public URL url() {
        try {
            return source.toUri().toURL();
        } catch (MalformedURLException e) {
            throw new IllegalStateException("Bad mod path " + source, e);
        }
    }

    /** The file {@code path} of the mod's jar or directory, or {@code null} if it has none. */
    public byte[] read(String path) throws IOException {
        if (Files.isDirectory(source)) {
            Path file = source.resolve(path);
            return Files.isRegularFile(file) ? Files.readAllBytes(file) : null;
        }
        try (ZipFile zip = new ZipFile(source.toFile())) {
            ZipEntry entry = zip.getEntry(path);
            if (entry == null) {
                return null;
            }
            try (InputStream in = zip.getInputStream(entry)) {
                return in.readAllBytes();
            }
        }
    }

    @Override
    public String toString() {
        return descriptor.id() + " " + descriptor.version() + " (" + source.getFileName() + ")";
    }
}
