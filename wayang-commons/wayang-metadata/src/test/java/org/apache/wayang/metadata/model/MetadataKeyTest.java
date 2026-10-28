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


import org.junit.jupiter.api.Test;
import java.util.HashMap;
import java.util.Map;


import static org.junit.jupiter.api.Assertions.*;

class MetadataKeyTest {

    @Test
    void shouldStoreNameAndType() {
        MetadataKey<Long> key =
            new MetadataKey<>("rowCount", Long.class);
            
        assertEquals("rowCount", key.name());
        assertEquals(Long.class, key.type());
    }

    @Test
    void shouldWorkAsMapKey() {
        Map<MetadataKey<?>, Object> metadata = new HashMap<>();

        metadata.put(
            new MetadataKey<>("rowCount", Long.class),
            1_000_000L
        );

        Object result = metadata.get(
            new MetadataKey<>("rowCount", Long.class)
        );

        assertEquals(1_000_000L, result);
    }

}