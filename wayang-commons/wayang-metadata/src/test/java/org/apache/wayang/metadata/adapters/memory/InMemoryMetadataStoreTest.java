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
import static org.junit.jupiter.api.Assertions.*;

class InMemoryMetadataStoreTest {
    @Test
    void storesIndependentPropertiesAndDatasets() {
        var store = new InMemoryMetadataStore();
        String count = MetadataKey.datasetKey("orders", DatasetProperty.ROW_COUNT);
        String schema = MetadataKey.datasetKey("orders", DatasetProperty.COLUMNS);
        String other = MetadataKey.datasetKey("customers", DatasetProperty.ROW_COUNT);
        store.put(count, 3L);
        store.put(schema, "[{\"name\":\"id\",\"type\":\"BIGINT\"}]");
        store.put(other, 7L);
        store.put(count, 4L);
        assertEquals(4L, store.get(count, Long.class).orElseThrow());
        assertEquals(7L, store.get(other, Long.class).orElseThrow());
        assertTrue(store.contains(schema));
        store.delete(count);
        assertTrue(store.get(count, Long.class).isEmpty());
        assertFalse(store.contains(count));
        assertTrue(store.contains(schema));
        assertTrue(new InMemoryMetadataStore().get(other, Long.class).isEmpty());
    }

    @Test
    void convertsBetweenCompatibleTypes() {
        var store = new InMemoryMetadataStore();
        store.put("int", 3);
        store.put("text", "12");
        store.put("list", java.util.List.of("a", "b"));
        assertEquals(3L, store.get("int", Long.class).orElseThrow());
        assertEquals(3.0, store.get("int", Double.class).orElseThrow());
        assertEquals("3", store.get("int", String.class).orElseThrow());
        assertEquals(12L, store.get("text", Long.class).orElseThrow());
        assertEquals(java.util.List.of("a", "b"), store.get("list", java.util.List.class).orElseThrow());
        assertThrows(IllegalArgumentException.class, () -> store.get("list", Long.class));
        assertThrows(IllegalArgumentException.class, () -> store.get("text", Boolean.class));
    }

    @Test
    void rejectsNullKeysAndValues() {
        var store = new InMemoryMetadataStore();
        assertThrows(NullPointerException.class, () -> store.put(null, "value"));
        assertThrows(NullPointerException.class, () -> store.put("key", null));
    }
}
