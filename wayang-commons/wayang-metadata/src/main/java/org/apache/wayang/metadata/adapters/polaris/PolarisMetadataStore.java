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

import org.apache.iceberg.CatalogProperties;
import org.apache.iceberg.FileScanTask;
import org.apache.iceberg.SchemaParser;
import org.apache.iceberg.Snapshot;
import org.apache.iceberg.SnapshotSummary;
import org.apache.iceberg.Table;
import org.apache.iceberg.catalog.Catalog;
import org.apache.iceberg.catalog.SessionCatalog.SessionContext;
import org.apache.iceberg.catalog.TableIdentifier;
import org.apache.iceberg.exceptions.NoSuchTableException;
import org.apache.iceberg.inmemory.InMemoryFileIO;
import org.apache.iceberg.io.CloseableIterable;
import org.apache.iceberg.io.FileIO;
import org.apache.iceberg.rest.HTTPClient;
import org.apache.iceberg.rest.RESTSessionCatalog;
import org.apache.iceberg.rest.auth.OAuth2Properties;
import org.apache.wayang.metadata.model.DatasetProperty;
import org.apache.wayang.metadata.model.MetadataKey;
import org.apache.wayang.metadata.model.MetadataStore;
import org.apache.wayang.metadata.model.MetadataValues;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Exposes metadata for Iceberg tables cataloged in Polaris through {@link MetadataStore}.
 * A connected store resolves qualified dataset IDs such as {@code demo.items} through Polaris.
 * Close the store when finished to release its REST catalog and file I/O resources.
 * Statistics come from the current snapshot's data files. Row counts include records
 * marked as deleted by Iceberg delete files.
 * The write operations throw {@link UnsupportedOperationException}.
 */
public final class PolarisMetadataStore implements MetadataStore, AutoCloseable {

    private final Function<String, Table> tableLoader;
    private final RESTSessionCatalog connection;
    private final Catalog catalog;
    private final boolean readManifests;

    public PolarisMetadataStore(Function<String, Table> tableLoader) {
        this.tableLoader = Objects.requireNonNull(tableLoader, "tableLoader");
        this.connection = null;
        this.catalog = null;
        this.readManifests = true;
    }

    private PolarisMetadataStore(RESTSessionCatalog connection, boolean readManifests) {
        this.connection = connection;
        this.catalog = connection.asCatalog(SessionContext.createEmpty());
        this.tableLoader = datasetId -> this.catalog.loadTable(TableIdentifier.parse(datasetId));
        this.readManifests = readManifests;
    }

    /** Opens the Polaris REST catalog for metadata reads without warehouse credentials. */
    public static PolarisMetadataStore connect(String catalogUri, String warehouse, String credential) {
        return connect(catalogUri, warehouse, credential, null);
    }

    /**
     * Opens a Polaris catalog using an OAuth client ID and secret joined by a colon.
     * An optional file I/O factory can configure access to the warehouse.
     */
    public static PolarisMetadataStore connect(String catalogUri, String warehouse, String credential,
                                               Supplier<? extends FileIO> fileIOFactory) {
        String uri = catalogUri.replaceAll("/+$", "");
        Map<String, String> properties = Map.of(
                CatalogProperties.URI, uri,
                CatalogProperties.WAREHOUSE_LOCATION, warehouse,
                OAuth2Properties.CREDENTIAL, credential,
                OAuth2Properties.OAUTH2_SERVER_URI, uri + "/v1/oauth/tokens",
                OAuth2Properties.SCOPE, "PRINCIPAL_ROLE:ALL"
        );
        RESTSessionCatalog connection = new RESTSessionCatalog(
                config -> HTTPClient.builder(config)
                        .uri(config.get(CatalogProperties.URI))
                        .withHeader("Polaris-Realm", "POLARIS")
                        .build(),
                (context, config) -> fileIOFactory == null ? new InMemoryFileIO() : fileIOFactory.get());
        try {
            connection.initialize(warehouse, properties);
            return new PolarisMetadataStore(connection, fileIOFactory != null);
        } catch (RuntimeException | Error failure) {
            try {
                connection.close();
            } catch (IOException closeFailure) {
                failure.addSuppressed(closeFailure);
            }
            throw failure;
        }
    }

    public Catalog catalog() {
        if (this.catalog == null) {
            throw new IllegalStateException("Use PolarisMetadataStore.connect to open a REST catalog.");
        }
        return this.catalog;
    }

    @Override
    public void close() throws IOException {
        if (this.connection != null) {
            this.connection.close();
        }
    }

    @Override
    public <T> Optional<T> get(String key, Class<T> type) {
        Objects.requireNonNull(type, "type");
        return this.read(key).map(value -> MetadataValues.convert(key, value, type));
    }

    @Override
    public boolean contains(String key) {
        return this.read(key).isPresent();
    }

    @Override
    public void put(String key, Object value) {
        throw new UnsupportedOperationException("Iceberg metadata is read-only.");
    }

    @Override
    public void delete(String key) {
        throw new UnsupportedOperationException("Iceberg metadata is read-only.");
    }

    private Optional<Object> read(String key) {
        final String[] parts = Objects.requireNonNull(key, "key").split("\\.", -1);
        if (parts.length != 3 || !MetadataKey.DATASET_NAMESPACE.equals(parts[0]) || parts[1].isEmpty()) {
            return Optional.empty();
        }

        final String property = parts[2];
        final boolean rowCount = DatasetProperty.ROW_COUNT.key().equals(property);
        final boolean size = DatasetProperty.SIZE_IN_BYTES.key().equals(property);
        final boolean average = DatasetProperty.AVERAGE_ROW_SIZE_BYTES.key().equals(property);
        final boolean schema = DatasetProperty.SCHEMA.key().equals(property);
        final boolean format = DatasetProperty.FORMAT.key().equals(property);
        if (!(rowCount || size || average || schema || format)) {
            return Optional.empty();
        }

        final String datasetId;
        try {
            datasetId = URLDecoder.decode(parts[1], StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }

        final Table table;
        try {
            table = this.tableLoader.apply(datasetId);
        } catch (NoSuchTableException e) {
            return Optional.empty();
        }
        if (table == null) {
            return Optional.empty();
        }
        if (schema) {
            return Optional.of(SchemaParser.toJson(table.schema()));
        }
        if (format) {
            return Optional.of("iceberg");
        }

        return readStatistic(table, size, average);
    }

    private Optional<Object> readStatistic(Table table, boolean size, boolean average) {
        final Snapshot snapshot = table.currentSnapshot();
        long rows = 0;
        long bytes = 0;
        if (snapshot != null) {
            Optional<Object> summary = readSnapshotSummary(snapshot, size, average);
            if (summary.isPresent() || !this.readManifests) {
                return summary;
            }
            try (CloseableIterable<FileScanTask> tasks = table.newScan().useSnapshot(snapshot.snapshotId()).planFiles()) {
                for (FileScanTask task : tasks) {
                    rows += task.file().recordCount();
                    bytes += task.file().fileSizeInBytes();
                }
            } catch (IOException e) {
                throw new UncheckedIOException("Could not read Iceberg metadata for " + table.name(), e);
            }
        }
        if (size) {
            return Optional.of(bytes);
        }
        if (average) {
            return rows == 0 ? Optional.empty() : Optional.of((double) bytes / rows);
        }
        return Optional.of(rows);
    }

    private static Optional<Object> readSnapshotSummary(Snapshot snapshot, boolean size, boolean average) {
        Map<String, String> summary = snapshot.summary();
        if (summary == null) {
            return Optional.empty();
        }
        try {
            if (size) {
                return Optional.of(Long.parseLong(summary.get(SnapshotSummary.TOTAL_FILE_SIZE_PROP)));
            }
            long rows = Long.parseLong(summary.get(SnapshotSummary.TOTAL_RECORDS_PROP));
            if (!average) {
                return Optional.of(rows);
            }
            return rows == 0 ? Optional.empty()
                    : Optional.of(Long.parseLong(summary.get(SnapshotSummary.TOTAL_FILE_SIZE_PROP)) / (double) rows);
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }
}
