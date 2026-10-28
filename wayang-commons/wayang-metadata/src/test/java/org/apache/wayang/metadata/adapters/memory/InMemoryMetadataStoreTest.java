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

import org.apache.wayang.metadata.model.MetadataKey;
import org.apache.wayang.metadata.model.MetadataTarget;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class InMemoryMetadataStoreTest {
    private final InMemoryMetadataStore store = new InMemoryMetadataStore();
    private final MetadataTarget target = () -> "dataset-a";
    private final MetadataKey<Long> key = new MetadataKey<>("rowCount", Long.class);

    @Test
    void shouldSupportLookupOverwriteAndRemovalById() {
        assertTrue(store.get(target, key).isEmpty());
        assertFalse(store.contains(target, key));
        assertDoesNotThrow(() -> store.delete(target, key));
        store.put(target, key, 10L);
        MetadataTarget sameId = () -> "dataset-a";
        MetadataKey<Long> sameKey = new MetadataKey<>("rowCount", Long.class);
        assertEquals(10L, store.get(sameId, sameKey).orElseThrow());
        assertTrue(store.contains(sameId, sameKey));
        store.put(sameId, sameKey, 20L);
        assertEquals(20L, store.get(target, key).orElseThrow());
        store.delete(sameId, sameKey);
        assertTrue(store.get(target, key).isEmpty());
    }

    @Test
    void shouldIsolateTargetsKeyTypesAndInstances() {
        MetadataTarget other = () -> "dataset-b";
        MetadataKey<String> textKey = new MetadataKey<>("rowCount", String.class);
        store.put(target, key, 10L);
        store.put(other, key, 20L);
        store.put(target, textKey, "unknown");
        store.delete(target, key);
        assertFalse(store.contains(target, key));
        assertEquals(20L, store.get(other, key).orElseThrow());
        assertEquals("unknown", store.get(target, textKey).orElseThrow());
        assertTrue(new InMemoryMetadataStore().get(other, key).isEmpty());
    }

    @Test
    void shouldRejectNullValues() {
        assertThrows(NullPointerException.class, () -> store.put(target, key, null));
        assertFalse(store.contains(target, key));
    }
}
