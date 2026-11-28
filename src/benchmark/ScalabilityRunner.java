
package benchmark;

import java.util.ArrayList;
import java.util.List;
import java.util.HashSet;
import java.util.Set;

import benchmark.BenchmarkRunner.Algorithm;
import benchmark.BenchmarkRunner.BenchmarkResult;

import benchmark.WorkloadGenerator.SizeDistribution;
import benchmark.WorkloadGenerator.ReleasePattern;

import model.MemoryConfig;

public class ScalabilityRunner {

    // =========================================
    // SCALABILITY EXPERIMENT CONFIGURATION
    // =========================================

    private static final int[] MEMORY_SIZES = {

        1 << 16,
        1 << 18,
        1 << 20,
        1 << 22
    };

    private static final int BLOCK_SIZE = 32;

    private static final int PROCESS_COUNT = 100;

    private static final int REQUEST_COUNT = 100_000;

    private static final int WARMUP_RUNS = 2;

    private static final int MEASURED_TRIALS = 5;

    private static final int SAMPLING_INTERVAL = 1_000;

    private static final long BASE_SEED = 2026L;

    // Naive is included only up to N = 2^18.

    private static final int NAIVE_MAX_BLOCKS =
        1 << 18;

    // =========================================
    // WORKLOAD CONFIGURATION
    // =========================================

    private static final SizeDistribution SIZE =
        SizeDistribution.MIXED;

    private static final ReleasePattern PATTERN =
        ReleasePattern.RANDOM;

    // =========================================
    // EXECUTE SCALABILITY EXPERIMENT
    // =========================================

    public List<BenchmarkResult> run() {

        List<BenchmarkResult> allResults =
            new ArrayList<>();

        printConfiguration();

        long batchStart = System.nanoTime();

        for (int totalBlocks : MEMORY_SIZES) {

            printMemorySize(totalBlocks);

            // Create memory configuration.

            MemoryConfig config =
                new MemoryConfig(
                    totalBlocks,
                    BLOCK_SIZE,
                    PROCESS_COUNT
                );

            // Select algorithms based on memory size.

            List<Algorithm> selectedAlgorithms =
                selectAlgorithms(totalBlocks);

            System.out.println(
                "Selected Algorithms: "
                + selectedAlgorithms
            );

            // Create benchmark runner using
            // identical experimental parameters.

            BenchmarkRunner runner =
                new BenchmarkRunner(
                    config,
                    REQUEST_COUNT,
                    WARMUP_RUNS,
                    MEASURED_TRIALS,
                    SAMPLING_INTERVAL,
                    BASE_SEED
                );

            long sizeStart = System.nanoTime();

            // Execute the Mixed Random workload
            // for the selected memory size.

            List<BenchmarkResult> sizeResults =
                runner.runWorkload(
                    SIZE,
                    PATTERN,
                    selectedAlgorithms
                );

            // Validate the recorded results.

            validateSizeResults(
                totalBlocks,
                selectedAlgorithms,
                sizeResults
            );

            allResults.addAll(sizeResults);

            double elapsedSeconds =
                (System.nanoTime() - sizeStart)
                / 1_000_000_000.0;

            System.out.println(
                "\n----------------------------------------"
            );

            System.out.println(
                "MEMORY SIZE COMPLETED"
            );

            System.out.println(
                "Total Blocks: " + totalBlocks
            );

            System.out.println(
                "Recorded Results: "
                + sizeResults.size()
            );

            System.out.printf(
                "Elapsed Time: %.3f seconds%n",
                elapsedSeconds
            );

            System.out.println(
                "Validation: PASSED"
            );

            System.out.println(
                "----------------------------------------"
            );
        }

        // Validate the complete experiment.

        validateAllResults(allResults);

        double batchSeconds =
            (System.nanoTime() - batchStart)
            / 1_000_000_000.0;

        printCompletion(
            allResults.size(),
            batchSeconds
        );

        return allResults;
    }

    // =========================================
    // SELECT ALGORITHMS
    // =========================================

    private List<Algorithm> selectAlgorithms(
            int totalBlocks) {

        if (totalBlocks <= NAIVE_MAX_BLOCKS) {

            return List.of(
                Algorithm.NAIVE,
                Algorithm.IMPROVED,
                Algorithm.OWNER_AWARE,
                Algorithm.TREAP_FIRST_FIT
            );
        }

        // Skip Naive at larger memory sizes
        // to limit experimental execution time.

        return List.of(
            Algorithm.IMPROVED,
            Algorithm.OWNER_AWARE,
            Algorithm.TREAP_FIRST_FIT
        );
    }

    // =========================================
    // VALIDATE RESULTS FOR ONE MEMORY SIZE
    // =========================================

    private void validateSizeResults(
            int totalBlocks,
            List<Algorithm> selectedAlgorithms,
            List<BenchmarkResult> results) {

        int expectedResults =
            selectedAlgorithms.size()
            * MEASURED_TRIALS;

        if (results.size() != expectedResults) {

            throw new IllegalStateException(
                "Incorrect result count for N = "
                + totalBlocks
                + ". Expected: "
                + expectedResults
                + ", Actual: "
                + results.size()
            );
        }

        Set<String> recordedTrials =
            new HashSet<>();

        for (BenchmarkResult result : results) {

            // Validate memory size.

            if (result.totalBlocks() != totalBlocks) {

                throw new IllegalStateException(
                    "Incorrect memory size."
                );
            }

            // Validate algorithm selection.

            if (!selectedAlgorithms.contains(
                    result.algorithm())) {

                throw new IllegalStateException(
                    "Unexpected algorithm configuration."
                );
            }

            // Validate controlled parameters.

            if (result.blockSize() != BLOCK_SIZE

                    || result.processCount()
                        != PROCESS_COUNT

                    || result.requestCount()
                        != REQUEST_COUNT

                    || result.externalSamplingInterval()
                        != SAMPLING_INTERVAL) {

                throw new IllegalStateException(
                    "Inconsistent benchmark parameters."
                );
            }

            // Validate workload configuration.

            if (result.sizeDistribution() != SIZE
                    || result.releasePattern() != PATTERN) {

                throw new IllegalStateException(
                    "Incorrect workload configuration."
                );
            }

            // Validate measured trial number.

            if (result.trial() < 1
                    || result.trial() > MEASURED_TRIALS) {

                throw new IllegalStateException(
                    "Invalid measured trial number."
                );
            }

            // Prevent duplicate recorded trials.

            String trialKey =
                result.algorithm().name()
                + "_" + result.trial();

            if (!recordedTrials.add(trialKey)) {

                throw new IllegalStateException(
                    "Duplicate recorded trial: "
                    + trialKey
                );
            }

            // Validate performance counters.

            if (!result.metrics().validateCounters()) {

                throw new IllegalStateException(
                    "Invalid performance counters."
                );
            }

            // Validate logical request count.

            if (result.metrics().getTotalRequests()
                    != REQUEST_COUNT) {

                throw new IllegalStateException(
                    "Incorrect processed request count."
                );
            }

            // Valid generated workloads should not
            // produce unexpected deallocation failures.

            if (result.metrics()
                    .getFailedDeallocations() != 0) {

                throw new IllegalStateException(
                    "Unexpected deallocation failure."
                );
            }
        }

        // Confirm that algorithms within each trial
        // received the same workload and treap seeds.

        for (int trial = 1;
                trial <= MEASURED_TRIALS;
                trial++) {

            Long workloadSeed = null;
            Long treapSeed = null;

            for (BenchmarkResult result : results) {

                if (result.trial() != trial) {
                    continue;
                }

                if (workloadSeed == null) {

                    workloadSeed =
                        result.workloadSeed();

                    treapSeed =
                        result.treapSeed();

                } else if (

                        workloadSeed.longValue()
                            != result.workloadSeed()

                        || treapSeed.longValue()
                            != result.treapSeed()) {

                    throw new IllegalStateException(
                        "Inconsistent seeds within trial "
                        + trial
                    );
                }
            }
        }
    }

    // =========================================
    // VALIDATE COMPLETE EXPERIMENT
    // =========================================

    private void validateAllResults(
            List<BenchmarkResult> results) {

        int expectedResults =
            getExpectedMeasuredRuns();

        if (results.size() != expectedResults) {

            throw new IllegalStateException(
                "Incomplete scalability experiment."
                + " Expected: " + expectedResults
                + ", Actual: " + results.size()
            );
        }

        Set<String> uniqueResults =
            new HashSet<>();

        for (BenchmarkResult result : results) {

            String key =
                result.totalBlocks()
                + "_"
                + result.algorithm().name()
                + "_"
                + result.trial();

            if (!uniqueResults.add(key)) {

                throw new IllegalStateException(
                    "Duplicate benchmark result: "
                    + key
                );
            }
        }
    }

    // =========================================
    // EXPECTED MEASURED RUNS
    // =========================================

    public int getExpectedMeasuredRuns() {

        int total = 0;

        for (int totalBlocks : MEMORY_SIZES) {

            total +=
                selectAlgorithms(totalBlocks).size()
                * MEASURED_TRIALS;
        }

        return total;
    }

    // =========================================
    // EXPECTED WARM-UP RUNS
    // =========================================

    public int getExpectedWarmupRuns() {

        int total = 0;

        for (int totalBlocks : MEMORY_SIZES) {

            total +=
                selectAlgorithms(totalBlocks).size()
                * WARMUP_RUNS;
        }

        return total;
    }

    // =========================================
    // DISPLAY EXPERIMENT CONFIGURATION
    // =========================================

    public void printConfiguration() {

        System.out.println(
            "\n========================================"
        );

        System.out.println(
            "SCALABILITY SANITY CHECK"
        );

        System.out.println(
            "========================================"
        );

        System.out.println(
            "Memory Sizes: "
            + "2^16, 2^18, 2^20, 2^22"
        );

        System.out.println(
            "Block Size: "
            + BLOCK_SIZE + " bytes"
        );

        System.out.println(
            "Processes: " + PROCESS_COUNT
        );

        System.out.println(
            "Requests per Run: " + REQUEST_COUNT
        );

        System.out.println(
            "Workload: "
            + SIZE.name()
            + "_"
            + PATTERN.name()
        );

        System.out.println(
            "Warm-up Runs: " + WARMUP_RUNS
        );

        System.out.println(
            "Measured Trials: "
            + MEASURED_TRIALS
        );

        System.out.println(
            "Sampling Interval: "
            + SAMPLING_INTERVAL
        );

        System.out.println(
            "Base Seed: " + BASE_SEED
        );

        System.out.println(
            "Naive Maximum Blocks: "
            + NAIVE_MAX_BLOCKS
        );

        System.out.println(
            "Expected Measured Runs: "
            + getExpectedMeasuredRuns()
        );

        System.out.println(
            "Expected Warm-up Runs: "
            + getExpectedWarmupRuns()
        );

        System.out.println(
            "========================================"
        );
    }

    // =========================================
    // DISPLAY CURRENT MEMORY SIZE
    // =========================================

    private void printMemorySize(
            int totalBlocks) {

        int exponent =
            Integer.numberOfTrailingZeros(
                totalBlocks
            );

        double memoryMiB =
            ((long) totalBlocks * BLOCK_SIZE)
            / (1024.0 * 1024.0);

        System.out.println(
            "\n========================================"
        );

        System.out.println(
            "TESTING MEMORY SIZE: 2^" + exponent
        );

        System.out.println(
            "Total Blocks: " + totalBlocks
        );

        System.out.printf(
            "Simulated Memory: %.2f MiB%n",
            memoryMiB
        );

        System.out.println(
            "========================================"
        );
    }

    // =========================================
    // DISPLAY EXPERIMENT COMPLETION
    // =========================================

    private void printCompletion(
            int recordedResults,
            double batchSeconds) {

        System.out.println(
            "\n========================================"
        );

        System.out.println(
            "SCALABILITY EXPERIMENT COMPLETED"
        );

        System.out.println(
            "========================================"
        );

        System.out.println(
            "Recorded Results: " + recordedResults
        );

        System.out.println(
            "Expected Results: "
            + getExpectedMeasuredRuns()
        );

        System.out.println(
            "Excluded Warm-up Runs: "
            + getExpectedWarmupRuns()
        );

        System.out.printf(
            "Total Batch Time: %.3f seconds%n",
            batchSeconds
        );

        System.out.println(
            "Validation Status: PASSED"
        );

        System.out.println(
            "========================================"
        );
    }
}
