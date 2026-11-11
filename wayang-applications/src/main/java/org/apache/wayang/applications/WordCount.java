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
import org.apache.wayang.basic.operators.TextFileSource;
import org.apache.wayang.core.api.Configuration;
import org.apache.wayang.core.api.WayangContext;
import org.apache.wayang.core.optimizer.cardinality.DefaultCardinalityEstimator;
import org.apache.wayang.java.Java;
import org.apache.wayang.metadata.adapters.memory.FileMetadataStore;
import org.apache.wayang.metadata.model.MetadataStore;
import org.apache.wayang.spark.Spark;
import org.apache.logging.log4j.Level;
import java.util.Arrays;
import java.nio.file.Path;

public class WordCount {

    public static void main(String[] args){

        System.out.println( ">>> Apache Wayang Test #01");
        System.out.println( "    We use a local file and a 'Java Context'.");
        int i = 0;
        for (String arg : args) {
            String line = String.format( "  %d    - %s", i,arg);
            System.out.println(line);
            i=i+1;
        }

        if (args.length != 3) {
            throw new IllegalArgumentException("Usage: WordCount java <inputUrl> <outputUrl>");
        }

        // Settings
        String inputUrl = args[1];
        String outputUrl = args[2];

        // Get a plan builder.
        MetadataStore metadataStore = new FileMetadataStore(Path.of("wayang-metadata.properties"));
        WayangContext wayangContext = new WayangContext(new Configuration())
                .withMetadataStore(metadataStore)
                .withPlugin(Java.basicPlugin())
                .setLogLevel(Level.INFO);
        //        .withPlugin(Spark.basicPlugin());

        // Count the lines of the input file exactly, so that the optimizer does not have to estimate them.
        new MetadataPopulator(wayangContext).populate(new TextFileSource(inputUrl));
        System.out.println(metadataStore);

        JavaPlanBuilder planBuilder = new JavaPlanBuilder(wayangContext)
                .withJobName(String.format("WordCount (%s)", inputUrl))
                .withUdfJarOf(WordCount.class);

        // Start building the WayangPlan.
        planBuilder
                // Read the text file.
                .readTextFile(inputUrl).withName("Load file")

                // Split each line by non-word characters.
                .flatMap(line -> Arrays.asList(line.split("\\W+")))
                .withSelectivity(10, 100, 0.9)
                .withName("Split words")

                // Filter empty tokens.
                .filter(token -> !token.isEmpty())
                .withSelectivity(0.99, 0.99, 0.99)
                .withName("Filter empty words")

                // Attach counter to each word.
                .map(word -> new Tuple2<>(word.toLowerCase(), 1)).withName("To lower case, add counter")

                // Sum up counters for every word.
                .reduceByKey(
                        Tuple2::getField0,
                        (t1, t2) -> new Tuple2<>(t1.getField0(), t1.getField1() + t2.getField1())
                )
                .withCardinalityEstimator(new DefaultCardinalityEstimator(0.9, 1, false, in -> Math.round(0.01 * in[0])))
                .withName("Add counters")
                .sort(wordCount -> -wordCount.getField1()).withName("Sort by count")

                // Execute the plan and write one word and count per line.
                .writeTextFile(
                        outputUrl,
                        wordCount -> wordCount.getField0() + "\t" + wordCount.getField1(),
                        String.format("WordCount (%s)", inputUrl)
                );

        System.out.println("Results written to " + outputUrl);
        System.out.println( "*** Done. ***" );
    }
}