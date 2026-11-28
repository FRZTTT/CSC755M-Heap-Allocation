
package benchmark;

import java.io.BufferedWriter;
import java.io.IOException;

import java.nio.file.Files;
import java.nio.file.Path;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.Locale;

import java.util.function.ToDoubleFunction;

import benchmark.BenchmarkRunner.BenchmarkResult;

public class CsvExporter {

    // =========================================
    // STATISTICAL SUMMARY
    // =========================================

    public record Statistics(

        int count,

        double mean,
        double standardDeviation,

        double minimum,
        double maximum

    ) {}

    // =========================================
    // GROUPING KEY
    // =========================================

    private record GroupKey(

        String algorithm,
        String workload,

        int totalBlocks,
        int blockSize,
        int processCount,

        int requestCount,
        int samplingInterval

    ) {}

    // =========================================
    // EXPORT RAW BENCHMARK RESULTS
    // =========================================

    public void exportRawResults(
            List<BenchmarkResult> results,
            Path outputPath) throws IOException {

        prepareOutputDirectory(outputPath);

        try (BufferedWriter writer =
                Files.newBufferedWriter(outputPath)) {

            writer.write(String.join(",",

                "algorithm",
                "workload",
                "size_distribution",
                "release_pattern",

                "trial",
                "workload_seed",
                "treap_seed",
                "execution_order",

                "total_blocks",
                "block_size",
                "process_count",

                "request_count",
                "external_sampling_interval",

                "total_logical_requests",
                "executed_operations",

                "allocation_attempts",
                "successful_allocations",
                "failed_allocations",

                "deallocation_requests",
                "successful_deallocations",
                "failed_deallocations",
                "skipped_deallocations",

                "allocation_time_ns",
                "deallocation_time_ns",
                "allocator_execution_time_ns",
                "allocator_execution_time_seconds",
                "replay_wall_time_ns",

                "request_throughput",
                "allocation_throughput",
                "successful_allocation_throughput",
                "deallocation_throughput",

                "allocation_success_rate_percent",

                "average_internal_waste_bytes",
                "peak_internal_waste_bytes",
                "final_internal_waste_bytes",
                "total_generated_waste_bytes",
                "average_waste_per_allocation",

                "average_external_fragmentation_percent",
                "peak_sampled_external_fragmentation_percent",
                "final_external_fragmentation_percent",

                "average_occupancy_percent",
                "peak_occupancy_percent",

                "internal_samples",
                "external_samples",
                "occupancy_samples",

                "final_free_blocks",
                "final_largest_hole",

                "counter_validation"
            ));

            writer.newLine();

            for (BenchmarkResult result : results) {

                MetricsTracker m = result.metrics();

                writeRow(writer,

                    result.algorithm().name(),
                    result.getWorkloadName(),

                    result.sizeDistribution().name(),
                    result.releasePattern().name(),

                    result.trial(),
                    result.workloadSeed(),
                    result.treapSeed(),
                    result.executionOrder(),

                    result.totalBlocks(),
                    result.blockSize(),
                    result.processCount(),

                    result.requestCount(),
                    result.externalSamplingInterval(),

                    m.getTotalRequests(),
                    m.getExecutedOperations(),

                    m.getAllocationAttempts(),
                    m.getSuccessfulAllocations(),
                    m.getFailedAllocations(),

                    m.getDeallocationRequests(),
                    m.getSuccessfulDeallocations(),
                    m.getFailedDeallocations(),
                    m.getSkippedDeallocations(),

                    m.getAllocationTimeNanos(),
                    m.getDeallocationTimeNanos(),

                    m.getTotalExecutionTimeNanos(),
                    m.getExecutionTimeSeconds(),

                    result.replayWallTimeNanos(),

                    m.getRequestThroughput(),
                    m.getAllocationThroughput(),
                    m.getSuccessfulAllocationThroughput(),
                    m.getDeallocationThroughput(),

                    m.getAllocationSuccessRatePercent(),

                    m.getAverageInternalWasteBytes(),
                    m.getPeakInternalWasteBytes(),
                    m.getCurrentInternalWasteBytes(),
                    m.getTotalGeneratedWasteBytes(),
                    m.getAverageWastePerAllocation(),

                    m.getAverageExternalFragmentationPercent(),
                    m.getPeakSampledExternalFragmentationPercent(),

                    result.finalExternalFragmentation()
                        * 100.0,

                    m.getAverageOccupancyPercent(),
                    m.getPeakOccupancyPercent(),

                    m.getInternalSamples(),
                    m.getExternalSamples(),
                    m.getOccupancySamples(),

                    result.finalFreeBlocks(),
                    result.finalLargestHole(),

                    m.validateCounters()
                        ? "PASSED"
                        : "FAILED"
                );
            }
        }

        System.out.println(
            "Raw Results Exported: "
            + outputPath.toAbsolutePath()
        );

        System.out.println(
            "Raw Result Rows: " + results.size()
        );
    }

    // =========================================
    // EXPORT SUMMARY STATISTICS
    // =========================================

    public void exportSummary(
            List<BenchmarkResult> results,
            Path outputPath) throws IOException {

        prepareOutputDirectory(outputPath);

        Map<GroupKey, List<BenchmarkResult>> groups =
            groupResults(results);

        try (BufferedWriter writer =
                Files.newBufferedWriter(outputPath)) {

            writer.write(String.join(",",

                "algorithm",
                "workload",

                "total_blocks",
                "block_size",
                "process_count",

                "request_count",
                "external_sampling_interval",

                "trials",
                "metric",
                "mean",
                "standard_deviation",
                "minimum",
                "maximum"
            ));

            writer.newLine();

            for (Map.Entry<GroupKey,
                    List<BenchmarkResult>> entry
                    : groups.entrySet()) {

                GroupKey key = entry.getKey();

                List<BenchmarkResult> group =
                    entry.getValue();

                // =================================
                // EXECUTION PERFORMANCE
                // =================================

                writeStatistic(
                    writer,
                    key,
                    group,
                    "allocator_execution_time_seconds",
                    r -> r.metrics()
                        .getExecutionTimeSeconds()
                );

                writeStatistic(
                    writer,
                    key,
                    group,
                    "replay_wall_time_seconds",
                    r -> r.replayWallTimeNanos()
                        / 1_000_000_000.0
                );

                writeStatistic(
                    writer,
                    key,
                    group,
                    "request_throughput",
                    r -> r.metrics()
                        .getRequestThroughput()
                );

                writeStatistic(
                    writer,
                    key,
                    group,
                    "allocation_throughput",
                    r -> r.metrics()
                        .getAllocationThroughput()
                );

                writeStatistic(
                    writer,
                    key,
                    group,
                    "successful_allocation_throughput",
                    r -> r.metrics()
                        .getSuccessfulAllocationThroughput()
                );

                writeStatistic(
                    writer,
                    key,
                    group,
                    "deallocation_throughput",
                    r -> r.metrics()
                        .getDeallocationThroughput()
                );

                // =================================
                // ALLOCATION SUCCESS
                // =================================

                writeStatistic(
                    writer,
                    key,
                    group,
                    "allocation_success_rate_percent",
                    r -> r.metrics()
                        .getAllocationSuccessRatePercent()
                );

                writeStatistic(
                    writer,
                    key,
                    group,
                    "successful_allocations",
                    r -> r.metrics()
                        .getSuccessfulAllocations()
                );

                writeStatistic(
                    writer,
                    key,
                    group,
                    "failed_allocations",
                    r -> r.metrics()
                        .getFailedAllocations()
                );

                writeStatistic(
                    writer,
                    key,
                    group,
                    "skipped_deallocations",
                    r -> r.metrics()
                        .getSkippedDeallocations()
                );

                // =================================
                // EXTERNAL FRAGMENTATION
                // =================================

                writeStatistic(
                    writer,
                    key,
                    group,
                    "average_external_fragmentation_percent",
                    r -> r.metrics()
                        .getAverageExternalFragmentationPercent()
                );

                writeStatistic(
                    writer,
                    key,
                    group,
                    "peak_sampled_external_fragmentation_percent",
                    r -> r.metrics()
                        .getPeakSampledExternalFragmentationPercent()
                );

                writeStatistic(
                    writer,
                    key,
                    group,
                    "final_external_fragmentation_percent",
                    r -> r.finalExternalFragmentation()
                        * 100.0
                );

                // =================================
                // INTERNAL FRAGMENTATION
                // =================================

                writeStatistic(
                    writer,
                    key,
                    group,
                    "average_internal_waste_bytes",
                    r -> r.metrics()
                        .getAverageInternalWasteBytes()
                );

                writeStatistic(
                    writer,
                    key,
                    group,
                    "peak_internal_waste_bytes",
                    r -> r.metrics()
                        .getPeakInternalWasteBytes()
                );

                writeStatistic(
                    writer,
                    key,
                    group,
                    "average_waste_per_allocation",
                    r -> r.metrics()
                        .getAverageWastePerAllocation()
                );

                // =================================
                // MEMORY OCCUPANCY
                // =================================

                writeStatistic(
                    writer,
                    key,
                    group,
                    "average_occupancy_percent",
                    r -> r.metrics()
                        .getAverageOccupancyPercent()
                );

                writeStatistic(
                    writer,
                    key,
                    group,
                    "peak_occupancy_percent",
                    r -> r.metrics()
                        .getPeakOccupancyPercent()
                );
            }
        }

        System.out.println(
            "Summary Results Exported: "
            + outputPath.toAbsolutePath()
        );

        System.out.println(
            "Statistical Groups: " + groups.size()
        );

        System.out.println(
            "Summary Result Rows: "
            + groups.size() * 18
        );
    }

    // =========================================
    // GROUP BENCHMARK RESULTS
    // =========================================

    private Map<GroupKey, List<BenchmarkResult>>
            groupResults(
                List<BenchmarkResult> results) {

        Map<GroupKey, List<BenchmarkResult>> groups =
            new LinkedHashMap<>();

        for (BenchmarkResult result : results) {

            GroupKey key = new GroupKey(

                result.algorithm().name(),
                result.getWorkloadName(),

                result.totalBlocks(),
                result.blockSize(),
                result.processCount(),

                result.requestCount(),
                result.externalSamplingInterval()
            );

            groups.computeIfAbsent(
                key,
                ignored -> new ArrayList<>()
            ).add(result);
        }

        return groups;
    }

    // =========================================
    // CALCULATE DESCRIPTIVE STATISTICS
    // =========================================

    public static Statistics calculateStatistics(
            double[] values) {

        if (values == null || values.length == 0) {

            throw new IllegalArgumentException(
                "At least one value is required."
            );
        }

        int count = 0;

        double mean = 0.0;
        double m2 = 0.0;

        double minimum = Double.POSITIVE_INFINITY;
        double maximum = Double.NEGATIVE_INFINITY;

        // Welford's online algorithm.
        // Numerically stable mean and variance.
        for (double value : values) {

            if (!Double.isFinite(value)) {

                throw new IllegalArgumentException(
                    "Non-finite statistical value."
                );
            }

            count++;

            double delta = value - mean;

            mean += delta / count;

            double delta2 = value - mean;

            m2 += delta * delta2;

            minimum = Math.min(minimum, value);
            maximum = Math.max(maximum, value);
        }

        // Sample standard deviation (n - 1).
        // Undefined when there is only one trial.
        double standardDeviation =
            count > 1
            ? Math.sqrt(
                Math.max(0.0, m2 / (count - 1))
            )
            : Double.NaN;

        return new Statistics(

            count,

            mean,
            standardDeviation,

            minimum,
            maximum
        );
    }

    // =========================================
    // WRITE ONE SUMMARY STATISTIC
    // =========================================

    private void writeStatistic(
            BufferedWriter writer,
            GroupKey key,
            List<BenchmarkResult> results,
            String metricName,
            ToDoubleFunction<BenchmarkResult> extractor)
            throws IOException {

        double[] values = new double[results.size()];

        for (int i = 0; i < results.size(); i++) {

            values[i] =
                extractor.applyAsDouble(
                    results.get(i)
                );
        }

        Statistics stats =
            calculateStatistics(values);

        writeRow(writer,

            key.algorithm(),
            key.workload(),

            key.totalBlocks(),
            key.blockSize(),
            key.processCount(),

            key.requestCount(),
            key.samplingInterval(),

            stats.count(),
            metricName,

            stats.mean(),
            stats.standardDeviation(),
            stats.minimum(),
            stats.maximum()
        );
    }

    // =========================================
    // EXPORT BOTH RESULT FILES
    // =========================================

    public void exportAll(
            List<BenchmarkResult> results,
            Path outputDirectory) throws IOException {

        if (results == null || results.isEmpty()) {

            throw new IllegalArgumentException(
                "No benchmark results to export."
            );
        }

        Files.createDirectories(outputDirectory);

        exportRawResults(
            results,
            outputDirectory.resolve(
                "benchmark_raw_results.csv"
            )
        );

        exportSummary(
            results,
            outputDirectory.resolve(
                "benchmark_summary.csv"
            )
        );
    }

    // =========================================
    // CREATE OUTPUT DIRECTORY
    // =========================================

    private void prepareOutputDirectory(
            Path outputPath) throws IOException {

        Path parent = outputPath.getParent();

        if (parent != null) {

            Files.createDirectories(parent);
        }
    }

    // =========================================
    // WRITE CSV ROW
    // =========================================

    private void writeRow(
            BufferedWriter writer,
            Object... values) throws IOException {

        List<String> columns =
            new ArrayList<>(values.length);

        for (Object value : values) {

            String text;

            if (value == null) {

                text = "";

            } else if (value instanceof Double number) {

                text = Double.isFinite(number)
                    ? String.format(
                        Locale.US,
                        "%.12g",
                        number
                    )
                    : "";

            } else {

                text = value.toString();
            }

            columns.add(escapeCsv(text));
        }

        writer.write(
            String.join(",", columns)
        );

        writer.newLine();
    }

    // =========================================
    // ESCAPE SPECIAL CSV CHARACTERS
    // =========================================

    private String escapeCsv(String value) {

        if (value.contains(",")
                || value.contains("\"")
                || value.contains("\n")
                || value.contains("\r")) {

            return "\""
                + value.replace("\"", "\"\"")
                + "\"";
        }

        return value;
    }
}
