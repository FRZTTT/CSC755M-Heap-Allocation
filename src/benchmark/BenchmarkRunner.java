
package benchmark;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;

import allocator.HeapAllocator;
import allocator.NaiveAllocator;
import allocator.HoleListAllocator;
import allocator.TreapAllocator;

import benchmark.WorkloadGenerator.SizeDistribution;
import benchmark.WorkloadGenerator.ReleasePattern;

import model.MemoryConfig;
import model.MemoryRequest;

public class BenchmarkRunner {

    // =========================================
    // ALGORITHM CONFIGURATIONS
    // =========================================

    public enum Algorithm {

        NAIVE,
        IMPROVED,
        OWNER_AWARE,
        TREAP_FIRST_FIT
    }

    // =========================================
    // BENCHMARK RESULT RECORD
    // =========================================

    public record BenchmarkResult(

        Algorithm algorithm,

        SizeDistribution sizeDistribution,
        ReleasePattern releasePattern,

        int trial,
        long workloadSeed,
        long treapSeed,

        int executionOrder,

        int totalBlocks,
        int blockSize,
        int processCount,

        int requestCount,
        int externalSamplingInterval,

        long replayWallTimeNanos,

        int finalFreeBlocks,
        int finalLargestHole,

        double finalExternalFragmentation,

        MetricsTracker metrics

    ) {

        public String getWorkloadName() {

            return sizeDistribution.name()
                + "_" + releasePattern.name();
        }
    }

    // =========================================
    // BENCHMARK CONFIGURATION
    // =========================================

    private final MemoryConfig config;

    private final int requestCount;

    private final int warmupRuns;
    private final int measuredTrials;

    private final int externalSamplingInterval;

    private final long baseSeed;

    // =========================================
    // CONSTRUCTOR
    // =========================================

    public BenchmarkRunner(
            MemoryConfig config,
            int requestCount,
            int warmupRuns,
            int measuredTrials,
            int externalSamplingInterval,
            long baseSeed) {

        if (config == null) {

            throw new IllegalArgumentException(
                "Memory configuration is required."
            );
        }

        if (requestCount <= 0
                || warmupRuns < 0
                || measuredTrials <= 0
                || externalSamplingInterval <= 0) {

            throw new IllegalArgumentException(
                "Invalid benchmark configuration."
            );
        }

        this.config = config;
        this.requestCount = requestCount;

        this.warmupRuns = warmupRuns;
        this.measuredTrials = measuredTrials;

        this.externalSamplingInterval =
            externalSamplingInterval;

        this.baseSeed = baseSeed;
    }

    // =========================================
    // CREATE FRESH ALLOCATOR
    // =========================================

    private HeapAllocator createAllocator(
            Algorithm algorithm,
            long treapSeed) {

        return switch (algorithm) {

            case NAIVE ->
                new NaiveAllocator(config);

            case IMPROVED ->
                new HoleListAllocator(config);

            case OWNER_AWARE ->
                new TreapAllocator(
                    config,
                    true,
                    treapSeed
                );

            case TREAP_FIRST_FIT ->
                new TreapAllocator(
                    config,
                    false,
                    treapSeed
                );
        };
    }

    // =========================================
    // RUN ALL SIX WORKLOAD CONFIGURATIONS
    // =========================================

    public List<BenchmarkResult> runAll() {

        List<BenchmarkResult> results =
            new ArrayList<>();

        printConfiguration();

        for (SizeDistribution size :
                SizeDistribution.values()) {

            for (ReleasePattern pattern :
                    ReleasePattern.values()) {

                results.addAll(
                    runWorkload(size, pattern)
                );
            }
        }

        System.out.println(
            "\n========================================"
        );

        System.out.println(
            "BENCHMARK RUN COMPLETED"
        );

        System.out.println(
            "========================================"
        );

        System.out.println(
            "Total Recorded Results: "
            + results.size()
        );

        return results;
    }

    // =========================================
    // RUN ONE WORKLOAD USING ALL ALGORITHMS
    // =========================================
    // This method preserves compatibility with
    // the original benchmark experiments.
    // =========================================

    public List<BenchmarkResult> runWorkload(
            SizeDistribution size,
            ReleasePattern pattern) {

        return runWorkload(
            size,
            pattern,
            List.of(Algorithm.values())
        );
    }

    // =========================================
    // RUN ONE WORKLOAD USING SELECTED ALGORITHMS
    // =========================================
    // NEW METHOD FOR SCALABILITY TESTING
    // =========================================

    public List<BenchmarkResult> runWorkload(
            SizeDistribution size,
            ReleasePattern pattern,
            List<Algorithm> selectedAlgorithms) {

        // Validate workload configuration.

        if (size == null
                || pattern == null
                || selectedAlgorithms == null
                || selectedAlgorithms.isEmpty()) {

            throw new IllegalArgumentException(
                "Workload and at least one algorithm "
                + "are required."
            );
        }

        // Preserve the selected algorithm list.

        List<Algorithm> algorithms =
            List.copyOf(selectedAlgorithms);

        // Prevent duplicate algorithms.

        if (new HashSet<>(algorithms).size()
                != algorithms.size()) {

            throw new IllegalArgumentException(
                "Duplicate algorithms are not allowed."
            );
        }

        List<BenchmarkResult> results =
            new ArrayList<>();

        String workloadName =
            size.name() + "_" + pattern.name();

        System.out.println(
            "\n========================================"
        );

        System.out.println(
            "WORKLOAD: " + workloadName
        );

        System.out.println(
            "SELECTED ALGORITHMS: " + algorithms
        );

        System.out.println(
            "========================================"
        );

        // =====================================
        // JVM WARM-UP
        // =====================================

        for (int warmup = 1;
                warmup <= warmupRuns;
                warmup++) {

            long workloadSeed = createSeed(
                size,
                pattern,
                warmup,
                true
            );

            long treapSeed =
                workloadSeed ^ 0x5DEECE66DL;

            List<MemoryRequest> requests =
                generateWorkload(
                    size,
                    pattern,
                    workloadSeed
                );

            // Randomize selected algorithms only.

            List<Algorithm> order =
                createExecutionOrder(
                    workloadSeed,
                    algorithms
                );

            for (Algorithm algorithm : order) {

                // Warm-up results are intentionally
                // discarded.

                runSingle(
                    algorithm,
                    size,
                    pattern,
                    warmup,
                    workloadSeed,
                    treapSeed,
                    0,
                    requests
                );
            }

            System.out.println(
                "Warm-up "
                + warmup + "/" + warmupRuns
                + ": COMPLETED"
            );
        }

        // =====================================
        // MEASURED EXPERIMENTAL TRIALS
        // =====================================

        for (int trial = 1;
                trial <= measuredTrials;
                trial++) {

            long workloadSeed = createSeed(
                size,
                pattern,
                trial,
                false
            );

            long treapSeed =
                workloadSeed ^ 0x5DEECE66DL;

            // Generate the workload only once.
            // All selected algorithms receive
            // the same logical request sequence.

            List<MemoryRequest> requests =
                generateWorkload(
                    size,
                    pattern,
                    workloadSeed
                );

            // Randomize selected algorithms only.

            List<Algorithm> order =
                createExecutionOrder(
                    workloadSeed,
                    algorithms
                );

            System.out.println(
                "\nTrial "
                + trial + "/" + measuredTrials
            );

            System.out.println(
                "Workload Seed: " + workloadSeed
            );

            System.out.println(
                "Execution Order: " + order
            );

            int position = 1;

            for (Algorithm algorithm : order) {

                BenchmarkResult result = runSingle(
                    algorithm,
                    size,
                    pattern,
                    trial,
                    workloadSeed,
                    treapSeed,
                    position,
                    requests
                );

                results.add(result);

                printTrialResult(result);

                position++;
            }
        }

        return results;
    }

    // =========================================
    // GENERATE REPRODUCIBLE WORKLOAD
    // =========================================

    private List<MemoryRequest> generateWorkload(
            SizeDistribution size,
            ReleasePattern pattern,
            long seed) {

        WorkloadGenerator generator =
            new WorkloadGenerator(
                config,
                size,
                pattern,
                seed
            );

        return generator.generate(requestCount);
    }

    // =========================================
    // CREATE DETERMINISTIC SEEDS
    // =========================================

    private long createSeed(
            SizeDistribution size,
            ReleasePattern pattern,
            int trial,
            boolean warmup) {

        long seed = baseSeed;

        seed +=
            (long) size.ordinal() * 10_000_000L;

        seed +=
            (long) pattern.ordinal() * 1_000_000L;

        seed += trial;

        // Separate warm-up and measured seeds.

        if (warmup) {

            seed += 100_000_000L;
        }

        return seed;
    }

    // =========================================
    // RANDOMIZE SELECTED ALGORITHM ORDER
    // =========================================

    private List<Algorithm> createExecutionOrder(
            long seed,
            List<Algorithm> selectedAlgorithms) {

        List<Algorithm> algorithms =
            new ArrayList<>(selectedAlgorithms);

        Collections.shuffle(
            algorithms,
            new Random(
                seed ^ 0x9E3779B97F4A7C15L
            )
        );

        return algorithms;
    }

    // =========================================
    // EXECUTE SINGLE BENCHMARK RUN
    // =========================================

    private BenchmarkResult runSingle(
            Algorithm algorithm,
            SizeDistribution size,
            ReleasePattern pattern,
            int trial,
            long workloadSeed,
            long treapSeed,
            int executionOrder,
            List<MemoryRequest> requests) {

        // Always start with a fresh allocator.

        HeapAllocator allocator =
            createAllocator(
                algorithm,
                treapSeed
            );

        RequestReplayer replayer =
            new RequestReplayer(
                externalSamplingInterval
            );

        // Measure total replay wall time separately.

        long replayStart =
            System.nanoTime();

        MetricsTracker metrics =
            replayer.replay(
                allocator,
                requests
            );

        long replayWallTime =
            System.nanoTime() - replayStart;

        // =====================================
        // VALIDATE RESULTS
        // =====================================

        if (!metrics.validateCounters()) {

            throw new IllegalStateException(
                "Invalid benchmark counters."
            );
        }

        if (metrics.getTotalRequests()
                != requestCount) {

            throw new IllegalStateException(
                "Incorrect processed request count."
            );
        }

        if (metrics.getFailedDeallocations() != 0) {

            throw new IllegalStateException(
                "Unexpected deallocation failure."
            );
        }

        validateAllocator(allocator);

        // Record final memory state.

        int finalFreeBlocks =
            allocator.getFreeBlocks();

        int finalLargestHole =
            allocator.getLargestFreeHole();

        double finalFragmentation =
            finalFreeBlocks == 0
            ? 0.0
            : 1.0 - (double) finalLargestHole
                / finalFreeBlocks;

        return new BenchmarkResult(

            algorithm,

            size,
            pattern,

            trial,
            workloadSeed,
            treapSeed,

            executionOrder,

            config.getTotalBlocks(),
            config.getBlockSize(),
            config.getProcessCount(),

            requestCount,
            externalSamplingInterval,

            replayWallTime,

            finalFreeBlocks,
            finalLargestHole,

            finalFragmentation,

            metrics
        );
    }

    // =========================================
    // VALIDATE FINAL ALLOCATOR STRUCTURE
    // =========================================

    private void validateAllocator(
            HeapAllocator allocator) {

        if (allocator instanceof HoleListAllocator list) {

            if (!list.validateStructure()) {

                throw new IllegalStateException(
                    "Invalid final hole-list structure."
                );
            }

        } else if (allocator instanceof TreapAllocator treap) {

            if (!treap.validateStructure()) {

                throw new IllegalStateException(
                    "Invalid final treap structure."
                );
            }
        }

        int freeBlocks =
            allocator.getFreeBlocks();

        if (freeBlocks < 0
                || freeBlocks > config.getTotalBlocks()) {

            throw new IllegalStateException(
                "Invalid final free-block count."
            );
        }
    }

    // =========================================
    // DISPLAY INDIVIDUAL TRIAL RESULT
    // =========================================

    private void printTrialResult(
            BenchmarkResult result) {

        MetricsTracker metrics =
            result.metrics();

        System.out.printf(

            "%-18s | Success: %6.2f%% "
            + "| Ext. Frag.: %6.2f%% "
            + "| Throughput: %12.2f ops/sec%n",

            result.algorithm().name(),

            metrics.getAllocationSuccessRatePercent(),

            metrics.getAverageExternalFragmentationPercent(),

            metrics.getRequestThroughput()
        );
    }

    // =========================================
    // DISPLAY BENCHMARK CONFIGURATION
    // =========================================

    public void printConfiguration() {

        System.out.println(
            "========================================"
        );

        System.out.println(
            "OWNER-AWARE FAST FIT"
        );

        System.out.println(
            "BENCHMARK RUNNER"
        );

        System.out.println(
            "========================================"
        );

        System.out.println(
            "Total Blocks: "
            + config.getTotalBlocks()
        );

        System.out.println(
            "Block Size: "
            + config.getBlockSize()
            + " bytes"
        );

        System.out.println(
            "Total Simulated Memory: "
            + config.getTotalBytes()
            + " bytes"
        );

        System.out.println(
            "Processes: "
            + config.getProcessCount()
        );

        System.out.println(
            "Requests per Run: "
            + requestCount
        );

        System.out.println(
            "Warm-up Runs per Algorithm: "
            + warmupRuns
        );

        System.out.println(
            "Measured Trials per Algorithm: "
            + measuredTrials
        );

        System.out.println(
            "External Sampling Interval: "
            + externalSamplingInterval
        );

        System.out.println(
            "Base Seed: "
            + baseSeed
        );
    }
}
