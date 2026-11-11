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

import java.util.Objects;
import java.util.Set;

public final class MetadataValues {

    public static final Set<Class<?>> TEXT_TYPES = Set.of(
            String.class, Long.class, Integer.class, Short.class, Double.class, Float.class, Boolean.class
    );

    private MetadataValues() { }


    public static <T> T convert(String key, Object value, Class<T> type) {
        Objects.requireNonNull(value, "value");
        Objects.requireNonNull(type, "type");
        if (type.isInstance(value)) {
            return type.cast(value);
        }
        try {
            final Object converted;
            if (type == String.class && TEXT_TYPES.contains(value.getClass())) {
                converted = value.toString();
            } else if (value instanceof String) {
                converted = parse((String) value, type);
            } else if (value instanceof Number) {
                converted = convertNumber((Number) value, type);
            } else {
                converted = null;
            }
            if (converted != null) {
                return type.cast(converted);
            }
        } catch (NumberFormatException | ArithmeticException e) {
            throw failure(key, value, type, e);
        }
        throw failure(key, value, type, null);
    }

    /**
     * Checks that the given value can be stored in a text-based store, i.e., that it is one of {@link #TEXT_TYPES}.
     *
     * @return the value as text
     * @throws IllegalArgumentException if the value has another type
     */
    public static String toText(String key, Object value) {
        Objects.requireNonNull(value, "value");
        if (!TEXT_TYPES.contains(value.getClass())) {
            throw new IllegalArgumentException(String.format(
                    "Cannot store metadata \"%s\" of type %s as text; supported types are %s.",
                    key, value.getClass().getName(), TEXT_TYPES));
        }
        return value.toString();
    }

    private static Object parse(String value, Class<?> type) {
        final String trimmed = value.trim();
        if (type == Long.class) return Long.valueOf(trimmed);
        if (type == Integer.class) return Integer.valueOf(trimmed);
        if (type == Short.class) return Short.valueOf(trimmed);
        if (type == Double.class) return Double.valueOf(trimmed);
        if (type == Float.class) return Float.valueOf(trimmed);
        if (type == Boolean.class) {
            if (trimmed.equalsIgnoreCase("true")) return Boolean.TRUE;
            if (trimmed.equalsIgnoreCase("false")) return Boolean.FALSE;
            throw new NumberFormatException("Not a boolean: " + value);
        }
        return null;
    }

    private static Object convertNumber(Number value, Class<?> type) {
        if (type == Double.class) return value.doubleValue();
        if (type == Float.class) return value.floatValue();
        final boolean integral = value instanceof Long || value instanceof Integer
                || value instanceof Short || value instanceof Byte;
        if (!integral) return null;
        final long longValue = value.longValue();
        if (type == Long.class) return longValue;
        if (type == Integer.class) return Math.toIntExact(longValue);
        if (type == Short.class) {
            if (longValue < Short.MIN_VALUE || longValue > Short.MAX_VALUE) {
                throw new ArithmeticException("short overflow");
            }
            return (short) longValue;
        }
        return null;
    }

    private static IllegalArgumentException failure(String key, Object value, Class<?> type, Exception cause) {
        return new IllegalArgumentException(String.format(
                "Metadata \"%s\" has value \"%s\" (%s), which cannot be read as %s.",
                key, value, value.getClass().getName(), type.getName()), cause);
    }
}
