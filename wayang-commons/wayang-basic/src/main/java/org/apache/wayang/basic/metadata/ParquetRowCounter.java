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

import org.apache.hadoop.fs.Path;
import org.apache.parquet.hadoop.ParquetFileReader;
import org.apache.parquet.hadoop.metadata.BlockMetaData;
import org.apache.parquet.hadoop.metadata.ParquetMetadata;
import org.apache.parquet.hadoop.util.HadoopInputFile;
import org.apache.wayang.basic.operators.ParquetSource;
import org.apache.wayang.core.api.exception.WayangException;
import org.apache.wayang.core.plan.wayangplan.Operator;

import java.io.IOException;
import java.util.OptionalLong;

/**
 * Reads the exact number of rows of a {@link ParquetSource} from the footer of the Parquet file, so that no data
 * has to be scanned.
 */
public class ParquetRowCounter implements DirectRowCounter {

    @Override
    public OptionalLong count(Operator source) {
        if (!(source instanceof ParquetSource)) {
            return OptionalLong.empty();
        }
        final ParquetSource parquetSource = (ParquetSource) source;

        ParquetMetadata footer = parquetSource.getMetadata();
        if (footer == null) {
            footer = this.readFooter(parquetSource.getInputUrl());
        }

        return OptionalLong.of(footer.getBlocks().stream()
                .mapToLong(BlockMetaData::getRowCount)
                .sum());
    }

    private ParquetMetadata readFooter(String inputUrl) {
        final Path path = new Path(inputUrl);
        try (ParquetFileReader reader = ParquetFileReader.open(
                HadoopInputFile.fromPath(path, new org.apache.hadoop.conf.Configuration()))) {
            return reader.getFooter();
        } catch (IOException e) {
            throw new WayangException(String.format("Could not read the Parquet footer of %s.", inputUrl), e);
        }
    }
}
