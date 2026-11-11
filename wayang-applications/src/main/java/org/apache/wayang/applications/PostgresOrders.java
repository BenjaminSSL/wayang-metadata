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

import org.apache.wayang.api.JavaPlanBuilder;
import org.apache.wayang.basic.data.Tuple2;
import org.apache.wayang.basic.metadata.MetadataPopulator;
import org.apache.wayang.basic.metadata.TableSchema;
import org.apache.wayang.core.api.Configuration;
import org.apache.wayang.core.api.WayangContext;
import org.apache.wayang.java.Java;
import org.apache.wayang.jdbc.metadata.JdbcRowCounter;
import org.apache.wayang.jdbc.metadata.JdbcSchemaReader;
import org.apache.wayang.metadata.adapters.memory.InMemoryMetadataStore;
import org.apache.wayang.metadata.model.MetadataStore;
import org.apache.wayang.postgres.Postgres;
import org.apache.wayang.postgres.operators.PostgresTableSource;

public class PostgresOrders {

    public static void main(String[] args) {

        // this sets up tje config for the database
        Configuration configuration = new Configuration();
        configuration.setProperty("wayang.postgres.jdbc.url",
                args.length > 0 ? args[0] : "jdbc:postgresql://localhost:5432/ecommerce");
        configuration.setProperty("wayang.postgres.jdbc.user", args.length > 1 ? args[1] : "postgres");
        configuration.setProperty("wayang.postgres.jdbc.password", args.length > 2 ? args[2] : "postgres");

        // Initaliaze a memory metadatastore
        MetadataStore metadataStore = new InMemoryMetadataStore();
        WayangContext wayangContext = new WayangContext(configuration)
                .withMetadataStore(metadataStore) // "Inject" into the context
                .withPlugin(Java.basicPlugin())
                .withPlugin(Postgres.plugin());

        // Stores the row count and the column names of the table in the metadata store.
        new MetadataPopulator(wayangContext)
                .withDirectRowCounter(new JdbcRowCounter(Postgres.platform(), configuration))
                .withDirectSchemaReader(new JdbcSchemaReader(Postgres.platform(), configuration))
                .populate(new PostgresTableSource("orders"));
        System.out.println(metadataStore);

        TableSchema orders = TableSchema.of(metadataStore, "orders").orElseThrow();

        new JavaPlanBuilder(wayangContext)
                .withJobName("Orders per status")
                .withUdfJarOf(PostgresOrders.class)
                .readTable(new PostgresTableSource("orders"))
                .<Tuple2<String, Integer>>map(order -> new Tuple2<>(order.getString(orders.index("status")), 1)) // status column, looked up by name in the metadata store
                .reduceByKey(
                        Tuple2::getField0,
                        (a, b) -> new Tuple2<>(a.getField0(), a.getField1() + b.getField1()))
                .collect()
                .forEach(row -> System.out.printf("  %-12s %d%n", row.getField0(), row.getField1()));
    }
}
