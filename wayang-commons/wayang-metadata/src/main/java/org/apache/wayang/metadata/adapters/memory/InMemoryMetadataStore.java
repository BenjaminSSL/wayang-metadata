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

import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Thread-safe, process-local key-value storage.
 * Each instance owns its entries; nothing is persisted. Values of any type are stored by reference.
 * Keys and values must be non-null.
 */
public final class InMemoryMetadataStore implements MetadataStore {

    private final ConcurrentMap<String, Object> entries = new ConcurrentHashMap<>();

    @Override
    public <T> Optional<T> get(String key, Class<T> type) {
        Objects.requireNonNull(type, "type");
        return Optional.ofNullable(entries.get(Objects.requireNonNull(key, "key")))
            .map(value -> MetadataValues.convert(key, value, type));
    }

    @Override
    public void put(String key, Object value) {
        entries.put(Objects.requireNonNull(key, "key"), Objects.requireNonNull(value, "value"));
    }

    @Override
    public void delete(String key) {
        entries.remove(key);
    }

    @Override
    public boolean contains(String key) {
        return entries.containsKey(key);
    }

    /**
     * Prints all entries to {@link System#out}. Intended for debugging.
     */
    public void print() {
        System.out.println(this);
    }

    /**
     * Lists all entries, one per line and sorted by key.
     */
    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder()
            .append("InMemoryMetadataStore (").append(entries.size()).append(" entries)");
        entries.entrySet().stream()
            .sorted(Map.Entry.comparingByKey())
            .forEach(entry -> sb.append("\n  ").append(entry.getKey())
                .append(" = ").append(entry.getValue()));
        return sb.toString();
    }
}
