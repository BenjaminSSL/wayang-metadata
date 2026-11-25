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

import org.apache.wayang.metadata.model.DatasetProperty;
import org.apache.wayang.metadata.model.MetadataKey;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

class FileMetadataStoreTest {
    @TempDir
    Path directory;

    @Test
    void persistsUpdatesAndDeletesAcrossInstances() {
        Path file = directory.resolve("nested/metadata.properties");
        var store = new FileMetadataStore(file);
        String key = MetadataKey.datasetKey("file:///orders.csv", DatasetProperty.ROW_COUNT);
        assertFalse(store.contains(key));
        store.put(key, 3L);
        store.put("schema.columns", "[{\"name\":\"日本語\"}]\n=:\\");
        var reloaded = new FileMetadataStore(file);
        assertEquals(3L, reloaded.get(key, Long.class).orElseThrow());
        assertEquals(store.get("schema.columns", String.class), reloaded.get("schema.columns", String.class));
        reloaded.put(key, 4L);
        assertEquals(4L, new FileMetadataStore(file).get(key, Long.class).orElseThrow());
        reloaded.delete(key);
        assertTrue(new FileMetadataStore(file).get(key, Long.class).isEmpty());
        assertTrue(new FileMetadataStore(file).contains("schema.columns"));
    }

    @Test
    void readsTypedValuesAfterReload() {
        Path file = directory.resolve("metadata.properties");
        var store = new FileMetadataStore(file);
        store.put("long", 42L);
        store.put("int", 7);
        store.put("double", 2.5);
        store.put("bool", true);
        var reloaded = new FileMetadataStore(file);
        assertEquals(42L, reloaded.get("long", Long.class).orElseThrow());
        assertEquals(7, reloaded.get("int", Integer.class).orElseThrow());
        assertEquals(2.5, reloaded.get("double", Double.class).orElseThrow());
        assertTrue(reloaded.get("bool", Boolean.class).orElseThrow());
        assertEquals("42", reloaded.get("long", String.class).orElseThrow());
        assertThrows(IllegalArgumentException.class, () -> reloaded.get("double", Long.class));
        assertThrows(IllegalArgumentException.class, () -> reloaded.get("bool", Integer.class));
    }

    @Test
    void rejectsValuesThatCannotBeStoredAsText() {
        var store = new FileMetadataStore(directory.resolve("metadata.properties"));
        assertThrows(IllegalArgumentException.class, () -> store.put("key", java.util.List.of("a")));
        assertFalse(store.contains("key"));
    }

    @Test
    void failedWritePreservesPreviousSnapshotAndFile() throws Exception {
        Path parent = directory.resolve("parent");
        Files.writeString(parent, "not a directory");
        var store = new FileMetadataStore(parent.resolve("metadata.properties"));
        assertThrows(UncheckedIOException.class, () -> store.put("key", "value"));
        assertFalse(store.contains("key"));
        assertEquals("not a directory", Files.readString(parent));
    }

    @Test
    void rejectsNullValuesAndUnreadableFiles() {
        var store = new FileMetadataStore(directory.resolve("metadata.properties"));
        assertThrows(NullPointerException.class, () -> store.put("key", null));
        assertThrows(NullPointerException.class, () -> store.get(null, String.class));
        assertThrows(UncheckedIOException.class, () -> new FileMetadataStore(directory));
    }
}
