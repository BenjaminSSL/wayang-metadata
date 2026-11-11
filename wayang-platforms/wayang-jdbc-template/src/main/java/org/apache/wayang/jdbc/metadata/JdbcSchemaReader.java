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

import org.apache.wayang.basic.metadata.DirectSchemaReader;
import org.apache.wayang.basic.operators.TableSource;
import org.apache.wayang.core.api.Configuration;
import org.apache.wayang.core.api.exception.WayangException;
import org.apache.wayang.jdbc.platform.JdbcPlatformTemplate;
import org.apache.wayang.core.plan.wayangplan.Operator;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Reads the column names of a {@link TableSource} from a database, in table order. */
public class JdbcSchemaReader implements DirectSchemaReader {

    private final JdbcPlatformTemplate platform;

    private final Configuration configuration;

    public JdbcSchemaReader(JdbcPlatformTemplate platform, Configuration configuration) {
        this.platform = platform;
        this.configuration = configuration;
    }

    @Override
    public Optional<List<String>> readColumns(Operator source) {
        if (!(source instanceof TableSource)) {
            return Optional.empty();
        }
        final String tableName = ((TableSource) source).getTableName();
        // Returns no rows, but the column names of the table.
        final String sql = String.format("SELECT * FROM %s WHERE 1 = 0", tableName);
        try (Connection connection = this.platform.createDatabaseDescriptor(this.configuration).createJdbcConnection();
             Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(sql)) {
            final ResultSetMetaData metaData = resultSet.getMetaData();
            final List<String> columns = new ArrayList<>();
            for (int i = 1; i <= metaData.getColumnCount(); i++) {
                columns.add(metaData.getColumnName(i));
            }
            return Optional.of(columns);
        } catch (SQLException e) {
            throw new WayangException(String.format("Could not read the columns of table %s.", tableName), e);
        }
    }
}
