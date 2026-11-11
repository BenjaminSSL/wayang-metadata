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

/** Builds keys with an unambiguous dataset namespace. */
public final class MetadataKey {
    private MetadataKey() { }

    /** Encodes the dataset ID as a single path segment; properties may use dotted names. */
    public static String datasetKey(String datasetId, String property) {
        Objects.requireNonNull(datasetId, "datasetId");
        Objects.requireNonNull(property, "property");
        if (datasetId.isEmpty() || property.isEmpty() || property.indexOf('/') >= 0) {
            throw new IllegalArgumentException("Dataset ID and property must be non-empty; property must not contain '/'.");
        }
        return "dataset/" + URLEncoder.encode(datasetId, StandardCharsets.UTF_8) + "/" + property;
    }
}
