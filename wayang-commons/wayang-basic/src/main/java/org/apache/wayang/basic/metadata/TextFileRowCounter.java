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

import org.apache.wayang.basic.operators.TextFileSource;
import org.apache.wayang.core.api.exception.WayangException;
import org.apache.wayang.core.plan.wayangplan.Operator;
import org.apache.wayang.core.util.fs.FileSystems;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.OptionalLong;

/**
 * Counts the lines of the file read by a {@link TextFileSource}. Lines are split in the same way as the
 * platforms read them, i.e., at {@code \n}, {@code \r}, or {@code \r\n}.
 */
public class TextFileRowCounter implements DirectRowCounter {

    @Override
    public OptionalLong count(Operator source) {
        if (!(source instanceof TextFileSource)) {
            return OptionalLong.empty();
        }
        final TextFileSource textFileSource = (TextFileSource) source;
        final String inputUrl = textFileSource.getInputUrl();

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                FileSystems.requireFileSystem(inputUrl).open(inputUrl),
                textFileSource.getEncoding()
        ))) {
            return OptionalLong.of(reader.lines().count());
        } catch (IOException e) {
            throw new WayangException(String.format("Could not count the lines of %s.", inputUrl), e);
        }
    }
}
