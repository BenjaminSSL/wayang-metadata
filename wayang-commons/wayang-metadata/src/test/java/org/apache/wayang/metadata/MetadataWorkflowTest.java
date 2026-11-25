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
package org.apache.wayang.metadata;

import org.apache.wayang.metadata.adapters.memory.InMemoryMetadataStore;
import org.apache.wayang.metadata.model.DatasetProperty;
import org.apache.wayang.metadata.model.MetadataKey;
import org.apache.wayang.metadata.model.MetadataStore;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

class MetadataWorkflowTest {
    @TempDir
    Path directory;

    @Test
    void collectsAndRetrievesStatisticsForCsvDataset() throws Exception {
        Path csv = directory.resolve("orders.csv");
        Files.writeString(csv, "id,amount\n1,25\n2,50\n3,75\n");
        MetadataStore store = new InMemoryMetadataStore();
        String datasetId = csv.toUri().toString();
        long rowCount;
        try (var lines = Files.lines(csv)) {
            rowCount = lines.skip(1).count();
        }
        store.put(datasetId, DatasetProperty.ROW_COUNT, rowCount);
        store.put(datasetId, DatasetProperty.SIZE_BYTES, Files.size(csv));
        assertEquals(3L, store.get(datasetId, DatasetProperty.ROW_COUNT, Long.class).orElseThrow());
        assertEquals(Files.size(csv), store.get(datasetId, DatasetProperty.SIZE_BYTES, Long.class).orElseThrow());
        assertTrue(store.get(datasetId, DatasetProperty.AVERAGE_ROW_SIZE_BYTES, Double.class).isEmpty());
        assertTrue(store.contains(MetadataKey.datasetKey(datasetId, DatasetProperty.ROW_COUNT)));
        store.delete(datasetId, DatasetProperty.ROW_COUNT);
        assertFalse(store.contains(datasetId, DatasetProperty.ROW_COUNT));
    }
}
