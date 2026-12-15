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
package org.apache.wayang.metadata.adapters.polaris;

import org.apache.avro.file.DataFileWriter;
import org.apache.avro.generic.GenericData;
import org.apache.avro.generic.GenericDatumWriter;
import org.apache.avro.generic.GenericRecord;
import org.apache.hadoop.conf.Configuration;
import org.apache.iceberg.DataFiles;
import org.apache.iceberg.PartitionSpec;
import org.apache.iceberg.Schema;
import org.apache.iceberg.SchemaParser;
import org.apache.iceberg.Table;
import org.apache.iceberg.avro.AvroSchemaUtil;
import org.apache.iceberg.hadoop.HadoopTables;
import org.apache.iceberg.types.Types;
import org.apache.wayang.metadata.model.DatasetProperty;
import org.apache.wayang.metadata.model.MetadataKey;
import org.apache.wayang.metadata.model.MetadataStore;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PolarisMetadataStoreTest {

    @TempDir
    Path directory;

    @Test
    void readsLocalIcebergTableThroughMetadataStore() throws IOException {
        final String datasetId = this.directory.resolve("sales.orders").toUri().toString();
        final Schema schema = new Schema(Types.NestedField.required(1, "id", Types.LongType.get()));
        final HadoopTables tables = new HadoopTables(new Configuration());
        final Table table = tables.create(schema, PartitionSpec.unpartitioned(), datasetId);
        final MetadataStore store = new PolarisMetadataStore(tables::load);

        assertEquals(0L, store.get(datasetId, DatasetProperty.ROW_COUNT).orElseThrow());
        assertFalse(store.contains(datasetId, DatasetProperty.AVERAGE_ROW_SIZE_BYTES));

        final Path dataFile = Files.createDirectories(this.directory.resolve("sales.orders/data")).resolve("orders.avro");
        final org.apache.avro.Schema avroSchema = AvroSchemaUtil.convert(schema, "order");
        try (DataFileWriter<GenericRecord> writer = new DataFileWriter<>(new GenericDatumWriter<>(avroSchema))) {
            writer.create(avroSchema, dataFile.toFile());
            for (long id = 1; id <= 3; id++) {
                final GenericRecord record = new GenericData.Record(avroSchema);
                record.put("id", id);
                writer.append(record);
            }
        }

        final long fileSize = Files.size(dataFile);
        table.newAppend().appendFile(DataFiles.builder(table.spec())
                .withPath(dataFile.toUri().toString())
                .withFileSizeInBytes(fileSize)
                .withRecordCount(3)
                .build()).commit();

        assertEquals(3L, store.get(datasetId, DatasetProperty.ROW_COUNT).orElseThrow());
        assertEquals(fileSize, store.get(datasetId, DatasetProperty.SIZE_IN_BYTES).orElseThrow());
        assertEquals(fileSize / 3.0, store.get(datasetId, DatasetProperty.AVERAGE_ROW_SIZE_BYTES).orElseThrow());
        assertEquals("iceberg", store.get(datasetId, DatasetProperty.FORMAT).orElseThrow());
        assertEquals(schema.asStruct(), SchemaParser.fromJson(
                store.get(datasetId, DatasetProperty.SCHEMA).orElseThrow()).asStruct());

        final String rowCountKey = MetadataKey.datasetKey(datasetId, DatasetProperty.ROW_COUNT);
        assertTrue(store.contains(rowCountKey));
        assertEquals("3", store.get(rowCountKey, String.class).orElseThrow());
        assertFalse(store.contains(this.directory.resolve("missing").toUri().toString(), DatasetProperty.ROW_COUNT));
        assertThrows(UnsupportedOperationException.class, () -> store.put(datasetId, DatasetProperty.ROW_COUNT, 4L));
        assertThrows(UnsupportedOperationException.class, () -> store.delete(datasetId, DatasetProperty.ROW_COUNT));
    }
}
