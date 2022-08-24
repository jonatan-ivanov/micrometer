/*
 * Copyright 2022 VMware, Inc.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.micrometer.samples.nativeimage;

import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import io.micrometer.core.instrument.DistributionSummary;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.binder.jvm.*;
import io.micrometer.core.instrument.binder.system.DiskSpaceMetrics;
import io.micrometer.core.instrument.binder.system.FileDescriptorMetrics;
import io.micrometer.core.instrument.binder.system.ProcessorMetrics;
import io.micrometer.core.instrument.binder.system.UptimeMetrics;
import io.micrometer.core.instrument.observation.DefaultMeterObservationHandler;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;
import io.micrometer.prometheus.PrometheusConfig;
import io.micrometer.prometheus.PrometheusMeterRegistry;

import static java.util.Collections.emptyList;

/**
 * GraalVM native-image sample
 */
public class NativeSample {

    public static void main(String[] args) throws InterruptedException {
        PrometheusMeterRegistry meterRegistry = new PrometheusMeterRegistry(PrometheusConfig.DEFAULT);
        ExecutorService es = Executors.newSingleThreadExecutor();
        try {
            new ClassLoaderMetrics().bindTo(meterRegistry);
            new ExecutorServiceMetrics(es, "executor.sample", emptyList()).bindTo(meterRegistry);
            es.submit(() -> {
            });
            new JvmCompilationMetrics().bindTo(meterRegistry);
            new JvmGcMetrics().bindTo(meterRegistry);
            new JvmHeapPressureMetrics().bindTo(meterRegistry);
            new JvmInfoMetrics().bindTo(meterRegistry);
            new JvmMemoryMetrics().bindTo(meterRegistry);
            new JvmThreadMetrics().bindTo(meterRegistry);

            new DiskSpaceMetrics(new File(System.getProperty("user.dir"))).bindTo(meterRegistry);
            new FileDescriptorMetrics().bindTo(meterRegistry);
            new ProcessorMetrics().bindTo(meterRegistry);
            new UptimeMetrics().bindTo(meterRegistry);

            ObservationRegistry observationRegistry = ObservationRegistry.create();
            observationRegistry.observationConfig()
                    .observationHandler(new DefaultMeterObservationHandler(meterRegistry));

            Observation observation = Observation.createNotStarted("test.observation", observationRegistry).start();
            Timer.Sample sample = Timer.start(meterRegistry);
            observation.event(new Observation.Event("test.event"));

            Thread.sleep(1_000);

            sample.stop(Timer.builder("test.timer").register(meterRegistry));
            observation.stop();

            meterRegistry.counter("test.counter").increment();

            DistributionSummary.builder("test.distribution").register(meterRegistry).record(42);

        }
        finally {
            es.shutdownNow();
            System.out.println(meterRegistry.scrape());
            meterRegistry.close();
        }

    }

}
