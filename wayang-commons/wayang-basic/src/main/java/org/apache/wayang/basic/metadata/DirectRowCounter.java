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

import org.apache.wayang.core.plan.wayangplan.Operator;

import java.util.OptionalLong;

/**
 * Determines the exact number of rows of a source {@link Operator} by accessing its data directly, i.e., without
 * running a Wayang job.
 */
public interface DirectRowCounter {

    /**
     * Count the rows of the given source.
     *
     * @param source the source {@link Operator}
     * @return the exact number of rows or an empty value if this instance does not support the source
     */
    OptionalLong count(Operator source);
}
