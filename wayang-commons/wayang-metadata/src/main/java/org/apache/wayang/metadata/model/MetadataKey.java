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

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

/**
 * Builds dot-separated keys of the form {@code dataset.<datasetId>.<property>}.
 * The dataset ID is URL-encoded and its dots are escaped as {@code %2E}, so it always forms a single
 * segment.
 */
public final class MetadataKey {
    public static final String DATASET_NAMESPACE = "dataset";
    public static final char SEPARATOR = '.';

    private MetadataKey() { }

    public static String datasetKey(String datasetId, DatasetProperty property) {
        Objects.requireNonNull(datasetId, "datasetId");
        Objects.requireNonNull(property, "property");
        if (datasetId.isEmpty()) {
            throw new IllegalArgumentException("Dataset ID must be non-empty.");
        }
        return DATASET_NAMESPACE + SEPARATOR + encodeSegment(datasetId) + SEPARATOR + property.key();
    }

    private static String encodeSegment(String segment) {
        // URLEncoder leaves '.' untouched, so escape it to keep the segment free of separators.
        return URLEncoder.encode(segment, StandardCharsets.UTF_8).replace(".", "%2E");
    }
}
