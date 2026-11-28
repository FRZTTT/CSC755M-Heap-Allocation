
# Contiguous Heap Allocation Algorithm Suite

## CSC755M — Design and Analysis of Algorithms

**De La Salle University**  
Term 1, Academic Year 2026–2027  
Machine Course Output 2 and 3 (MCO2 and MCO3)

### Authors

- Feranz C. Salonga
- Anthon Chris Ellys S. Sepacio

---

## 1. Project Overview

This project presents the design, implementation, and empirical
analysis of contiguous heap allocation algorithms using Java.

The study investigates the effects of free-space data structures,
memory placement strategies, and workload characteristics on
allocation performance, memory fragmentation, and computational
efficiency.

The proposed Owner-Aware Fast Fit algorithm utilizes an augmented
treap and process-specific home blocks to guide memory placement.

A Treap First Fit control variant is included to distinguish the
effects of the underlying data structure from those of the
owner-aware placement strategy.

## 2. Implemented Algorithms

| Algorithm | Data Structure | Placement Strategy |
|---|---|---|
| Naive | Byte array | First Fit |
| Improved | Doubly linked hole list | First Fit |
| Owner-Aware Fast Fit | Augmented treap | Owner-aware placement |
| Treap First Fit | Augmented treap | First Fit |

### Naive Allocator

Uses a block ownership array and sequentially searches memory
for a sufficiently large contiguous free region.

### Improved Allocator

Maintains a doubly linked list of free memory regions to reduce
unnecessary scanning of allocated memory blocks.

### Owner-Aware Fast Fit

Uses an augmented treap with process-specific home blocks to
guide allocation decisions while maintaining efficient
free-space searching.

### Treap First Fit (Control Variant)

Uses the same augmented treap structure as Owner-Aware Fast Fit
but retains conventional first-fit placement.

This variant serves as an experimental control.

## 3. Key Features

- Contiguous memory allocation and deallocation
- Strict process ownership validation
- Partial deallocation support
- Free-region splitting and coalescing
- Augmented treap with subtree maximum-length tracking
- Process-specific home-block placement
- Reproducible workload generation
- Automated correctness and functional testing
- Configurable benchmarking
- Randomized algorithm execution order
- JVM warm-up trials
- Automated CSV export
- Statistical aggregation
- Automatic PNG graph generation
- Supplementary scalability analysis

## 4. Technologies Used

| Technology | Purpose |
|---|---|
| Java 21 | Main programming language |
| Eclipse IDE | Development environment |
| Java Collections Framework | Ownership management and supporting structures |
| SplittableRandom | Reproducible workload generation |
| System.nanoTime() | Execution time measurement |
| Java AWT / Graphics2D | Performance graph generation |
| Java ImageIO | PNG image export |
| CSV | Experimental data storage |
| Git and GitHub | Version control and collaboration |

No external Java libraries are required for the core simulator
and benchmarking framework.

## 5. Project Structure

```text
CSC755M-Heap-Allocation/
│
├── src/
│   ├── allocator/
│   │   ├── HeapAllocator.java
│   │   ├── NaiveAllocator.java
│   │   ├── HoleListAllocator.java
│   │   └── TreapAllocator.java
│   │
│   ├── datastructure/
│   │   ├── HoleNode.java
│   │   ├── OwnershipTable.java
│   │   ├── TreapNode.java
│   │   └── AugmentedTreap.java
│   │
│   ├── model/
│   │   ├── MemoryConfig.java
│   │   ├── MemoryRequest.java
│   │   └── Allocation.java
│   │
│   ├── benchmark/
│   │   ├── BenchmarkRunner.java
│   │   ├── WorkloadGenerator.java
│   │   ├── MetricsTracker.java
│   │   ├── RequestReplayer.java
│   │   ├── CsvExporter.java
│   │   ├── GraphExporter.java
│   │   ├── ScalabilityRunner.java
│   │   ├── ScalabilityCsvExporter.java
│   │   └── ScalabilityGraphExporter.java
│   │
│   ├── app/
│   │   ├── BenchmarkApp.java
│   │   └── Demonstration classes
│   │
│   └── test/
│       └── CorrectnessTest.java
│
├── data/
│   ├── workloads/
│   └── results/
│       ├── SMOKE_TEST_.../
│       ├── PILOT_EXPERIMENT_.../
│       ├── CUSTOM_EXPERIMENT_.../
│       ├── FULL_EXPERIMENT_.../
│       └── SCALABILITY_SANITY_CHECK_.../
│
├── README.md
└── .gitignore
```

## 6. Performance Metrics

The benchmarking framework evaluates the following metrics:

| Metric | Unit |
|---|---|
| Allocation success rate | Percentage |
| Request throughput | Operations per second |
| Allocation throughput | Allocations per second |
| Successful allocation throughput | Successful allocations per second |
| Average external fragmentation | Percentage |
| Average internal fragmentation | Bytes |
| Average memory occupancy | Percentage |
| Allocator execution time | Nanoseconds |
| Replay wall time | Seconds |
| Average time per executed operation | Nanoseconds |

## 7. Workload Configurations

Three request-size distributions are implemented:

- Small
- Large
- Mixed

Two memory release patterns are implemented:

- Random release
- Grouped release

These combinations produce six workload configurations.

| ID | Workload |
|---|---|
| W1 | Small Random |
| W2 | Small Grouped |
| W3 | Large Random |
| W4 | Large Grouped |
| W5 | Mixed Random |
| W6 | Mixed Grouped |

Within each trial and memory configuration, all selected
algorithms receive the same logical request sequence.

## 8. Correctness and Functional Testing

Automated testing was conducted before the principal
performance experiments.

| Test Component | Tests | Passed | Failed |
|---|---:|---:|---:|
| Allocator correctness | 65 | 65 | 0 |
| Workload generation | 6 | 6 | 0 |
| Metrics tracking | 18 | 18 | 0 |
| Request replay | 16 | 16 | 0 |
| **Total** | **105** | **105** | **0** |

**Overall Test Pass Rate: 100%**

The tests cover allocation validity, ownership enforcement,
partial deallocation, hole coalescing, fragmentation,
workload reproducibility, and performance metric calculations.

Passing these tests establishes functional confidence within
the tested scenarios but does not constitute a formal proof
of correctness for every possible input.

## 9. Experimental Configurations

### 9.1 Preliminary Experiments

| Experiment | Memory Blocks | Requests per Run | Processes | Measured Trials per Group |
|---|---:|---:|---:|---:|
| Smoke Test | 1,024 | 10,000 | 4 | 3 |
| Pilot Experiment | 65,536 | 100,000 | 100 | 5 |
| Custom Experiment | 1,048,576 | 500,000 | 100 | 1 |

The preliminary experiments were conducted to verify the
benchmarking framework and evaluate the feasibility of
larger experimental configurations.

### 9.2 Full Experiment

The principal experiment evaluates all four algorithms
across all six workload configurations.

| Parameter | Value |
|---|---:|
| Memory blocks | 1,048,576 (2^20) |
| Block size | 32 bytes |
| Simulated memory | 32 MiB |
| Processes | 100 |
| Requests per run | 500,000 |
| Algorithms | 4 |
| Workloads | 6 |
| Warm-up trials per group | 3 |
| Measured trials per group | 30 |
| External fragmentation sampling interval | 1,000 |
| Base random seed | 2026 |
| Total measured benchmark runs | 720 |
| Total measured logical requests | 360,000,000 |
| Benchmark batch time | 6,529.372409 seconds |

**Status: COMPLETED**

### 9.3 Scalability Sanity Check

A supplementary experiment was conducted to examine
empirical performance across increasing memory sizes.

This experiment provides supporting evidence for the
theoretical runtime analysis and is not an additional
formal hypothesis test.

| Memory Size | Simulated Memory | Naive | Improved | Owner-Aware | Control |
|---|---:|---:|---:|---:|---:|
| 2^16 | 2 MiB | 5 | 5 | 5 | 5 |
| 2^18 | 8 MiB | 5 | 5 | 5 | 5 |
| 2^20 | 32 MiB | N/A | 5 | 5 | 5 |
| 2^22 | 128 MiB | N/A | 5 | 5 | 5 |

Additional configuration:

- Workload: Mixed Random
- Requests per run: 100,000
- Processes: 100
- Block size: 32 bytes
- Warm-up trials per group: 2
- Measured trials per group: 5
- Total measured benchmark runs: 70
- Total warm-up runs: 28
- Total measured logical requests: 7,000,000
- Benchmark batch time: 10.665411 seconds

**Status: COMPLETED**

The Naive allocator was excluded from the two larger memory
configurations to limit experimental execution time.

Large allocation sizes scale with simulated memory capacity.
Therefore, the generated request sequences are not necessarily
identical across memory sizes.

## 10. How to Run the Project

### Prerequisites

- Java Development Kit (JDK) 21
- Eclipse IDE or another compatible Java development environment

### Clone the Repository

Clone this repository using the GitHub Code button or Git.

### Import into Eclipse

1. Open Eclipse IDE.
2. Select File > Import.
3. Select Existing Projects into Workspace if Eclipse project
   configuration files are included.

   Otherwise, create a Java project using JavaSE-21 and copy
   the source files into its src directory.

4. Verify that the Java execution environment is JavaSE-21.
5. Ensure that there are no compilation errors.

### Run the Benchmark Application

Navigate to:

```text
src/app/BenchmarkApp.java
```

Right-click the file and select:

```text
Run As > Java Application
```

The following menu will be displayed:

```text
========================================
OWNER-AWARE FAST FIT
CONTIGUOUS HEAP ALLOCATION BENCHMARK
========================================

1. Smoke Test
2. Pilot Experiment
3. Full Experiment
4. Custom Experiment
5. System Information
6. Scalability Sanity Check
0. Exit

========================================
```

Enter the desired experiment option and confirm the
experimental configuration.

For first-time execution, the Smoke Test is recommended.

The Full Experiment requires considerably more execution time.

### Run Automated Correctness Tests

Navigate to:

```text
src/test/CorrectnessTest.java
```

Select:

```text
Run As > Java Application
```

Additional functional tests are available through the
demonstration classes for workload generation, metrics
tracking, and request replay.

## 11. Generated Experimental Outputs

Each experiment generates a unique output directory under:

```text
data/results/
```

### Standard Experiment Outputs

```text
experiment_info.txt
benchmark_raw_results.csv
benchmark_summary.csv

graphs/
├── 01_allocation_success_rate.png
├── 02_request_throughput.png
├── 03_external_fragmentation.png
├── 04_internal_fragmentation.png
├── 05_memory_occupancy.png
└── 06_execution_time.png
```

### Scalability Experiment Outputs

```text
experiment_info.txt
scalability_raw_results.csv
scalability_summary.csv

graphs/
├── 01_scalability_throughput.png
├── 02_scalability_time_per_operation.png
├── 03_scalability_success_rate.png
└── 04_scalability_external_fragmentation.png
```

The raw CSV files contain individual trial-level measurements.

The summary CSV files contain aggregated descriptive statistics,
including the arithmetic mean, sample standard deviation,
minimum, and maximum.

All generated graphs have a resolution of 2400 × 1500 pixels.

Error bars represent plus or minus one sample standard deviation
where applicable.

## 12. Experimental Environment

| System Parameter | Specification |
|---|---|
| Operating system | macOS |
| Architecture | ARM64 (aarch64) |
| Logical processors | 8 |
| Java version | 21.0.8 |
| Java vendor | Eclipse Adoptium |
| JVM | OpenJDK 64-Bit Server VM |
| Maximum JVM heap | 2048 MiB |

Experimental timings are specific to the machine and JVM
environment used during benchmarking.

## 13. Preliminary Empirical Observations

The completed experiments indicate the following descriptive
performance trends:

- The Naive allocator consistently exhibits lower request
  throughput than the other implementations.

- Treap First Fit performs particularly well under
  small-request workloads.

- The Improved Hole List allocator achieves the highest
  mean throughput under large and mixed workloads in the
  Full Experiment.

- Owner-Aware Fast Fit records higher average external
  fragmentation and lower allocation success rates than
  Treap First Fit across the six principal workloads.

- The scalability experiment indicates greater sensitivity
  to increasing memory size for the Naive allocator,
  while the other implementations exhibit smaller
  performance changes over the tested configurations.

These observations are descriptive findings and remain
subject to formal statistical analysis and interpretation.

The scalability results do not independently establish
the theoretical asymptotic complexity of the algorithms.

## 14. Project Status

### Implementation

- [x] Naive allocator
- [x] Improved allocator
- [x] Owner-Aware Fast Fit allocator
- [x] Treap First Fit control variant
- [x] Workload generator
- [x] Metrics tracker
- [x] Request replayer
- [x] Automated correctness testing
- [x] Benchmarking framework
- [x] CSV export
- [x] Graph generation

### Experimentation

- [x] Smoke Test
- [x] Pilot Experiment
- [x] Custom Experiment
- [x] Full Experiment
- [x] Scalability Sanity Check
- [ ] Formal statistical hypothesis testing

### Research Documentation

- [x] Algorithm design
- [x] Algorithm implementation documentation
- [ ] Final experimental methodology
- [ ] Statistical analysis
- [ ] Results and discussion
- [ ] Conclusion and recommendations
- [ ] Final research paper

## 15. Reproducibility

The experimental framework supports reproducibility through:

- Deterministic random seeds
- Identical logical workloads across algorithms within trials
- Recorded memory and workload configurations
- Fresh allocator instances for each benchmark run
- Randomized algorithm execution order
- Separate warm-up and measured trials
- Automated validation of benchmark counters
- Raw and aggregated experimental data
- Recorded system and JVM information

Previous experimental results are preserved in separate
output directories.

## 16. Academic Purpose

This repository was developed as part of the requirements
for CSC755M — Design and Analysis of Algorithms at
De La Salle University.

The project is intended for academic research,
experimental evaluation, and educational purposes.

The implementation and experimental results should not
be interpreted as production-ready memory management software.

---

**Project Status:** Implementation and benchmarking completed.
Statistical analysis and research documentation in progress.
