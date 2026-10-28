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
import org.apache.wayang.metadata.model.MetadataKey;
import org.apache.wayang.metadata.model.MetadataStore;
import org.apache.wayang.metadata.model.MetadataTarget;
import org.apache.wayang.metadata.model.statistics.DatasetStatistics;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.OptionalDouble;
import java.util.OptionalLong;

import static org.junit.jupiter.api.Assertions.*;
class MetadataWorkflowTest {
    @TempDir
    Path directory;

    @Test
    void shouldCollectAndRetriveveStatisticsForCsvDataset() throws Exception {
        Path csv = directory.resolve("orders.csv");

        Files.writeString(csv, """
           id,amount
           1,25
           2,50
           3,75
           """);

        MetadataStore store = new InMemoryMetadataStore();
        MetadataKey<DatasetStatistics> statisticsKey = new MetadataKey<>("datasetStatistics", DatasetStatistics.class);

        long rowCount;
        try (var lines = Files.lines(csv)) {
            rowCount = lines.skip(1).count();
        }

        MetadataTarget producerTarget = () -> csv.toUri().toString();

        store.put(producerTarget,statisticsKey, new DatasetStatistics(
                OptionalLong.of(rowCount),
                OptionalLong.of(Files.size(csv)),
                OptionalDouble.empty()
        ));

        MetadataTarget consumerTarget = () -> csv.toUri().toString();

        DatasetStatistics statistics = store.get(consumerTarget, statisticsKey).orElseThrow();

        assertEquals(3L, statistics.rowCount().orElseThrow());
        assertEquals(
                Files.size(csv),
                statistics.totalSizeBytes().orElseThrow()
                );
        assertTrue(statistics.averageRowSizeBytes().isEmpty());
    }
}
