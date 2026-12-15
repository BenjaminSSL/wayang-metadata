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

package org.apache.wayang.applications;

import org.apache.iceberg.aws.AwsClientProperties;
import org.apache.iceberg.aws.s3.S3FileIO;
import org.apache.iceberg.aws.s3.S3FileIOProperties;
import org.apache.iceberg.catalog.TableIdentifier;
import org.apache.wayang.basic.data.Record;
import org.apache.wayang.basic.operators.ApacheIcebergSource;
import org.apache.wayang.basic.operators.LocalCallbackSink;
import org.apache.wayang.core.api.WayangContext;
import org.apache.wayang.core.plan.wayangplan.WayangPlan;
import org.apache.wayang.java.Java;
import org.apache.wayang.metadata.adapters.polaris.PolarisMetadataStore;
import org.apache.wayang.metadata.model.DatasetProperty;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/** Reads the seeded Polaris Iceberg table with Wayang's Java platform. */
public class PolarisDemo {

    public static void main(String[] args) throws IOException {
        Map<String, String> settings = System.getenv();
        String catalogUri = settings.getOrDefault("POLARIS_URI", "http://localhost:8181/api/catalog");
        String warehouse = settings.getOrDefault("POLARIS_CATALOG",
                settings.getOrDefault("POLARIS_WAREHOUSE", "wayang_catalog"));
        String credential = requiredSetting("POLARIS_ROOT_CLIENT_ID") + ":"
                + requiredSetting("POLARIS_ROOT_CLIENT_SECRET");

        Map<String, String> s3Properties = Map.of(
                S3FileIOProperties.ENDPOINT, settings.getOrDefault("S3_ENDPOINT", "http://localhost:9000"),
                S3FileIOProperties.PATH_STYLE_ACCESS, "true",
                S3FileIOProperties.ACCESS_KEY_ID, requiredSetting("S3_ACCESS_KEY"),
                S3FileIOProperties.SECRET_ACCESS_KEY, requiredSetting("S3_SECRET_KEY"),
                AwsClientProperties.CLIENT_REGION, settings.getOrDefault("AWS_REGION", "us-east-1")
        );
        TableIdentifier table = TableIdentifier.of("demo", "items");
        try (PolarisMetadataStore store = PolarisMetadataStore.connect(catalogUri, warehouse, credential,
                () -> {
                    // The client may be outside the network named by the catalog's S3 settings.
                    S3FileIO fileIO = new S3FileIO();
                    fileIO.initialize(s3Properties);
                    return fileIO;
                })) {
            WayangContext wayang = new WayangContext()
                    .withPlugin(Java.basicPlugin())
                    .withMetadataStore(store);
            String rowCount = wayang.getMetadataStore().get(table.toString(), DatasetProperty.ROW_COUNT)
                    .map(String::valueOf).orElse("unavailable");
            System.out.printf("Polaris total-records: %s%n", rowCount);

            List<Record> rows = new ArrayList<>();
            ApacheIcebergSource source = new ApacheIcebergSource(store.catalog(), table, List.of(), List.of("id", "name"));
            LocalCallbackSink<Record> sink = LocalCallbackSink.createCollectingSink(rows, Record.class);
            source.connectTo(0, sink, 0);

            wayang.execute("Polaris demo", new WayangPlan(sink));
            rows.sort(Comparator.comparingInt(row -> row.getInt(0)));
            for (Record row : rows) {
                System.out.printf("%d %s%n", row.getInt(0), row.getField(1));
            }
        }
    }

    private static String requiredSetting(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Set the " + name + " environment variable.");
        }
        return value;
    }
}
