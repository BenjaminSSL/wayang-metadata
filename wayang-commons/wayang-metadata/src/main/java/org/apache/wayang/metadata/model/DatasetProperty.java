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


/**
 * A property of a dataset.
 *
 * @param <T> the type of the property value
 */
public final class DatasetProperty<T> {
    public static final DatasetProperty<Long> ROW_COUNT = new DatasetProperty<>("row_count",Long.class);
    public static final DatasetProperty<Long> SIZE_IN_BYTES = new DatasetProperty<>("size_in_bytes",Long.class);
    public static final DatasetProperty<Double> AVERAGE_ROW_SIZE_BYTES = new DatasetProperty<>("average_row_size_bytes",Double.class);
    public static final DatasetProperty<String> SCHEMA = new DatasetProperty<>("schema",String.class);
    public static final DatasetProperty<String> FORMAT = new DatasetProperty<>("format",String.class);
    public static final DatasetProperty<String> COLUMNS = new DatasetProperty<>("columns",String.class);

    private final String key;
    private final Class<T> type;

    private DatasetProperty(String key, Class<T> type) {
        this.key = key;
        this.type = type;
    }

    public String key() {
        return this.key;
    }

    public Class<T> type(){
        return this.type;
    }
}