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
import org.apache.wayang.metadata.model.MetadataStore;
import org.apache.wayang.metadata.model.MetadataTarget;

import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Thread-safe, process-local storage indexed by target ID and typed key.
 * Each instance owns its entries; nothing is persisted. Values are stored by reference.
 * Targets, target IDs, keys and values must be non-null.
 */
public final class InMemoryMetadataStore implements MetadataStore {

    private final ConcurrentMap<EntryKey, Object> entries = new ConcurrentHashMap<>();

    @Override
    public <T> Optional<T> get(MetadataTarget target, MetadataKey<T> key) {
        return Optional.ofNullable(key.type().cast(entries.get(entryKey(target, key))));
    }

    @Override
    public <T> void put(MetadataTarget target, MetadataKey<T> key, T value) {
        entries.put(entryKey(target, key), key.type().cast(Objects.requireNonNull(value, "value")));
    }

    @Override
    public void delete(MetadataTarget target, MetadataKey<?> key) {
        entries.remove(entryKey(target, key));
    }

    @Override
    public boolean contains(MetadataTarget target, MetadataKey<?> key) {
        return entries.containsKey(entryKey(target, key));
    }

    private static EntryKey entryKey(MetadataTarget target, MetadataKey<?> key) {
        return new EntryKey(
            Objects.requireNonNull(target.id(), "target.id"),
            Objects.requireNonNull(key, "key")
        );
    }

    private record EntryKey(String targetId, MetadataKey<?> key) {}
}
