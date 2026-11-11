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

package org.apache.wayang.jdbc.metadata;

import org.apache.wayang.basic.metadata.DirectRowCounter;
import org.apache.wayang.basic.operators.TableSource;
import org.apache.wayang.core.api.Configuration;
import org.apache.wayang.core.api.exception.WayangException;
import org.apache.wayang.core.plan.wayangplan.Operator;
import org.apache.wayang.jdbc.platform.JdbcPlatformTemplate;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.OptionalLong;

/**
 * Counts the rows of a {@link TableSource} with {@code SELECT count(*)} on the database of a
 * {@link JdbcPlatformTemplate}, so that no Wayang job is needed.
 * <p>Register it with {@code MetadataPopulator#withDirectRowCounter(DirectRowCounter)}.</p>
 */
public class JdbcRowCounter implements DirectRowCounter {

    private final JdbcPlatformTemplate platform;

    private final Configuration configuration;

    public JdbcRowCounter(JdbcPlatformTemplate platform, Configuration configuration) {
        this.platform = platform;
        this.configuration = configuration;
    }

    @Override
    public OptionalLong count(Operator source) {
        if (!(source instanceof TableSource)) {
            return OptionalLong.empty();
        }
        final String tableName = ((TableSource) source).getTableName();
        final String sql = String.format("SELECT count(*) FROM %s", tableName);
        try (Connection connection = this.platform.createDatabaseDescriptor(this.configuration).createJdbcConnection();
             Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(sql)) {
            if (!resultSet.next()) {
                throw new SQLException("No query result for \"" + sql + "\".");
            }
            return OptionalLong.of(resultSet.getLong(1));
        } catch (SQLException e) {
            throw new WayangException(String.format("Could not count the rows of table %s.", tableName), e);
        }
    }
}
