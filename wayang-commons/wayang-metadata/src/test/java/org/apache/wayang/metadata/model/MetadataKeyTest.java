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

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MetadataKeyTest {
    @Test
    void encodesDatasetIdsAndPreservesDottedProperties() {
        assertEquals("dataset/orders/schema.columns", MetadataKey.datasetKey("orders", "schema.columns"));
        assertEquals("dataset/file%3A%2F%2F%2Ftmp%2Fa+b.csv/row_count",
                MetadataKey.datasetKey("file:///tmp/a b.csv", "row_count"));
        assertNotEquals(MetadataKey.datasetKey("a/b", "row_count"),
                MetadataKey.datasetKey("a%2Fb", "row_count"));
        assertNotEquals(MetadataKey.datasetKey("a b", "row_count"),
                MetadataKey.datasetKey("a+b", "row_count"));
    }

    @Test
    void rejectsInvalidComponents() {
        assertThrows(NullPointerException.class, () -> MetadataKey.datasetKey(null, "row_count"));
        assertThrows(NullPointerException.class, () -> MetadataKey.datasetKey("orders", null));
        assertThrows(IllegalArgumentException.class, () -> MetadataKey.datasetKey("", "row_count"));
        assertThrows(IllegalArgumentException.class, () -> MetadataKey.datasetKey("orders", ""));
        assertThrows(IllegalArgumentException.class, () -> MetadataKey.datasetKey("orders", "a/b"));
    }
}
