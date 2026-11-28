
package app;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import java.util.List;
import java.util.Locale;
import java.util.Scanner;

import benchmark.BenchmarkRunner;
import benchmark.BenchmarkRunner.BenchmarkResult;

import benchmark.CsvExporter;
import benchmark.GraphExporter;

import benchmark.ScalabilityRunner;
import benchmark.ScalabilityCsvExporter;
import benchmark.ScalabilityCsvExporter.ScalabilitySummary;
import benchmark.ScalabilityGraphExporter;

import model.MemoryConfig;

public class BenchmarkApp {

    private static final long BASE_SEED = 2026L;

    // =========================================
    // EXPERIMENT CONFIGURATION
    // =========================================

    private record ExperimentConfig(

        String name,

        int totalBlocks,
        int blockSize,
        int processCount,

        int requestCount,

        int warmupRuns,
        int measuredTrials,

        int externalSamplingInterval,

        long seed

    ) {}

    // =========================================
    // MAIN APPLICATION
    // =========================================

    public static void main(String[] args) {

        Locale.setDefault(Locale.US);

        try (Scanner scanner = new Scanner(System.in)) {

            while (true) {

                printMenu();

                int choice = readInt(
                    scanner,
                    "Select an option: ",
                    0,
                    6
                );

                if (choice == 0) {

                    System.out.println(
                        "\nBenchmark application closed."
                    );

                    break;
                }

                if (choice == 5) {

                    printSystemInformation();

                    continue;
                }

                try {

                    // =========================
                    // SCALABILITY SANITY CHECK
                    // =========================

                    if (choice == 6) {

                        ScalabilityRunner scalabilityRunner =
                            new ScalabilityRunner();

                        scalabilityRunner.printConfiguration();

                        System.out.print(
                            "\nProceed with scalability experiment? "
                            + "(Y/N): "
                        );

                        String confirmation =
                            scanner.nextLine().trim();

                        if (!confirmation.equalsIgnoreCase("Y")) {

                            System.out.println(
                                "Experiment cancelled."
                            );

                            continue;
                        }

                        runScalabilityExperiment(
                            scalabilityRunner
                        );

                        continue;
                    }

                    // =========================
                    // ORIGINAL EXPERIMENTS
                    // =========================

                    ExperimentConfig experiment =
                        selectExperiment(
                            choice,
                            scanner
                        );

                    printExperimentSummary(
                        experiment
                    );

                    System.out.print(
                        "\nProceed with this experiment? (Y/N): "
                    );

                    String confirmation =
                        scanner.nextLine().trim();

                    if (!confirmation.equalsIgnoreCase("Y")) {

                        System.out.println(
                            "Experiment cancelled."
                        );

                        continue;
                    }

                    runExperiment(experiment);

                } catch (IOException | RuntimeException e) {

                    System.out.println(
                        "\nEXPERIMENT FAILED"
                    );

                    System.out.println(
                        "Reason: " + e.getMessage()
                    );

                    e.printStackTrace();

                } catch (OutOfMemoryError e) {

                    System.out.println(
                        "\nINSUFFICIENT JVM MEMORY"
                    );

                    System.out.println(
                        "Use a smaller memory configuration "
                        + "or review your JVM heap settings."
                    );

                    return;
                }
            }
        }
    }

    // =========================================
    // MAIN MENU
    // =========================================

    private static void printMenu() {

        System.out.println(
            "\n========================================"
        );

        System.out.println(
            "OWNER-AWARE FAST FIT"
        );

        System.out.println(
            "CONTIGUOUS HEAP ALLOCATION BENCHMARK"
        );

        System.out.println(
            "========================================"
        );

        System.out.println("1. Smoke Test");
        System.out.println("2. Pilot Experiment");
        System.out.println("3. Full Experiment");
        System.out.println("4. Custom Experiment");
        System.out.println("5. System Information");
        System.out.println("6. Scalability Sanity Check");
        System.out.println("0. Exit");

        System.out.println(
            "========================================"
        );
    }

    // =========================================
    // SELECT ORIGINAL EXPERIMENT CONFIGURATION
    // =========================================

    private static ExperimentConfig selectExperiment(
            int choice,
            Scanner scanner) {

        return switch (choice) {

            // SMOKE TEST

            case 1 -> new ExperimentConfig(

                "SMOKE_TEST",

                1024,
                32,
                4,

                10000,

                1,
                3,

                1000,

                BASE_SEED
            );

            // PILOT EXPERIMENT

            case 2 -> new ExperimentConfig(

                "PILOT_EXPERIMENT",

                65536,
                32,
                100,

                100000,

                2,
                5,

                1000,

                BASE_SEED
            );

            // FULL EXPERIMENT

            case 3 -> new ExperimentConfig(

                "FULL_EXPERIMENT",

                1048576,
                32,
                100,

                500000,

                3,
                30,

                1000,

                BASE_SEED
            );

            // CUSTOM EXPERIMENT

            case 4 -> readCustomExperiment(scanner);

            default -> throw new IllegalArgumentException(
                "Invalid experiment option."
            );
        };
    }

    // =========================================
    // CUSTOM EXPERIMENT
    // =========================================

    private static ExperimentConfig readCustomExperiment(
            Scanner scanner) {

        System.out.println(
            "\n========================================"
        );

        System.out.println("CUSTOM EXPERIMENT");

        System.out.println(
            "========================================"
        );

        int totalBlocks = readInt(

            scanner,

            "Total memory blocks: ",

            1,

            Integer.MAX_VALUE
        );

        int blockSize = readInt(

            scanner,

            "Block size in bytes: ",

            1,

            Integer.MAX_VALUE
        );

        int processCount = readInt(

            scanner,

            "Number of processes (1-127): ",

            1,

            127
        );

        int requestCount = readInt(

            scanner,

            "Number of logical requests: ",

            1,

            Integer.MAX_VALUE - 1
        );

        int warmupRuns = readInt(

            scanner,

            "Warm-up runs per algorithm: ",

            0,

            1000
        );

        int measuredTrials = readInt(

            scanner,

            "Measured trials per algorithm: ",

            1,

            1000
        );

        int samplingInterval = readInt(

            scanner,

            "External fragmentation sampling interval: ",

            1,

            Integer.MAX_VALUE
        );

        long seed = readLong(

            scanner,

            "Base random seed: "
        );

        return new ExperimentConfig(

            "CUSTOM_EXPERIMENT",

            totalBlocks,
            blockSize,
            processCount,

            requestCount,

            warmupRuns,
            measuredTrials,

            samplingInterval,

            seed
        );
    }

    // =========================================
    // CREATE UNIQUE OUTPUT DIRECTORY
    // =========================================

    private static Path createOutputDirectory(
            String experimentName)
            throws IOException {

        String timestamp =
            LocalDateTime.now().format(

                DateTimeFormatter.ofPattern(
                    "yyyyMMdd_HHmmss_SSS"
                )
            );

        Path resultsRoot =
            Path.of("data", "results");

        Files.createDirectories(
            resultsRoot
        );

        return Files.createTempDirectory(

            resultsRoot,

            experimentName
                + "_"
                + timestamp
                + "_"
        );
    }

    // =========================================
    // EXECUTE ORIGINAL BENCHMARK EXPERIMENT
    // =========================================

    private static void runExperiment(
            ExperimentConfig experiment)
            throws IOException {

        validateExperiment(experiment);

        MemoryConfig config =
            new MemoryConfig(

                experiment.totalBlocks(),

                experiment.blockSize(),

                experiment.processCount()
            );

        Path outputDirectory =
            createOutputDirectory(
                experiment.name()
            );

        saveExperimentInformation(

            experiment,

            outputDirectory,

            "RUNNING",

            0,

            0
        );

        BenchmarkRunner runner =
            new BenchmarkRunner(

                config,

                experiment.requestCount(),

                experiment.warmupRuns(),

                experiment.measuredTrials(),

                experiment.externalSamplingInterval(),

                experiment.seed()
            );

        System.out.println(
            "\nStarting experiment..."
        );

        long experimentStart =
            System.nanoTime();

        int recordedResults = 0;

        try {

            List<BenchmarkResult> results =
                runner.runAll();

            long elapsedNanos =
                System.nanoTime()
                - experimentStart;

            recordedResults =
                results.size();

            long expectedRows =
                4L
                * 6
                * experiment.measuredTrials();

            if (recordedResults != expectedRows) {

                throw new IllegalStateException(

                    "Incorrect number of benchmark results."

                    + " Expected: "
                    + expectedRows

                    + ", Actual: "
                    + recordedResults
                );
            }

            // EXPORT ORIGINAL CSV FILES

            CsvExporter exporter =
                new CsvExporter();

            exporter.exportAll(

                results,

                outputDirectory
            );

            // EXPORT ORIGINAL GRAPHS

            GraphExporter graphExporter =
                new GraphExporter();

            graphExporter.exportAll(

                results,

                outputDirectory.resolve("graphs"),

                experiment.name()
            );

            // RECORD SUCCESSFUL COMPLETION

            saveExperimentInformation(

                experiment,

                outputDirectory,

                "COMPLETED",

                recordedResults,

                elapsedNanos
            );

            printCompletionSummary(

                experiment,

                recordedResults,

                elapsedNanos,

                outputDirectory
            );

        } catch (IOException | RuntimeException e) {

            try {

                saveExperimentInformation(

                    experiment,

                    outputDirectory,

                    "FAILED",

                    recordedResults,

                    System.nanoTime()
                        - experimentStart
                );

            } catch (IOException metadataError) {

                e.addSuppressed(
                    metadataError
                );
            }

            throw e;
        }
    }

    // =========================================
    // NEW: EXECUTE SCALABILITY EXPERIMENT
    // =========================================

    private static void runScalabilityExperiment(
            ScalabilityRunner runner)
            throws IOException {

        Path outputDirectory =
            createOutputDirectory(
                "SCALABILITY_SANITY_CHECK"
            );

        Path graphsDirectory =
            outputDirectory.resolve("graphs");

        Files.createDirectories(
            graphsDirectory
        );

        int recordedResults = 0;

        int summaryGroups = 0;

        int graphCount = 0;

        long elapsedNanos = 0;

        // SAVE INITIAL METADATA

        saveScalabilityInformation(

            outputDirectory,

            runner,

            "RUNNING",

            recordedResults,

            summaryGroups,

            graphCount,

            elapsedNanos
        );

        System.out.println(
            "\nStarting Scalability Sanity Check..."
        );

        System.out.println(
            "Output directory: "
            + outputDirectory.toAbsolutePath()
        );

        long experimentStart =
            System.nanoTime();

        try {

            // =================================
            // RUN ALL MEMORY CONFIGURATIONS
            // =================================

            List<BenchmarkResult> results =
                runner.run();

            elapsedNanos =
                System.nanoTime()
                - experimentStart;

            recordedResults =
                results.size();

            // =================================
            // VALIDATE EXPECTED RESULT COUNT
            // =================================

            int expectedResults =
                runner.getExpectedMeasuredRuns();

            if (recordedResults != expectedResults) {

                throw new IllegalStateException(

                    "Incorrect scalability result count."

                    + " Expected: "
                    + expectedResults

                    + ", Actual: "
                    + recordedResults
                );
            }

            // =================================
            // EXPORT SCALABILITY CSV FILES
            // =================================

            List<ScalabilitySummary> summaries =
                ScalabilityCsvExporter.exportAll(

                    outputDirectory,

                    results
                );

            summaryGroups =
                summaries.size();

            // Expected groups:
            // 4 + 4 + 3 + 3 = 14.

            if (summaryGroups != 14) {

                throw new IllegalStateException(

                    "Incorrect scalability summary count."

                    + " Expected: 14"

                    + ", Actual: "
                    + summaryGroups
                );
            }

            for (ScalabilitySummary summary :
                    summaries) {

                if (summary.trials() != 5) {

                    throw new IllegalStateException(
                        "Each scalability group must "
                        + "contain 5 measured trials."
                    );
                }
            }

            // =================================
            // GENERATE SCALABILITY GRAPHS
            // =================================

            ScalabilityGraphExporter.exportAll(

                graphsDirectory,

                summaries
            );

            graphCount = 4;

            // =================================
            // VALIDATE GENERATED OUTPUT FILES
            // =================================

            validateScalabilityFiles(
                outputDirectory
            );

            // =================================
            // SAVE COMPLETED EXPERIMENT METADATA
            // =================================

            saveScalabilityInformation(

                outputDirectory,

                runner,

                "COMPLETED",

                recordedResults,

                summaryGroups,

                graphCount,

                elapsedNanos
            );

            // =================================
            // DISPLAY COMPLETION SUMMARY
            // =================================

            printScalabilityCompletion(

                outputDirectory,

                runner,

                recordedResults,

                summaryGroups,

                elapsedNanos
            );

        } catch (IOException | RuntimeException e) {

            if (elapsedNanos == 0) {

                elapsedNanos =
                    System.nanoTime()
                    - experimentStart;
            }

            try {

                saveScalabilityInformation(

                    outputDirectory,

                    runner,

                    "FAILED",

                    recordedResults,

                    summaryGroups,

                    graphCount,

                    elapsedNanos
                );

            } catch (IOException metadataError) {

                e.addSuppressed(
                    metadataError
                );
            }

            throw e;

        } catch (OutOfMemoryError e) {

            if (elapsedNanos == 0) {

                elapsedNanos =
                    System.nanoTime()
                    - experimentStart;
            }

            try {

                saveScalabilityInformation(

                    outputDirectory,

                    runner,

                    "FAILED",

                    recordedResults,

                    summaryGroups,

                    graphCount,

                    elapsedNanos
                );

            } catch (
                    IOException
                    | RuntimeException
                    | OutOfMemoryError metadataError) {

                // Metadata writing may also fail
                // if the JVM has exhausted memory.
            }

            throw e;
        }
    }

    // =========================================
    // NEW: VALIDATE SCALABILITY OUTPUT FILES
    // =========================================

    private static void validateScalabilityFiles(
            Path outputDirectory)
            throws IOException {

        List<String> expectedFiles = List.of(

            "scalability_raw_results.csv",

            "scalability_summary.csv",

            "graphs/01_scalability_throughput.png",

            "graphs/02_scalability_time_per_operation.png",

            "graphs/03_scalability_success_rate.png",

            "graphs/04_scalability_external_fragmentation.png"
        );

        for (String filename : expectedFiles) {

            Path file =
                outputDirectory.resolve(
                    filename
                );

            if (!Files.isRegularFile(file)) {

                throw new IOException(
                    "Missing output file: " + file
                );
            }

            if (Files.size(file) == 0) {

                throw new IOException(
                    "Empty output file: " + file
                );
            }
        }
    }

    // =========================================
    // ORIGINAL CONFIGURATION VALIDATION
    // =========================================

    private static void validateExperiment(
            ExperimentConfig experiment) {

        if (experiment.processCount() > 127) {

            throw new IllegalArgumentException(
                "The naive allocator supports "
                + "a maximum of 127 processes."
            );
        }

        long estimatedNaiveBytes =
            experiment.totalBlocks();

        long maxJvmHeap =
            Runtime.getRuntime().maxMemory();

        if (estimatedNaiveBytes >= maxJvmHeap) {

            throw new IllegalArgumentException(

                "The naive block ownership array alone "
                + "would exceed the JVM heap limit."
            );
        }

        if (estimatedNaiveBytes > maxJvmHeap / 4) {

            System.out.println(

                "\nWARNING: The naive allocator array "
                + "requires a substantial portion "
                + "of the available JVM heap."
            );
        }

        long simulatedBytes =

            (long) experiment.totalBlocks()
            * experiment.blockSize();

        long maximumSmallRequest =
            Math.min(
                10240L,
                simulatedBytes
            );

        long minimumLargeRequest =
            Math.max(
                1L,
                simulatedBytes / 64
            );

        if (minimumLargeRequest <= maximumSmallRequest) {

            System.out.println(

                "\nWARNING: Small and large allocation "
                + "size distributions overlap."
            );

            System.out.println(

                "Use these results for functional testing "
                + "rather than final workload comparisons."
            );
        }

        double averageSmallBytes =
            (maximumSmallRequest + 1.0) / 2.0;

        double estimatedSmallBlocks =

            averageSmallBytes
            / experiment.blockSize()
            + 0.5;

        double expectedDemandBlocks =

            estimatedSmallBlocks
            * experiment.requestCount();

        double targetBlocks =
            experiment.totalBlocks() * 0.90;

        if (expectedDemandBlocks < targetBlocks) {

            System.out.println(

                "\nWARNING: The small workload may not "
                + "reach the 90% target occupancy."
            );
        }
    }

    // =========================================
    // ORIGINAL EXPERIMENT SUMMARY
    // =========================================

    private static void printExperimentSummary(
            ExperimentConfig experiment) {

        long totalBytes =

            (long) experiment.totalBlocks()
            * experiment.blockSize();

        long measuredRuns =
            4L * 6 * experiment.measuredTrials();

        long warmupRuns =
            4L * 6 * experiment.warmupRuns();

        long measuredRequests =
            measuredRuns
            * experiment.requestCount();

        System.out.println(
            "\n========================================"
        );

        System.out.println(
            "EXPERIMENT CONFIGURATION"
        );

        System.out.println(
            "========================================"
        );

        System.out.println(
            "Experiment: " + experiment.name()
        );

        System.out.println("Algorithms: 4");

        System.out.println(
            "Workload Configurations: 6"
        );

        System.out.printf(

            "Memory Blocks: %,d%n",

            experiment.totalBlocks()
        );

        System.out.println(

            "Block Size: "
            + experiment.blockSize()
            + " bytes"
        );

        System.out.printf(

            "Simulated Memory: %,d bytes%n",

            totalBytes
        );

        System.out.printf(

            "Simulated Memory: %.2f MiB%n",

            totalBytes / (1024.0 * 1024.0)
        );

        System.out.println(

            "Processes: "
            + experiment.processCount()
        );

        System.out.printf(

            "Requests per Run: %,d%n",

            experiment.requestCount()
        );

        System.out.println(

            "Warm-up Runs per Algorithm: "
            + experiment.warmupRuns()
        );

        System.out.println(

            "Measured Trials per Algorithm: "
            + experiment.measuredTrials()
        );

        System.out.printf(

            "Total Warm-up Runs: %,d%n",

            warmupRuns
        );

        System.out.printf(

            "Total Measured Runs: %,d%n",

            measuredRuns
        );

        System.out.printf(

            "Total Measured Logical Requests: %,d%n",

            measuredRequests
        );

        System.out.println(

            "External Sampling Interval: "
            + experiment.externalSamplingInterval()
        );

        System.out.println(

            "Base Seed: "
            + experiment.seed()
        );
    }

    // =========================================
    // DISPLAY SYSTEM INFORMATION
    // =========================================

    private static void printSystemInformation() {

        Runtime runtime =
            Runtime.getRuntime();

        System.out.println(
            "\n========================================"
        );

        System.out.println(
            "SYSTEM INFORMATION"
        );

        System.out.println(
            "========================================"
        );

        System.out.println(

            "Operating System: "
            + System.getProperty("os.name")
        );

        System.out.println(

            "OS Version: "
            + System.getProperty("os.version")
        );

        System.out.println(

            "Architecture: "
            + System.getProperty("os.arch")
        );

        System.out.println(

            "Java Version: "
            + System.getProperty("java.version")
        );

        System.out.println(

            "Java Vendor: "
            + System.getProperty("java.vendor")
        );

        System.out.println(

            "JVM: "
            + System.getProperty("java.vm.name")
        );

        System.out.println(

            "Available Logical Processors: "
            + runtime.availableProcessors()
        );

        System.out.printf(

            "Maximum JVM Heap: %.2f MiB%n",

            runtime.maxMemory()
                / (1024.0 * 1024.0)
        );

        System.out.printf(

            "Current JVM Heap: %.2f MiB%n",

            runtime.totalMemory()
                / (1024.0 * 1024.0)
        );

        System.out.printf(

            "Free JVM Heap: %.2f MiB%n",

            runtime.freeMemory()
                / (1024.0 * 1024.0)
        );
    }

    // =========================================
    // SAVE ORIGINAL EXPERIMENT METADATA
    // =========================================

    private static void saveExperimentInformation(
            ExperimentConfig experiment,
            Path outputDirectory,
            String status,
            int resultCount,
            long elapsedNanos)
            throws IOException {

        String information = """

            OWNER-AWARE FAST FIT
            EXPERIMENT INFORMATION

            Status: %s
            Experiment: %s
            Recorded At: %s

            MEMORY CONFIGURATION

            Total Blocks: %d
            Block Size: %d bytes
            Total Simulated Memory: %d bytes
            Processes: %d

            BENCHMARK CONFIGURATION

            Algorithms: 4
            Workloads: 6
            Requests per Run: %d
            Warm-up Runs per Algorithm: %d
            Measured Trials per Algorithm: %d
            External Sampling Interval: %d
            Base Seed: %d

            SYSTEM INFORMATION

            Operating System: %s
            OS Version: %s
            Architecture: %s
            Java Version: %s
            Java Vendor: %s
            JVM: %s
            Available Logical Processors: %d
            Maximum JVM Heap: %.2f MiB

            RESULTS

            Recorded Results: %d
            Benchmark Batch Time: %.6f seconds

            NOTES

            Warm-up runs are excluded from raw results.

            Each measured trial uses an identical logical
            workload across all four algorithms.

            Allocator operation time excludes workload
            generation, request resolution, metrics
            collection, and fragmentation sampling.

            Replay wall time includes request processing
            and metrics collection.

            For completed experiments, batch time includes
            workload generation, warm-up runs, measured
            runs, and validation, but excludes final
            CSV and graph export.

            External fragmentation is sampled at a common
            configurable interval.

            Sample standard deviation uses n - 1.

            Graphs are generated automatically after the
            raw results and summary statistics are exported.

            Graph bars represent the mean of measured trials.
            Error bars represent plus or minus one sample
            standard deviation, with lower bounds clipped
            at zero when necessary.

            Smoke Test graphs are preliminary results
            intended for functional validation.

            """.formatted(

                status,

                experiment.name(),

                LocalDateTime.now(),

                experiment.totalBlocks(),

                experiment.blockSize(),

                (long) experiment.totalBlocks()
                    * experiment.blockSize(),

                experiment.processCount(),

                experiment.requestCount(),

                experiment.warmupRuns(),

                experiment.measuredTrials(),

                experiment.externalSamplingInterval(),

                experiment.seed(),

                System.getProperty("os.name"),

                System.getProperty("os.version"),

                System.getProperty("os.arch"),

                System.getProperty("java.version"),

                System.getProperty("java.vendor"),

                System.getProperty("java.vm.name"),

                Runtime.getRuntime()
                    .availableProcessors(),

                Runtime.getRuntime()
                    .maxMemory()
                    / (1024.0 * 1024.0),

                resultCount,

                elapsedNanos / 1_000_000_000.0
            );

        Files.writeString(

            outputDirectory.resolve(
                "experiment_info.txt"
            ),

            information
        );
    }

    // =========================================
    // NEW: SAVE SCALABILITY EXPERIMENT METADATA
    // =========================================

    private static void saveScalabilityInformation(
            Path outputDirectory,
            ScalabilityRunner runner,
            String status,
            int resultCount,
            int summaryGroups,
            int graphCount,
            long elapsedNanos)
            throws IOException {

        String information = """

            OWNER-AWARE FAST FIT
            SCALABILITY SANITY CHECK

            Status: %s
            Experiment: SCALABILITY_SANITY_CHECK
            Recorded At: %s

            PURPOSE

            This experiment provides supplementary
            empirical evidence for the a priori runtime
            analysis of the allocation algorithms.

            It is a descriptive scalability sanity check,
            not an additional formal hypothesis test.

            MEMORY CONFIGURATIONS

            N = 2^16 : 65,536 blocks
            N = 2^18 : 262,144 blocks
            N = 2^20 : 1,048,576 blocks
            N = 2^22 : 4,194,304 blocks

            Simulated Memory Sizes:
            2 MiB, 8 MiB, 32 MiB, and 128 MiB

            Block Size: 32 bytes
            Processes: 100

            ALGORITHM CONFIGURATIONS

            NAIVE:
            N = 2^16 and N = 2^18 only.

            IMPROVED:
            All four memory sizes.

            OWNER_AWARE:
            All four memory sizes.

            TREAP_FIRST_FIT:
            All four memory sizes.

            BENCHMARK CONFIGURATION

            Workload: MIXED_RANDOM
            Requests per Run: 100000
            Warm-up Runs per Algorithm and Size: 2
            Measured Trials per Algorithm and Size: 5
            External Sampling Interval: 1000
            Base Seed: 2026

            Expected Measured Runs: %d
            Expected Warm-up Runs: %d
            Expected Measured Logical Requests: %d
            Expected Statistical Groups: 14

            SYSTEM INFORMATION

            Operating System: %s
            OS Version: %s
            Architecture: %s
            Java Version: %s
            Java Vendor: %s
            JVM: %s
            Available Logical Processors: %d
            Maximum JVM Heap: %.2f MiB

            RESULTS

            Recorded Results: %d
            Statistical Groups: %d
            Summary CSV Metric Rows: %d
            Graphs Generated: %d
            Benchmark Batch Time: %.6f seconds

            METHODOLOGICAL NOTES

            Warm-up runs are excluded from measured results.

            Within each memory configuration and trial,
            all selected algorithms receive the same
            generated logical request sequence.

            Large request sizes scale with available
            simulated memory capacity. Consequently,
            workloads at different memory sizes do not
            necessarily contain identical requests.

            Algorithm execution order is randomized.

            Time per executed operation is calculated
            as 1,000,000,000 divided by request throughput.

            Statistical summaries are grouped by memory
            size and algorithm.

            Sample standard deviation uses n - 1.

            Graph points represent the arithmetic means
            of five measured trials.

            Error bars represent plus or minus one sample
            standard deviation.

            Naive is excluded from the two larger memory
            sizes to limit benchmark execution time.

            Missing Naive measurements are not estimated.

            For completed experiments, benchmark batch time
            excludes CSV export and graph generation.

            The experiment does not independently prove
            theoretical asymptotic complexity.

            """.formatted(

                status,

                LocalDateTime.now(),

                runner.getExpectedMeasuredRuns(),

                runner.getExpectedWarmupRuns(),

                (long) runner.getExpectedMeasuredRuns()
                    * 100_000,

                System.getProperty("os.name"),

                System.getProperty("os.version"),

                System.getProperty("os.arch"),

                System.getProperty("java.version"),

                System.getProperty("java.vendor"),

                System.getProperty("java.vm.name"),

                Runtime.getRuntime()
                    .availableProcessors(),

                Runtime.getRuntime()
                    .maxMemory()
                    / (1024.0 * 1024.0),

                resultCount,

                summaryGroups,

                summaryGroups * 5,

                graphCount,

                elapsedNanos / 1_000_000_000.0
            );

        Files.writeString(

            outputDirectory.resolve(
                "experiment_info.txt"
            ),

            information
        );
    }

    // =========================================
    // ORIGINAL EXPERIMENT COMPLETION SUMMARY
    // =========================================

    private static void printCompletionSummary(
            ExperimentConfig experiment,
            int resultCount,
            long elapsedNanos,
            Path outputDirectory) {

        System.out.println(
            "\n========================================"
        );

        System.out.println(
            "EXPERIMENT COMPLETED SUCCESSFULLY"
        );

        System.out.println(
            "========================================"
        );

        System.out.println(

            "Experiment: "
            + experiment.name()
        );

        System.out.println(
            "Algorithms Tested: 4"
        );

        System.out.println(
            "Workloads Tested: 6"
        );

        System.out.println(

            "Measured Trials per Algorithm: "
            + experiment.measuredTrials()
        );

        System.out.println(

            "Raw Result Rows: "
            + resultCount
        );

        System.out.println(
            "Summary Result Rows: 432"
        );

        System.out.println(
            "Graphs Generated: 6"
        );

        System.out.printf(

            "Benchmark Batch Time: %.4f seconds%n",

            elapsedNanos / 1_000_000_000.0
        );

        System.out.println(
            "\nGENERATED FILES"
        );

        System.out.println(
            "1. benchmark_raw_results.csv"
        );

        System.out.println(
            "2. benchmark_summary.csv"
        );

        System.out.println(
            "3. experiment_info.txt"
        );

        System.out.println(
            "4. graphs/01_allocation_success_rate.png"
        );

        System.out.println(
            "5. graphs/02_request_throughput.png"
        );

        System.out.println(
            "6. graphs/03_external_fragmentation.png"
        );

        System.out.println(
            "7. graphs/04_internal_fragmentation.png"
        );

        System.out.println(
            "8. graphs/05_memory_occupancy.png"
        );

        System.out.println(
            "9. graphs/06_execution_time.png"
        );

        System.out.println(
            "\nOutput Directory:"
        );

        System.out.println(
            outputDirectory.toAbsolutePath()
        );

        System.out.println(
            "\nOverall Result: PASSED"
        );
    }

    // =========================================
    // NEW: SCALABILITY COMPLETION SUMMARY
    // =========================================

    private static void printScalabilityCompletion(
            Path outputDirectory,
            ScalabilityRunner runner,
            int resultCount,
            int summaryGroups,
            long elapsedNanos) {

        System.out.println(
            "\n========================================"
        );

        System.out.println(
            "SCALABILITY SANITY CHECK COMPLETED"
        );

        System.out.println(
            "========================================"
        );

        System.out.println(
            "Memory Configurations Tested: 4"
        );

        System.out.println(
            "Workload Tested: MIXED_RANDOM"
        );

        System.out.println(
            "Measured Trials per Group: 5"
        );

        System.out.println(

            "Expected Measured Runs: "
            + runner.getExpectedMeasuredRuns()
        );

        System.out.println(

            "Recorded Measured Runs: "
            + resultCount
        );

        System.out.println(

            "Excluded Warm-up Runs: "
            + runner.getExpectedWarmupRuns()
        );

        System.out.println(

            "Statistical Groups: "
            + summaryGroups
        );

        System.out.println(

            "Raw CSV Rows: "
            + resultCount
        );

        System.out.println(

            "Summary CSV Rows: "
            + summaryGroups * 5
        );

        System.out.println(
            "Graphs Generated: 4"
        );

        System.out.printf(

            "Measured Logical Requests: %,d%n",

            (long) resultCount * 100_000
        );

        System.out.printf(

            "Benchmark Batch Time: %.4f seconds%n",

            elapsedNanos / 1_000_000_000.0
        );

        System.out.println(
            "\nGENERATED FILES"
        );

        System.out.println(
            "1. scalability_raw_results.csv"
        );

        System.out.println(
            "2. scalability_summary.csv"
        );

        System.out.println(
            "3. experiment_info.txt"
        );

        System.out.println(
            "4. graphs/01_scalability_throughput.png"
        );

        System.out.println(
            "5. graphs/02_scalability_time_per_operation.png"
        );

        System.out.println(
            "6. graphs/03_scalability_success_rate.png"
        );

        System.out.println(
            "7. graphs/04_scalability_external_fragmentation.png"
        );

        System.out.println(
            "\nOutput Directory:"
        );

        System.out.println(
            outputDirectory.toAbsolutePath()
        );

        System.out.println(
            "\nOverall Result: PASSED"
        );

        System.out.println(
            "========================================"
        );
    }

    // =========================================
    // READ VALIDATED INTEGER INPUT
    // =========================================

    private static int readInt(
            Scanner scanner,
            String prompt,
            int minimum,
            int maximum) {

        while (true) {

            System.out.print(prompt);

            String input =
                scanner.nextLine().trim();

            try {

                int value =
                    Integer.parseInt(input);

                if (value >= minimum
                        && value <= maximum) {

                    return value;
                }

            } catch (NumberFormatException e) {

                // Display validation message below.
            }

            System.out.println(

                "Invalid input. Enter a number between "

                + minimum

                + " and "

                + maximum

                + "."
            );
        }
    }

    // =========================================
    // READ VALIDATED LONG INPUT
    // =========================================

    private static long readLong(
            Scanner scanner,
            String prompt) {

        while (true) {

            System.out.print(prompt);

            String input =
                scanner.nextLine().trim();

            try {

                return Long.parseLong(input);

            } catch (NumberFormatException e) {

                System.out.println(
                    "Invalid input. Enter a valid integer."
                );
            }
        }
    }
}
