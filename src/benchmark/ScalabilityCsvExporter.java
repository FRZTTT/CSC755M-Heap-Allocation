
package benchmark;

import java.io.BufferedWriter;
import java.io.IOException;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import benchmark.BenchmarkRunner.Algorithm;
import benchmark.BenchmarkRunner.BenchmarkResult;

public class ScalabilityCsvExporter {

    // =========================================
    // OUTPUT FILE NAMES
    // =========================================

    private static final String RAW_FILE =
        "scalability_raw_results.csv";

    private static final String SUMMARY_FILE =
        "scalability_summary.csv";

    // =========================================
    // STATISTICAL SUMMARY RECORD
    // =========================================

    public record Statistics(

        int count,
        double mean,
        double standardDeviation,
        double minimum,
        double maximum

    ) {}

    // =========================================
    // SCALABILITY SUMMARY RECORD
    // =========================================

    public record ScalabilitySummary(

        int totalBlocks,
        int blockSize,
        Algorithm algorithm,
        String workload,
        int trials,

        Statistics throughput,
        Statistics timePerOperation,
        Statistics allocationSuccessRate,
        Statistics externalFragmentation,
        Statistics replayWallTime

    ) {}

    // =========================================
    // GROUPING KEY
    // =========================================

    private record GroupKey(

        int totalBlocks,
        int blockSize,
        int processCount,
        int requestCount,
        Algorithm algorithm,
        String workload

    ) {}

    // =========================================
    // EXPORT ALL SCALABILITY RESULTS
    // =========================================

    public static List<ScalabilitySummary> exportAll(
            Path outputDirectory,
            List<BenchmarkResult> results)
            throws IOException {

        validateResults(results);

        Files.createDirectories(outputDirectory);

        Path rawPath =
            outputDirectory.resolve(RAW_FILE);

        Path summaryPath =
            outputDirectory.resolve(SUMMARY_FILE);

        // Export individual measured trials.

        exportRawResults(
            rawPath,
            results
        );

        // Compute statistical summaries.

        List<ScalabilitySummary> summaries =
            summarize(results);

        // Export aggregated measurements.

        exportSummary(
            summaryPath,
            summaries
        );

        System.out.println(
            "\n========================================"
        );

        System.out.println(
            "SCALABILITY CSV EXPORT COMPLETED"
        );

        System.out.println(
            "========================================"
        );

        System.out.println(
            "Raw Results: "
            + rawPath.toAbsolutePath()
        );

        System.out.println(
            "Summary Results: "
            + summaryPath.toAbsolutePath()
        );

        System.out.println(
            "Raw Records: "
            + results.size()
        );

        System.out.println(
            "Summary Groups: "
            + summaries.size()
        );

        System.out.println(
            "========================================"
        );

        return summaries;
    }

    // =========================================
    // EXPORT RAW RESULTS
    // =========================================

    public static void exportRawResults(
            Path file,
            List<BenchmarkResult> results)
            throws IOException {

        validateResults(results);

        List<BenchmarkResult> sortedResults =
            new ArrayList<>(results);

        sortedResults.sort(
            Comparator
                .comparingInt(
                    BenchmarkResult::totalBlocks
                )
                .thenComparing(
                    BenchmarkResult::algorithm
                )
                .thenComparingInt(
                    BenchmarkResult::trial
                )
        );

        try (BufferedWriter writer =
                Files.newBufferedWriter(
                    file,
                    StandardCharsets.UTF_8
                )) {

            writer.write(

                "total_blocks,"
                + "memory_exponent,"
                + "block_size_bytes,"
                + "simulated_memory_mib,"
                + "process_count,"
                + "request_count,"
                + "external_sampling_interval,"
                + "algorithm,"
                + "workload,"
                + "trial,"
                + "workload_seed,"
                + "treap_seed,"
                + "execution_order,"
                + "request_throughput_ops_per_second,"
                + "time_per_operation_ns,"
                + "allocation_success_rate_percent,"
                + "average_external_fragmentation_percent,"
                + "replay_wall_time_seconds,"
                + "final_free_blocks,"
                + "final_largest_hole,"
                + "final_external_fragmentation_percent"

            );

            writer.newLine();

            for (BenchmarkResult result :
                    sortedResults) {

                MetricsTracker metrics =
                    result.metrics();

                double throughput =
                    metrics.getRequestThroughput();

                double timePerOperation =
                    calculateTimePerOperation(
                        throughput
                    );

                double memoryMiB =
                    calculateMemoryMiB(
                        result.totalBlocks(),
                        result.blockSize()
                    );

                double replaySeconds =
                    result.replayWallTimeNanos()
                    / 1_000_000_000.0;

                String line = String.join(

                    ",",

                    Integer.toString(
                        result.totalBlocks()
                    ),

                    Integer.toString(
                        Integer.numberOfTrailingZeros(
                            result.totalBlocks()
                        )
                    ),

                    Integer.toString(
                        result.blockSize()
                    ),

                    format(memoryMiB),

                    Integer.toString(
                        result.processCount()
                    ),

                    Integer.toString(
                        result.requestCount()
                    ),

                    Integer.toString(
                        result.externalSamplingInterval()
                    ),

                    result.algorithm().name(),

                    result.getWorkloadName(),

                    Integer.toString(
                        result.trial()
                    ),

                    Long.toString(
                        result.workloadSeed()
                    ),

                    Long.toString(
                        result.treapSeed()
                    ),

                    Integer.toString(
                        result.executionOrder()
                    ),

                    format(throughput),

                    format(timePerOperation),

                    format(
                        metrics
                            .getAllocationSuccessRatePercent()
                    ),

                    format(
                        metrics
                            .getAverageExternalFragmentationPercent()
                    ),

                    format(replaySeconds),

                    Integer.toString(
                        result.finalFreeBlocks()
                    ),

                    Integer.toString(
                        result.finalLargestHole()
                    ),

                    format(
                        result.finalExternalFragmentation()
                        * 100.0
                    )
                );

                writer.write(line);

                writer.newLine();
            }
        }
    }

    // =========================================
    // GROUP AND SUMMARIZE RESULTS
    // =========================================

    public static List<ScalabilitySummary> summarize(
            List<BenchmarkResult> results) {

        validateResults(results);

        Map<GroupKey, List<BenchmarkResult>> groups =
            new LinkedHashMap<>();

        // Group by memory size, algorithm,
        // workload, and controlled parameters.

        for (BenchmarkResult result : results) {

            GroupKey key = new GroupKey(

                result.totalBlocks(),
                result.blockSize(),
                result.processCount(),
                result.requestCount(),
                result.algorithm(),
                result.getWorkloadName()
            );

            groups.computeIfAbsent(
                key,
                ignored -> new ArrayList<>()
            ).add(result);
        }

        List<ScalabilitySummary> summaries =
            new ArrayList<>();

        for (Map.Entry<
                GroupKey,
                List<BenchmarkResult>> entry
                : groups.entrySet()) {

            GroupKey key =
                entry.getKey();

            List<BenchmarkResult> group =
                entry.getValue();

            List<Double> throughputValues =
                new ArrayList<>();

            List<Double> timeValues =
                new ArrayList<>();

            List<Double> successValues =
                new ArrayList<>();

            List<Double> fragmentationValues =
                new ArrayList<>();

            List<Double> replayValues =
                new ArrayList<>();

            for (BenchmarkResult result : group) {

                MetricsTracker metrics =
                    result.metrics();

                double throughput =
                    metrics.getRequestThroughput();

                throughputValues.add(
                    throughput
                );

                timeValues.add(
                    calculateTimePerOperation(
                        throughput
                    )
                );

                successValues.add(
                    metrics
                        .getAllocationSuccessRatePercent()
                );

                fragmentationValues.add(
                    metrics
                        .getAverageExternalFragmentationPercent()
                );

                replayValues.add(
                    result.replayWallTimeNanos()
                    / 1_000_000_000.0
                );
            }

            ScalabilitySummary summary =
                new ScalabilitySummary(

                    key.totalBlocks(),
                    key.blockSize(),
                    key.algorithm(),
                    key.workload(),
                    group.size(),

                    calculateStatistics(
                        throughputValues
                    ),

                    calculateStatistics(
                        timeValues
                    ),

                    calculateStatistics(
                        successValues
                    ),

                    calculateStatistics(
                        fragmentationValues
                    ),

                    calculateStatistics(
                        replayValues
                    )
                );

            summaries.add(summary);
        }

        summaries.sort(
            Comparator
                .comparingInt(
                    ScalabilitySummary::totalBlocks
                )
                .thenComparing(
                    ScalabilitySummary::algorithm
                )
        );

        return summaries;
    }

    // =========================================
    // EXPORT SUMMARY STATISTICS
    // =========================================

    public static void exportSummary(
            Path file,
            List<ScalabilitySummary> summaries)
            throws IOException {

        try (BufferedWriter writer =
                Files.newBufferedWriter(
                    file,
                    StandardCharsets.UTF_8
                )) {

            writer.write(

                "total_blocks,"
                + "memory_exponent,"
                + "block_size_bytes,"
                + "simulated_memory_mib,"
                + "algorithm,"
                + "workload,"
                + "trials,"
                + "metric,"
                + "unit,"
                + "mean,"
                + "sample_standard_deviation,"
                + "minimum,"
                + "maximum"

            );

            writer.newLine();

            for (ScalabilitySummary summary :
                    summaries) {

                writeSummaryRow(

                    writer,
                    summary,

                    "request_throughput",

                    "operations_per_second",

                    summary.throughput()
                );

                writeSummaryRow(

                    writer,
                    summary,

                    "time_per_operation",

                    "nanoseconds",

                    summary.timePerOperation()
                );

                writeSummaryRow(

                    writer,
                    summary,

                    "allocation_success_rate",

                    "percent",

                    summary.allocationSuccessRate()
                );

                writeSummaryRow(

                    writer,
                    summary,

                    "average_external_fragmentation",

                    "percent",

                    summary.externalFragmentation()
                );

                writeSummaryRow(

                    writer,
                    summary,

                    "replay_wall_time",

                    "seconds",

                    summary.replayWallTime()
                );
            }
        }
    }

    // =========================================
    // WRITE ONE STATISTICAL SUMMARY ROW
    // =========================================

    private static void writeSummaryRow(
            BufferedWriter writer,
            ScalabilitySummary summary,
            String metric,
            String unit,
            Statistics statistics)
            throws IOException {

        String line = String.join(

            ",",

            Integer.toString(
                summary.totalBlocks()
            ),

            Integer.toString(
                Integer.numberOfTrailingZeros(
                    summary.totalBlocks()
                )
            ),

            Integer.toString(
                summary.blockSize()
            ),

            format(
                calculateMemoryMiB(
                    summary.totalBlocks(),
                    summary.blockSize()
                )
            ),

            summary.algorithm().name(),

            summary.workload(),

            Integer.toString(
                summary.trials()
            ),

            metric,

            unit,

            format(
                statistics.mean()
            ),

            format(
                statistics.standardDeviation()
            ),

            format(
                statistics.minimum()
            ),

            format(
                statistics.maximum()
            )
        );

        writer.write(line);

        writer.newLine();
    }

    // =========================================
    // CALCULATE DESCRIPTIVE STATISTICS
    // =========================================
    // Uses Welford's online algorithm.
    //
    // Sample variance = M2 / (n - 1)
    // =========================================

    private static Statistics calculateStatistics(
            List<Double> values) {

        if (values == null || values.isEmpty()) {

            throw new IllegalArgumentException(
                "Statistical values are required."
            );
        }

        int count = 0;

        double mean = 0.0;

        double m2 = 0.0;

        double minimum =
            Double.POSITIVE_INFINITY;

        double maximum =
            Double.NEGATIVE_INFINITY;

        for (double value : values) {

            if (!Double.isFinite(value)) {

                throw new IllegalArgumentException(
                    "Invalid statistical value."
                );
            }

            count++;

            double delta =
                value - mean;

            mean += delta / count;

            double delta2 =
                value - mean;

            m2 += delta * delta2;

            minimum =
                Math.min(minimum, value);

            maximum =
                Math.max(maximum, value);
        }

        double standardDeviation =
            count > 1

            ? Math.sqrt(
                Math.max(
                    0.0,
                    m2 / (count - 1)
                )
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
    // CALCULATE TIME PER EXECUTED OPERATION
    // =========================================
    //
    // Throughput = operations / second
    //
    // Time per operation =
    // 1,000,000,000 / throughput
    //
    // Result is expressed in nanoseconds.
    // =========================================

    private static double calculateTimePerOperation(
            double throughput) {

        if (!Double.isFinite(throughput)
                || throughput <= 0.0) {

            throw new IllegalArgumentException(
                "Throughput must be positive and finite."
            );
        }

        return 1_000_000_000.0 / throughput;
    }

    // =========================================
    // CALCULATE SIMULATED MEMORY SIZE
    // =========================================

    private static double calculateMemoryMiB(
            int totalBlocks,
            int blockSize) {

        long totalBytes =
            (long) totalBlocks * blockSize;

        return totalBytes
            / (1024.0 * 1024.0);
    }

    // =========================================
    // VALIDATE INPUT RESULTS
    // =========================================

    private static void validateResults(
            List<BenchmarkResult> results) {

        if (results == null || results.isEmpty()) {

            throw new IllegalArgumentException(
                "Scalability benchmark results "
                + "are required."
            );
        }

        BenchmarkResult first =
            results.get(0);

        if (first == null) {

            throw new IllegalArgumentException(
                "Null benchmark result."
            );
        }

        for (BenchmarkResult result : results) {

            if (result == null
                    || result.metrics() == null) {

                throw new IllegalArgumentException(
                    "Invalid benchmark result."
                );
            }

            int n = result.totalBlocks();

            // Current scalability experiment
            // uses powers of two only.

            if (n <= 0 || (n & (n - 1)) != 0) {

                throw new IllegalArgumentException(
                    "Memory size must be a power of two."
                );
            }

            // All parameters except memory size,
            // algorithm, and trial must stay fixed.

            if (result.blockSize()
                    != first.blockSize()

                    || result.processCount()
                    != first.processCount()

                    || result.requestCount()
                    != first.requestCount()

                    || result.externalSamplingInterval()
                    != first.externalSamplingInterval()

                    || result.sizeDistribution()
                    != first.sizeDistribution()

                    || result.releasePattern()
                    != first.releasePattern()) {

                throw new IllegalArgumentException(
                    "Inconsistent scalability "
                    + "experiment parameters."
                );
            }

            if (!result.metrics().validateCounters()) {

                throw new IllegalStateException(
                    "Invalid performance counters."
                );
            }

            calculateTimePerOperation(
                result.metrics().getRequestThroughput()
            );
        }
    }

    // =========================================
    // FORMAT CSV NUMERIC VALUES
    // =========================================

    private static String format(double value) {

        // A single trial has no sample
        // standard deviation.

        if (!Double.isFinite(value)) {

            return "";
        }

        return String.format(
            Locale.US,
            "%.9f",
            value
        );
    }
}
