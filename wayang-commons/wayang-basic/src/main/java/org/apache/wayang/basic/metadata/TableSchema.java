/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.apache.wayang.basic.metadata;

import org.apache.wayang.metadata.model.MetadataKey;
import org.apache.wayang.metadata.model.MetadataStore;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

public class TableSchema implements java.io.Serializable {

    public static final String COLUMNS_PROPERTY = "columns";

    private final List<String> columns;

    public TableSchema(List<String> columns) {
        this.columns = List.copyOf(columns);
    }

    public static void store(MetadataStore metadataStore, String tableName, List<String> columns) {
        metadataStore.put(MetadataKey.datasetKey("table:" + tableName, COLUMNS_PROPERTY), String.join(",", columns));
    }

    public static Optional<TableSchema> of(MetadataStore metadataStore, String tableName) {
        return metadataStore
                .get(MetadataKey.datasetKey("table:" + tableName, COLUMNS_PROPERTY), String.class)
                .map(value -> new TableSchema(Arrays.asList(value.split(","))));
    }

    public int index(String column) {
        final int index = this.columns.indexOf(column);
        if (index < 0) {
            throw new IllegalArgumentException(String.format("Unknown column \"%s\"; known columns: %s.", column, this.columns));
        }
        return index;
    }

    public List<String> getColumns() {
        return this.columns;
    }
}
