
package benchmark;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

import java.awt.image.BufferedImage;

import java.io.IOException;

import java.nio.file.Files;
import java.nio.file.Path;

import java.util.List;
import java.util.Locale;

import java.util.function.ToDoubleFunction;

import javax.imageio.ImageIO;

import benchmark.BenchmarkRunner.Algorithm;
import benchmark.BenchmarkRunner.BenchmarkResult;

import benchmark.CsvExporter.Statistics;

import benchmark.WorkloadGenerator.SizeDistribution;
import benchmark.WorkloadGenerator.ReleasePattern;

public class GraphExporter {

    // =========================================
    // GRAPH CONFIGURATION
    // =========================================

    private static final int WIDTH = 2400;
    private static final int HEIGHT = 1500;

    private static final int LEFT = 220;
    private static final int RIGHT = 100;
    private static final int TOP = 240;
    private static final int BOTTOM = 220;

    private static final Color BACKGROUND =
        Color.WHITE;

    private static final Color TEXT =
        new Color(35, 40, 50);

    private static final Color GRID =
        new Color(220, 225, 230);

    // Consistent colors across all graphs.
    private static final Color[] COLORS = {

        new Color(66, 99, 160),    // Naive

        new Color(224, 155, 65),   // Improved

        new Color(46, 139, 105),   // Owner-Aware

        new Color(143, 107, 181)   // Treap First Fit
    };

    private static final Algorithm[] ALGORITHMS = {

        Algorithm.NAIVE,
        Algorithm.IMPROVED,
        Algorithm.OWNER_AWARE,
        Algorithm.TREAP_FIRST_FIT
    };

    private static final String[] ALGORITHM_LABELS = {

        "Naive",
        "Improved",
        "Owner-Aware",
        "Treap First Fit"
    };

    private static final String[] WORKLOADS = {

        "SMALL_RANDOM",
        "SMALL_GROUPED",
        "LARGE_RANDOM",
        "LARGE_GROUPED",
        "MIXED_RANDOM",
        "MIXED_GROUPED"
    };

    // =========================================
    // GRAPH DEFINITION
    // =========================================

    private record GraphDefinition(

        String filename,
        String title,
        String yAxisLabel,

        boolean percentage,

        ToDoubleFunction<BenchmarkResult> extractor

    ) {}

    // =========================================
    // GRAPH DATA
    // =========================================

    private record DataPoint(

        double mean,
        double standardDeviation,

        int trials

    ) {}

    // =========================================
    // EXPORT ALL SIX GRAPHS
    // =========================================

    public void exportAll(
            List<BenchmarkResult> results,
            Path outputDirectory,
            String experimentName)
            throws IOException {

        if (results == null || results.isEmpty()) {

            throw new IllegalArgumentException(
                "No benchmark results available."
            );
        }

        validateConfiguration(results);

        Files.createDirectories(outputDirectory);

        List<GraphDefinition> definitions = List.of(

            new GraphDefinition(

                "01_allocation_success_rate.png",

                "Allocation Success Rate",

                "Success Rate (%)",

                true,

                r -> r.metrics()
                    .getAllocationSuccessRatePercent()
            ),

            new GraphDefinition(

                "02_request_throughput.png",

                "Request Throughput",

                "Million Operations per Second",

                false,

                r -> r.metrics()
                    .getRequestThroughput()
                    / 1_000_000.0
            ),

            new GraphDefinition(

                "03_external_fragmentation.png",

                "Average External Fragmentation",

                "External Fragmentation (%)",

                true,

                r -> r.metrics()
                    .getAverageExternalFragmentationPercent()
            ),

            new GraphDefinition(

                "04_internal_fragmentation.png",

                "Average Internal Fragmentation",

                "Internal Waste (Bytes)",

                false,

                r -> r.metrics()
                    .getAverageInternalWasteBytes()
            ),

            new GraphDefinition(

                "05_memory_occupancy.png",

                "Average Memory Occupancy",

                "Memory Occupancy (%)",

                true,

                r -> r.metrics()
                    .getAverageOccupancyPercent()
            ),

            new GraphDefinition(

                "06_execution_time.png",

                "Allocator Execution Time",

                "Execution Time (Milliseconds)",

                false,

                r -> r.metrics()
                    .getExecutionTimeMillis()
            )
        );

        System.out.println(
            "\n========================================"
        );

        System.out.println("GENERATING BENCHMARK GRAPHS");

        System.out.println(
            "========================================"
        );

        for (GraphDefinition definition : definitions) {

            Path outputPath =
                outputDirectory.resolve(
                    definition.filename()
                );

            generateGraph(

                results,

                definition,

                experimentName,

                outputPath
            );

            System.out.println(
                "[GENERATED] " + definition.filename()
            );
        }

        System.out.println(
            "\nTotal Graphs Generated: "
            + definitions.size()
        );

        System.out.println(
            "Graph Directory: "
            + outputDirectory.toAbsolutePath()
        );
    }

    // =========================================
    // VALIDATE CONFIGURATION
    // =========================================

    private void validateConfiguration(
            List<BenchmarkResult> results) {

        BenchmarkResult first = results.get(0);

        for (BenchmarkResult result : results) {

            boolean sameConfiguration =

                result.totalBlocks()
                    == first.totalBlocks()

                && result.blockSize()
                    == first.blockSize()

                && result.processCount()
                    == first.processCount()

                && result.requestCount()
                    == first.requestCount()

                && result.externalSamplingInterval()
                    == first.externalSamplingInterval();

            if (!sameConfiguration) {

                throw new IllegalArgumentException(

                    "Graphs require a single "
                    + "experimental configuration."
                );
            }
        }
    }

    // =========================================
    // COLLECT MEAN AND STANDARD DEVIATION
    // =========================================

    private DataPoint[][] collectData(
            List<BenchmarkResult> results,
            ToDoubleFunction<BenchmarkResult> extractor) {

        DataPoint[][] data =
            new DataPoint[
                WORKLOADS.length
            ][
                ALGORITHMS.length
            ];

        for (int w = 0; w < WORKLOADS.length; w++) {

            for (int a = 0;
                    a < ALGORITHMS.length; a++) {

                String workload = WORKLOADS[w];

                Algorithm algorithm = ALGORITHMS[a];

                double[] values = results.stream()

                    .filter(r ->
                        r.algorithm() == algorithm
                    )

                    .filter(r ->
                        r.getWorkloadName()
                            .equals(workload)
                    )

                    .mapToDouble(extractor)

                    .toArray();

                if (values.length == 0) {

                    throw new IllegalArgumentException(

                        "Missing data for "
                        + algorithm
                        + " / "
                        + workload
                    );
                }

                Statistics statistics =
                    CsvExporter.calculateStatistics(
                        values
                    );

                data[w][a] = new DataPoint(

                    statistics.mean(),

                    statistics.standardDeviation(),

                    statistics.count()
                );
            }
        }

        return data;
    }

    // =========================================
    // GENERATE ONE GRAPH
    // =========================================

    private void generateGraph(
            List<BenchmarkResult> results,
            GraphDefinition definition,
            String experimentName,
            Path outputPath)
            throws IOException {

        DataPoint[][] data = collectData(

            results,

            definition.extractor()
        );

        BufferedImage image =
            new BufferedImage(

                WIDTH,

                HEIGHT,

                BufferedImage.TYPE_INT_RGB
            );

        Graphics2D g = image.createGraphics();

        try {

            // Enable smooth graphics and text.
            g.setRenderingHint(

                RenderingHints.KEY_ANTIALIASING,

                RenderingHints.VALUE_ANTIALIAS_ON
            );

            g.setRenderingHint(

                RenderingHints.KEY_TEXT_ANTIALIASING,

                RenderingHints.VALUE_TEXT_ANTIALIAS_ON
            );

            // White background.
            g.setColor(BACKGROUND);

            g.fillRect(
                0, 0, WIDTH, HEIGHT
            );

            int plotWidth =
                WIDTH - LEFT - RIGHT;

            int plotHeight =
                HEIGHT - TOP - BOTTOM;

            int baseline =
                TOP + plotHeight;

            double maximum =
                calculateMaximum(

                    data,

                    definition.percentage()
                );

            drawTitle(

                g,

                definition.title(),

                experimentName,

                results.get(0),

                data[0][0].trials()
            );

            drawGridAndAxes(

                g,

                plotWidth,

                plotHeight,

                maximum,

                definition.yAxisLabel()
            );

            drawBars(

                g,

                data,

                plotWidth,

                plotHeight,

                baseline,

                maximum
            );

            drawWorkloadLabels(

                g,

                plotWidth,

                baseline
            );

            drawLegend(g);

            drawFootnote(g, data);

        } finally {

            g.dispose();
        }

        boolean written =
            ImageIO.write(

                image,

                "png",

                outputPath.toFile()
            );

        if (!written) {

            throw new IOException(
                "Unable to write PNG image."
            );
        }
    }

    // =========================================
    // CALCULATE Y-AXIS MAXIMUM
    // =========================================

    private double calculateMaximum(
            DataPoint[][] data,
            boolean percentage) {

        double maximum = 0;

        for (DataPoint[] row : data) {

            for (DataPoint point : row) {

                double deviation =
                    Double.isFinite(
                        point.standardDeviation()
                    )

                    ? point.standardDeviation()

                    : 0.0;

                maximum = Math.max(

                    maximum,

                    point.mean() + deviation
                );
            }
        }

        if (percentage) {

            return Math.max(

                100.0,

                Math.ceil(maximum / 10.0)
                    * 10.0
            );
        }

        if (maximum <= 0.0) {

            return 1.0;
        }

        // Add space above the error bars.
        maximum *= 1.10;

        double magnitude = Math.pow(

            10,

            Math.floor(
                Math.log10(maximum)
            )
        );

        double normalized =
            maximum / magnitude;

        double niceMaximum;

        if (normalized <= 1.0) {

            niceMaximum = 1.0;

        } else if (normalized <= 2.0) {

            niceMaximum = 2.0;

        } else if (normalized <= 2.5) {

            niceMaximum = 2.5;

        } else if (normalized <= 5.0) {

            niceMaximum = 5.0;

        } else {

            niceMaximum = 10.0;
        }

        return niceMaximum * magnitude;
    }

    // =========================================
    // DRAW GRAPH TITLE AND SUBTITLE
    // =========================================

    private void drawTitle(
            Graphics2D g,
            String title,
            String experimentName,
            BenchmarkResult result,
            int trials) {

        g.setColor(TEXT);

        g.setFont(
            new Font(
                "SansSerif",
                Font.BOLD,
                56
            )
        );

        drawCenteredText(
            g, title, WIDTH / 2, 75
        );

        g.setFont(
            new Font(
                "SansSerif",
                Font.PLAIN,
                34
            )
        );

        String subtitle =

            experimentName.replace("_", " ")

            + " | "

            + String.format(

                Locale.US,

                "%,d blocks | %,d requests | %d processes",

                result.totalBlocks(),

                result.requestCount(),

                result.processCount()
            );

        drawCenteredText(
            g, subtitle, WIDTH / 2, 135
        );

        g.setFont(
            new Font(
                "SansSerif",
                Font.PLAIN,
                30
            )
        );

        String sampleLabel =
            "Mean of " + trials + " measured trial(s)";

        drawCenteredText(

            g,

            sampleLabel,

            WIDTH / 2,

            180
        );
    }

    // =========================================
    // DRAW GRID AND AXES
    // =========================================

    private void drawGridAndAxes(
            Graphics2D g,
            int plotWidth,
            int plotHeight,
            double maximum,
            String yAxisLabel) {

        int baseline = TOP + plotHeight;

        int ticks = 5;

        g.setFont(

            new Font(
                "SansSerif",
                Font.PLAIN,
                28
            )
        );

        for (int i = 0; i <= ticks; i++) {

            double value =
                maximum * i / ticks;

            int y = baseline - (int) Math.round(

                value / maximum * plotHeight
            );

            g.setColor(GRID);

            g.setStroke(
                new BasicStroke(2)
            );

            g.drawLine(

                LEFT,

                y,

                LEFT + plotWidth,

                y
            );

            String label =
                formatAxisValue(value, maximum);

            g.setColor(TEXT);

            FontMetrics fm =
                g.getFontMetrics();

            g.drawString(

                label,

                LEFT - fm.stringWidth(label) - 25,

                y + fm.getAscent() / 3
            );
        }

        // Y-axis and X-axis.
        g.setColor(TEXT);

        g.setStroke(
            new BasicStroke(3)
        );

        g.drawLine(
            LEFT, TOP, LEFT, baseline
        );

        g.drawLine(

            LEFT,

            baseline,

            LEFT + plotWidth,

            baseline
        );

        // Rotated Y-axis label.
        var oldTransform =
            g.getTransform();

        g.rotate(-Math.PI / 2);

        g.setFont(

            new Font(

                "SansSerif",

                Font.BOLD,

                34
            )
        );

        drawCenteredText(

            g,

            yAxisLabel,

            -(TOP + plotHeight / 2),

            65
        );

        g.setTransform(oldTransform);
    }

    // =========================================
    // DRAW GROUPED BARS
    // =========================================

    private void drawBars(
            Graphics2D g,
            DataPoint[][] data,
            int plotWidth,
            int plotHeight,
            int baseline,
            double maximum) {

        double groupWidth =
            (double) plotWidth
            / WORKLOADS.length;

        double barWidth =
            groupWidth * 0.17;

        double gap =
            groupWidth * 0.025;

        double completeWidth =

            ALGORITHMS.length * barWidth

            + (ALGORITHMS.length - 1)
                * gap;

        for (int w = 0; w < WORKLOADS.length; w++) {

            double groupCenter =

                LEFT

                + groupWidth * (w + 0.5);

            double groupStart =

                groupCenter

                - completeWidth / 2.0;

            for (int a = 0;
                    a < ALGORITHMS.length; a++) {

                DataPoint point = data[w][a];

                int x = (int) Math.round(

                    groupStart

                    + a * (barWidth + gap)
                );

                int height = (int) Math.round(

                    point.mean()
                    / maximum
                    * plotHeight
                );

                int y = baseline - height;

                int width =
                    (int) Math.round(barWidth);

                // Draw bar.
                g.setColor(COLORS[a]);

                g.fillRect(

                    x,

                    y,

                    width,

                    height
                );

                // Draw subtle bar outline.
                g.setColor(
                    COLORS[a].darker()
                );

                g.setStroke(
                    new BasicStroke(1.5f)
                );

                g.drawRect(

                    x,

                    y,

                    width,

                    height
                );

                // Draw standard deviation error bars.
                drawErrorBar(

                    g,

                    point,

                    x + width / 2,

                    baseline,

                    plotHeight,

                    maximum,

                    width
                );
            }
        }
    }

    // =========================================
    // DRAW ERROR BAR
    // =========================================

    private void drawErrorBar(
            Graphics2D g,
            DataPoint point,
            int centerX,
            int baseline,
            int plotHeight,
            double maximum,
            int barWidth) {

        double sd =
            point.standardDeviation();

        // Standard deviation is undefined
        // when only one trial is available.
        if (!Double.isFinite(sd)) {

            return;
        }

        double upper =
            Math.min(
                maximum,
                point.mean() + sd
            );

        double lower =
            Math.max(
                0.0,
                point.mean() - sd
            );

        int yUpper = baseline
            - (int) Math.round(

                upper
                / maximum
                * plotHeight
            );

        int yLower = baseline
            - (int) Math.round(

                lower
                / maximum
                * plotHeight
            );

        int capWidth =
            Math.max(8, barWidth / 4);

        g.setColor(
            new Color(25, 25, 25)
        );

        g.setStroke(
            new BasicStroke(3)
        );

        // Vertical line.
        g.drawLine(

            centerX,

            yUpper,

            centerX,

            yLower
        );

        // Upper cap.
        g.drawLine(

            centerX - capWidth,

            yUpper,

            centerX + capWidth,

            yUpper
        );

        // Lower cap.
        g.drawLine(

            centerX - capWidth,

            yLower,

            centerX + capWidth,

            yLower
        );
    }

    // =========================================
    // DRAW WORKLOAD LABELS
    // =========================================

    private void drawWorkloadLabels(
            Graphics2D g,
            int plotWidth,
            int baseline) {

        double groupWidth =
            (double) plotWidth
            / WORKLOADS.length;

        g.setColor(TEXT);

        g.setFont(

            new Font(
                "SansSerif",
                Font.BOLD,
                29
            )
        );

        for (int w = 0; w < WORKLOADS.length; w++) {

            String[] words =
                WORKLOADS[w].split("_");

            int centerX = (int) Math.round(

                LEFT

                + groupWidth * (w + 0.5)
            );

            drawCenteredText(

                g,

                words[0],

                centerX,

                baseline + 50
            );

            drawCenteredText(

                g,

                words[1],

                centerX,

                baseline + 85
            );
        }
    }

    // =========================================
    // DRAW ALGORITHM LEGEND
    // =========================================

    private void drawLegend(Graphics2D g) {

        int legendY = HEIGHT - 95;

        int boxSize = 30;

        int spacing = 75;

        g.setFont(

            new Font(

                "SansSerif",

                Font.PLAIN,

                30
            )
        );

        FontMetrics fm =
            g.getFontMetrics();

        int totalWidth = 0;

        for (String label : ALGORITHM_LABELS) {

            totalWidth +=

                boxSize

                + 15

                + fm.stringWidth(label)

                + spacing;
        }

        totalWidth -= spacing;

        int x =
            (WIDTH - totalWidth) / 2;

        for (int i = 0;
                i < ALGORITHM_LABELS.length; i++) {

            g.setColor(COLORS[i]);

            g.fillRect(

                x,

                legendY - boxSize + 5,

                boxSize,

                boxSize
            );

            g.setColor(TEXT);

            g.drawString(

                ALGORITHM_LABELS[i],

                x + boxSize + 15,

                legendY
            );

            x +=

                boxSize

                + 15

                + fm.stringWidth(
                    ALGORITHM_LABELS[i]
                )

                + spacing;
        }
    }

    // =========================================
    // DRAW FOOTNOTE
    // =========================================

    private void drawFootnote(
            Graphics2D g,
            DataPoint[][] data) {

        g.setFont(

            new Font(

                "SansSerif",

                Font.PLAIN,

                25
            )
        );

        g.setColor(
            new Color(100, 105, 115)
        );

        boolean hasDeviation = false;

        for (DataPoint[] row : data) {

            for (DataPoint point : row) {

                if (Double.isFinite(
                        point.standardDeviation())) {

                    hasDeviation = true;
                }
            }
        }

        String footnote = hasDeviation

            ? "Error bars represent mean "
                + "\u00B1 1 sample standard deviation."

            : "Standard deviation is unavailable "
                + "for a single measured trial.";

        drawCenteredText(

            g,

            footnote,

            WIDTH / 2,

            HEIGHT - 32
        );
    }

    // =========================================
    // CENTER TEXT HORIZONTALLY
    // =========================================

    private void drawCenteredText(
            Graphics2D g,
            String text,
            int centerX,
            int baselineY) {

        FontMetrics fm =
            g.getFontMetrics();

        int x = centerX

            - fm.stringWidth(text) / 2;

        g.drawString(

            text,

            x,

            baselineY
        );
    }

    // =========================================
    // FORMAT Y-AXIS VALUES
    // =========================================

    private String formatAxisValue(
            double value,
            double maximum) {

        if (maximum >= 1000) {

            return String.format(

                Locale.US,

                "%,.0f",

                value
            );
        }

        if (maximum >= 10) {

            return String.format(

                Locale.US,

                "%.1f",

                value
            );
        }

        return String.format(

            Locale.US,

            "%.3g",

            value
        );
    }
}
