package com.supplyflow.core;

import java.io.*;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** File persistence with atomic writes, a rolling .bak copy and a restricted deserialization filter. */
public final class Store {
    private final Path dir;
    private final Path file;

    public Store(Path dir) {
        this.dir = dir;
        this.file = dir.resolve("supplyflow.dat");
        try {
            Files.createDirectories(dir);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot create data directory: " + dir, e);
        }
    }

    public Path dir() { return dir; }

    public Database load() {
        if (!Files.exists(file)) return new Database();
        try (ObjectInputStream in = new ObjectInputStream(new BufferedInputStream(Files.newInputStream(file)))) {
            in.setObjectInputFilter(ObjectInputFilter.Config.createFilter(
                    "com.supplyflow.core.**;java.util.*;java.lang.*;java.time.*;!*"));
            return (Database) in.readObject();
        } catch (Exception e) {
            try {
                Files.move(file, dir.resolve("supplyflow.corrupt-" + System.currentTimeMillis()));
            } catch (IOException ignored) { }
            return new Database();
        }
    }

    public synchronized void save(Database db) throws IOException {
        Path tmp = dir.resolve("supplyflow.tmp");
        try (ObjectOutputStream out = new ObjectOutputStream(new BufferedOutputStream(Files.newOutputStream(tmp)))) {
            out.writeObject(db);
        }
        if (Files.exists(file)) Files.copy(file, dir.resolve("supplyflow.bak"), StandardCopyOption.REPLACE_EXISTING);
        try {
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    public Path backup() throws IOException {
        Path b = dir.resolve("backups");
        Files.createDirectories(b);
        Path target = b.resolve("supplyflow-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")) + ".dat");
        Files.copy(file, target, StandardCopyOption.REPLACE_EXISTING);
        return target;
    }
}
