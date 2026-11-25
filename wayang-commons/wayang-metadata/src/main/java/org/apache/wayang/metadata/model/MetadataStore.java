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
package org.apache.wayang.metadata.model;

import java.util.Optional;


public interface MetadataStore {

    <T> Optional<T> get(String key, Class<T> type);

    void put(String key, Object value);

    void delete(String key);

    boolean contains(String key);

    default <T> Optional<T> get(String datasetId, DatasetProperty<T> property) {
        return this.get(MetadataKey.datasetKey(datasetId, property), property.type());
    }

    default <T> void put(String datasetId, DatasetProperty<T> property, T value) {
        this.put(MetadataKey.datasetKey(datasetId, property), value);
    }

    default void delete(String datasetId, DatasetProperty<?> property) {
        this.delete(MetadataKey.datasetKey(datasetId, property));
    }

    default boolean contains(String datasetId, DatasetProperty<?> property) {
        return this.contains(MetadataKey.datasetKey(datasetId, property));
    }
}
