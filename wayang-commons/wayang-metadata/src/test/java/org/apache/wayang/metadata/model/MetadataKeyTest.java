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
        assertEquals("dataset.orders.columns", MetadataKey.datasetKey("orders", DatasetProperty.COLUMNS));
        assertEquals("dataset.file%3A%2F%2F%2Ftmp%2Fa+b%2Ecsv.row_count",
                MetadataKey.datasetKey("file:///tmp/a b.csv", DatasetProperty.ROW_COUNT));
        assertNotEquals(MetadataKey.datasetKey("a/b", DatasetProperty.ROW_COUNT),
                MetadataKey.datasetKey("a%2Fb", DatasetProperty.ROW_COUNT));
        assertNotEquals(MetadataKey.datasetKey("a b", DatasetProperty.ROW_COUNT),
                MetadataKey.datasetKey("a+b", DatasetProperty.ROW_COUNT));
        // Dots in the dataset ID must not be confused with the separator.
        assertEquals("dataset.a%2Eb.row_count", MetadataKey.datasetKey("a.b", DatasetProperty.ROW_COUNT));
    }

    @Test
    void rejectsInvalidComponents() {
        assertThrows(NullPointerException.class, () -> MetadataKey.datasetKey(null, DatasetProperty.ROW_COUNT));
        assertThrows(NullPointerException.class, () -> MetadataKey.datasetKey("orders", null));
        assertThrows(IllegalArgumentException.class, () -> MetadataKey.datasetKey("", DatasetProperty.ROW_COUNT));
    }
}
