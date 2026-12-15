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

import org.apache.commons.lang3.Validate;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.apache.wayang.basic.operators.CountOperator;
import org.apache.wayang.basic.operators.LocalCallbackSink;
import org.apache.wayang.basic.operators.ObjectFileSource;
import org.apache.wayang.basic.operators.ParquetSource;
import org.apache.wayang.basic.operators.TableSource;
import org.apache.wayang.basic.operators.TextFileSource;
import org.apache.wayang.core.api.WayangContext;
import org.apache.wayang.core.api.exception.WayangException;
import org.apache.wayang.core.plan.wayangplan.Operator;
import org.apache.wayang.core.plan.wayangplan.WayangPlan;
import org.apache.wayang.core.types.DataSetType;
import org.apache.wayang.core.util.fs.FileSystems;

import org.apache.wayang.metadata.model.DatasetProperty;

import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;

/**
 * Populates the {@link org.apache.wayang.metadata.model.MetadataStore} of a {@link WayangContext} with exact
 * statistics of data sources.
 * <p>The exact row count of a source is determined in one of two ways:</p>
 * <ol>
 *     <li>directly, by a {@link DirectRowCounter} that accesses the data (or its metadata) without Wayang, or</li>
 *     <li>by running a Wayang job that counts the output of the source.</li>
 * </ol>
 * <p>{@link #populate(Operator)} tries the first way and falls back to the second one.</p>
 */
public class MetadataPopulator {

    private final Logger logger = LogManager.getLogger(this.getClass());

    private final WayangContext wayangContext;

    private final List<DirectRowCounter> directRowCounters = new ArrayList<>();

    private final List<DirectSchemaReader> directSchemaReaders = new ArrayList<>();

    public MetadataPopulator(WayangContext wayangContext) {
        this.wayangContext = wayangContext;
        this.directRowCounters.add(new TextFileRowCounter());
        this.directRowCounters.add(new ParquetRowCounter());
    }

    /**
     * Registers an additional {@link DirectRowCounter}. It takes precedence over the already registered ones.
     *
     * @param directRowCounter the {@link DirectRowCounter} to register
     * @return this instance
     */
    public MetadataPopulator withDirectRowCounter(DirectRowCounter directRowCounter) {
        this.directRowCounters.add(0, directRowCounter);
        return this;
    }

    /**
     * Registers a {@link DirectSchemaReader}, whose column names are stored as a {@link TableSchema} for the
     * sources it supports.
     *
     * @param directSchemaReader the {@link DirectSchemaReader} to register
     * @return this instance
     */
    public MetadataPopulator withDirectSchemaReader(DirectSchemaReader directSchemaReader) {
        this.directSchemaReaders.add(0, directSchemaReader);
        return this;
    }

    /**
     * Populates the metadata of all sources of the given {@link WayangPlan}. The plan itself is not modified.
     *
     * @param wayangPlan the {@link WayangPlan} whose sources should be counted
     * @return the stored statistics by dataset ID
     */
    public Map<String, Map<DatasetProperty<?>, Object>> populate(WayangPlan wayangPlan) {
        final Map<String, Map<DatasetProperty<?>, Object>> statisticsByDatasetId = new LinkedHashMap<>();
        for (Operator source : wayangPlan.collectReachableTopLevelSources()) {
            this.populate(source).ifPresent(
                    statistics -> statisticsByDatasetId.put(datasetIdOf(source).get(), statistics)
            );
        }
        return statisticsByDatasetId;
    }

    /**
     * Populates the metadata of the given source. Uses a {@link DirectRowCounter} if one supports the source and
     * otherwise runs a Wayang job to count it.
     *
     * @param source the source {@link Operator}
     * @return the stored statistics or an empty value if the dataset of the source cannot be identified
     */
    public Optional<Map<DatasetProperty<?>, Object>> populate(Operator source) {
        final Optional<String> datasetId = datasetIdOf(source);
        if (datasetId.isEmpty()) {
            this.logger.warn("Cannot identify the dataset of {}; skipping it.", source);
            return Optional.empty();
        }

        OptionalLong rowCount = this.countDirectly(source);
        if (rowCount.isEmpty()) {
            this.logger.info("No direct row counter supports {}; counting it with Wayang.", source);
            rowCount = OptionalLong.of(this.countWithWayang(source));
        }

        final Map<DatasetProperty<?>, Object> statistics = this.createStatistics(source, datasetId.get(), rowCount.getAsLong());
        statistics.forEach((property, value) -> this.storeStatistic(datasetId.get(), property, value));
        if (source instanceof TableSource) {
            for (DirectSchemaReader reader : this.directSchemaReaders) {
                final Optional<List<String>> columns = reader.readColumns(source);
                if (columns.isPresent()) {
                    TableSchema.store(this.wayangContext.getMetadataStore(),
                            ((TableSource) source).getTableName(), columns.get());
                    break;
                }
            }
        }
        this.logger.info("Populated metadata of {}: {}", datasetId.get(), statistics);
        return Optional.of(statistics);
    }

    /**
     * Counts the rows of the given source with the registered {@link DirectRowCounter}s.
     *
     * @param source the source {@link Operator}
     * @return the exact number of rows or an empty value if no {@link DirectRowCounter} supports the source
     */
    public OptionalLong countDirectly(Operator source) {
        for (DirectRowCounter directRowCounter : this.directRowCounters) {
            final OptionalLong rowCount = directRowCounter.count(source);
            if (rowCount.isPresent()) {
                return rowCount;
            }
        }
        return OptionalLong.empty();
    }

    /**
     * Counts the rows of the given source by executing the plan <i>source &rarr; count &rarr; collect</i> on the
     * {@link WayangContext}. The source is copied, so that it is not connected to any other plan.
     *
     * @param source the source {@link Operator}
     * @return the exact number of rows
     */
    @SuppressWarnings("unchecked")
    public long countWithWayang(Operator source) {
        Validate.isTrue(source.isSource() && source.getNumOutputs() == 1,
                "%s is not a source with a single output.", source);

        final Operator sourceCopy = copy(source);
        final CountOperator<Object> countOperator =
                new CountOperator<>((DataSetType<Object>) sourceCopy.getOutput(0).getType());
        final List<Long> counts = new ArrayList<>(1);
        final LocalCallbackSink<Long> sink = LocalCallbackSink.createCollectingSink(counts, Long.class);
        sourceCopy.connectTo(0, countOperator, 0);
        countOperator.connectTo(0, sink, 0);

        this.wayangContext.execute(String.format("Populate metadata (%s)", source), new WayangPlan(sink));

        Validate.validState(counts.size() == 1, "Expected a single count for %s, but got %s.", source, counts);
        return counts.get(0);
    }

    /**
     * Identifies the dataset that is read by the given source.
     *
     * @param source the source {@link Operator}
     * @return the dataset ID or an empty value if the source is not supported
     */
    public static Optional<String> datasetIdOf(Operator source) {
        if (source instanceof TextFileSource) {
            return Optional.of(((TextFileSource) source).getInputUrl());
        } else if (source instanceof ParquetSource) {
            return Optional.of(((ParquetSource) source).getInputUrl());
        } else if (source instanceof ObjectFileSource) {
            return Optional.of(((ObjectFileSource<?>) source).getInputUrl());
        } else if (source instanceof TableSource) {
            return Optional.of("table:" + ((TableSource) source).getTableName());
        }
        return Optional.empty();
    }

    private <T> void storeStatistic(String datasetId, DatasetProperty<T> property, Object value) {
        this.wayangContext.getMetadataStore().put(datasetId, property, property.type().cast(value));
    }

    private Map<DatasetProperty<?>, Object> createStatistics(Operator source, String datasetId, long rowCount) {
        final Map<DatasetProperty<?>, Object> statistics = new LinkedHashMap<>();
        statistics.put(DatasetProperty.ROW_COUNT, rowCount);
        final OptionalLong totalSizeBytes = source instanceof TableSource ?
                OptionalLong.empty() : FileSystems.getFileSize(datasetId);
        if (totalSizeBytes.isPresent()) {
            statistics.put(DatasetProperty.SIZE_IN_BYTES, totalSizeBytes.getAsLong());
            if (rowCount > 0) {
                statistics.put(DatasetProperty.AVERAGE_ROW_SIZE_BYTES, (double) totalSizeBytes.getAsLong() / rowCount);
            }
        }
        return statistics;
    }

    /**
     * Copies the given {@link Operator} via its copy constructor, i.e., a constructor that takes a single instance
     * of the {@link Operator}'s class or one of its superclasses.
     */
    private static Operator copy(Operator operator) {
        for (Constructor<?> constructor : operator.getClass().getConstructors()) {
            final Class<?>[] parameterTypes = constructor.getParameterTypes();
            if (parameterTypes.length == 1
                    && Operator.class.isAssignableFrom(parameterTypes[0])
                    && parameterTypes[0].isInstance(operator)) {
                try {
                    return (Operator) constructor.newInstance(operator);
                } catch (ReflectiveOperationException e) {
                    throw new WayangException(String.format("Could not copy %s.", operator), e);
                }
            }
        }
        throw new WayangException(String.format("Could not copy %s, because it has no copy constructor.", operator));
    }
}
