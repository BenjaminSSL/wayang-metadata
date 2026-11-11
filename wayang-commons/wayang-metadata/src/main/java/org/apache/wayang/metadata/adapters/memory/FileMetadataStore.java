/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements. See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership. The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License. You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied. See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package org.apache.wayang.metadata.adapters.memory;

import org.apache.wayang.metadata.model.MetadataStore;
import org.apache.wayang.metadata.model.MetadataValues;

import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Objects;
import java.util.Optional;
import java.util.Properties;

/**
 * A local, file-backed store using UTF-8 Java properties. Values are stored as text and converted back
 * to the requested type on {@link #get(String, Class)}.
 * Each mutation replaces the file atomically before updating the in-memory snapshot.
 * Thread-safe within one instance; use only one instance/process per file.
 * External file changes are read only when constructing a new instance.
 * I/O failures are reported as {@link UncheckedIOException}.
 */
public final class FileMetadataStore implements MetadataStore {
    private final Path file;
    private Properties entries = new Properties();

    public FileMetadataStore(Path file) {
        this.file = Objects.requireNonNull(file, "file").toAbsolutePath().normalize();
        if (Files.exists(this.file)) {
            try (Reader reader = Files.newBufferedReader(this.file, StandardCharsets.UTF_8)) {
                entries.load(reader);
            } catch (IOException e) {
                throw new UncheckedIOException("Cannot load metadata from " + this.file, e);
            }
        }
    }

    @Override
    public synchronized <T> Optional<T> get(String key, Class<T> type) {
        Objects.requireNonNull(type, "type");
        return Optional.ofNullable(entries.getProperty(Objects.requireNonNull(key, "key")))
                .map(value -> MetadataValues.convert(key, value, type));
    }

    /**
     * Stores a value as text. Supported types are listed in {@link MetadataValues#TEXT_TYPES}.
     *
     * @throws IllegalArgumentException if the value has an unsupported type
     */
    @Override
    public synchronized void put(String key, Object value) {
        Objects.requireNonNull(key, "key");
        String text = MetadataValues.toText(key, Objects.requireNonNull(value, "value"));
        Properties updated = new Properties();
        updated.putAll(entries);
        updated.setProperty(key, text);
        persist(updated);
        entries = updated;
    }

    @Override
    public synchronized void delete(String key) {
        Objects.requireNonNull(key, "key");
        if (!entries.containsKey(key)) return;
        Properties updated = new Properties();
        updated.putAll(entries);
        updated.remove(key);
        persist(updated);
        entries = updated;
    }

    @Override
    public synchronized boolean contains(String key) {
        return entries.containsKey(Objects.requireNonNull(key, "key"));
    }

    private void persist(Properties updated) {
        Path temporary = null;
        try {
            Files.createDirectories(file.getParent());
            temporary = Files.createTempFile(file.getParent(), ".wayang-metadata-", ".tmp");
            try (Writer writer = Files.newBufferedWriter(temporary, StandardCharsets.UTF_8)) {
                updated.store(writer, "Wayang dataset metadata");
            }
            Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot save metadata to " + file, e);
        } finally {
            if (temporary != null) {
                try {
                    Files.deleteIfExists(temporary);
                } catch (IOException ignored) {
                    // Preserve the original write failure, if any.
                }
            }
        }
    }

    public void print() {
        System.out.println(this);
    }

    @Override
    public synchronized String toString() {
        StringBuilder sb = new StringBuilder("FileMetadataStore (")
                .append(entries.size()).append(" entries, ").append(file).append(")");
        entries.stringPropertyNames().stream().sorted()
                .forEach(key -> sb.append("\n  ").append(key).append(" = ").append(entries.getProperty(key)));
        return sb.toString();
    }
}
