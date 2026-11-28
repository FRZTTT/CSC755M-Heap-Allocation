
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

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.TreeSet;

import java.util.function.Function;

import javax.imageio.ImageIO;

import benchmark.BenchmarkRunner.Algorithm;

import benchmark.ScalabilityCsvExporter.ScalabilitySummary;
import benchmark.ScalabilityCsvExporter.Statistics;

public class ScalabilityGraphExporter {

    // =========================================
    // IMAGE CONFIGURATION
    // =========================================

    private static final int WIDTH = 2400;

    private static final int HEIGHT = 1500;

    private static final int LEFT = 290;

    private static final int RIGHT = 150;

    private static final int TOP = 240;

    private static final int BOTTOM = 320;

    // =========================================
    // GRAPH COLORS
    // =========================================

    private static final Color BACKGROUND =
        Color.WHITE;

    private static final Color TEXT_COLOR =
        new Color(35, 40, 50);

    private static final Color GRID_COLOR =
        new Color(220, 225, 232);

    private static final Color NAIVE_COLOR =
        new Color(62, 93, 150);

    private static final Color IMPROVED_COLOR =
        new Color(225, 157, 65);

    private static final Color OWNER_AWARE_COLOR =
        new Color(45, 132, 102);

    private static final Color CONTROL_COLOR =
        new Color(143, 107, 181);

    // =========================================
    // EXPORT ALL SCALABILITY GRAPHS
    // =========================================

    public static void exportAll(
            Path outputDirectory,
            List<ScalabilitySummary> summaries)
            throws IOException {

        if (summaries == null
                || summaries.isEmpty()) {

            throw new IllegalArgumentException(
                "Scalability summaries are required."
            );
        }

        Files.createDirectories(outputDirectory);

        // Graph 1: Request throughput.

        drawGraph(

            outputDirectory.resolve(
                "01_scalability_throughput.png"
            ),

            summaries,

            "Request Throughput Scalability",

            "Million Operations per Second",

            ScalabilitySummary::throughput,

            1_000_000.0,

            false
        );

        // Graph 2: Mean time per operation.

        drawGraph(

            outputDirectory.resolve(
                "02_scalability_time_per_operation.png"
            ),

            summaries,

            "Average Time per Operation",

            "Nanoseconds per Operation",

            ScalabilitySummary::timePerOperation,

            1.0,

            false
        );

        // Graph 3: Allocation success rate.

        drawGraph(

            outputDirectory.resolve(
                "03_scalability_success_rate.png"
            ),

            summaries,

            "Allocation Success Rate Across Memory Sizes",

            "Allocation Success Rate (%)",

            ScalabilitySummary::allocationSuccessRate,

            1.0,

            true
        );

        // Graph 4: External fragmentation.

        drawGraph(

            outputDirectory.resolve(
                "04_scalability_external_fragmentation.png"
            ),

            summaries,

            "External Fragmentation Across Memory Sizes",

            "Average External Fragmentation (%)",

            ScalabilitySummary::externalFragmentation,

            1.0,

            true
        );

        System.out.println(
            "\n========================================"
        );

        System.out.println(
            "SCALABILITY GRAPH EXPORT COMPLETED"
        );

        System.out.println(
            "========================================"
        );

        System.out.println(
            "Output Directory: "
            + outputDirectory.toAbsolutePath()
        );

        System.out.println(
            "Generated Graphs: 4"
        );

        System.out.println(
            "Image Resolution: "
            + WIDTH + " x " + HEIGHT
        );

        System.out.println(
            "========================================"
        );
    }

    // =========================================
    // DRAW ONE SCALABILITY GRAPH
    // =========================================

    private static void drawGraph(
            Path outputFile,
            List<ScalabilitySummary> summaries,
            String title,
            String yAxisLabel,
            Function<ScalabilitySummary, Statistics>
                metricSelector,
            double divisor,
            boolean percentage)
            throws IOException {

        BufferedImage image =
            new BufferedImage(
                WIDTH,
                HEIGHT,
                BufferedImage.TYPE_INT_RGB
            );

        Graphics2D g =
            image.createGraphics();

        try {

            // Improve graphical quality.

            g.setRenderingHint(

                RenderingHints.KEY_ANTIALIASING,

                RenderingHints.VALUE_ANTIALIAS_ON
            );

            g.setRenderingHint(

                RenderingHints.KEY_TEXT_ANTIALIASING,

                RenderingHints.VALUE_TEXT_ANTIALIAS_ON
            );

            // Draw background.

            g.setColor(BACKGROUND);

            g.fillRect(
                0,
                0,
                WIDTH,
                HEIGHT
            );

            int plotWidth =
                WIDTH - LEFT - RIGHT;

            int plotHeight =
                HEIGHT - TOP - BOTTOM;

            // Determine memory configurations.

            List<Integer> memorySizes =
                getMemorySizes(summaries);

            // Determine Y-axis range.

            double yMax =
                calculateYMax(
                    summaries,
                    metricSelector,
                    divisor,
                    percentage
                );

            // Draw chart title.

            g.setColor(TEXT_COLOR);

            g.setFont(
                new Font(
                    "SansSerif",
                    Font.BOLD,
                    58
                )
            );

            drawCenteredText(
                g,
                title,
                WIDTH / 2,
                80
            );

            // Draw experimental subtitle.

            g.setFont(
                new Font(
                    "SansSerif",
                    Font.PLAIN,
                    32
                )
            );

            drawCenteredText(

                g,

                "SCALABILITY SANITY CHECK"
                + " | Mixed Random"
                + " | 100,000 requests"
                + " | 100 processes",

                WIDTH / 2,

                145
            );

            g.setFont(
                new Font(
                    "SansSerif",
                    Font.PLAIN,
                    30
                )
            );

            drawCenteredText(

                g,

                "Mean of 5 measured trials"
                + " per algorithm and memory size",

                WIDTH / 2,

                190
            );

            // Draw grid and axes.

            drawGrid(

                g,

                plotWidth,

                plotHeight,

                yMax
            );

            drawXAxis(

                g,

                memorySizes,

                plotWidth,

                plotHeight
            );

            drawYAxisLabel(

                g,

                yAxisLabel,

                plotHeight
            );

            // Plot each algorithm separately.

            for (Algorithm algorithm :
                    Algorithm.values()) {

                drawAlgorithmSeries(

                    g,

                    summaries,

                    memorySizes,

                    algorithm,

                    metricSelector,

                    divisor,

                    yMax,

                    plotWidth,

                    plotHeight
                );
            }

            // Draw chart legend.

            drawLegend(g);

            // Draw methodological notes.

            drawNotes(g);

        } finally {

            g.dispose();
        }

        // Save generated PNG.

        boolean written =
            ImageIO.write(
                image,
                "png",
                outputFile.toFile()
            );

        if (!written) {

            throw new IOException(
                "Unable to write PNG: "
                + outputFile
            );
        }

        System.out.println(
            "Graph saved: "
            + outputFile.getFileName()
        );
    }

    // =========================================
    // GET SORTED MEMORY SIZES
    // =========================================

    private static List<Integer> getMemorySizes(
            List<ScalabilitySummary> summaries) {

        TreeSet<Integer> sizes =
            new TreeSet<>();

        for (ScalabilitySummary summary :
                summaries) {

            sizes.add(
                summary.totalBlocks()
            );
        }

        return new ArrayList<>(sizes);
    }

    // =========================================
    // DETERMINE Y-AXIS MAXIMUM
    // =========================================

    private static double calculateYMax(
            List<ScalabilitySummary> summaries,
            Function<ScalabilitySummary, Statistics>
                metricSelector,
            double divisor,
            boolean percentage) {

        double maximum = 0.0;

        for (ScalabilitySummary summary :
                summaries) {

            Statistics stats =
                metricSelector.apply(summary);

            double mean =
                stats.mean() / divisor;

            double sd =
                Double.isFinite(
                    stats.standardDeviation()
                )

                ? stats.standardDeviation()
                    / divisor

                : 0.0;

            maximum =
                Math.max(
                    maximum,
                    mean + sd
                );
        }

        if (percentage) {

            // Retain a minimum range of 0–100%.
            // Allow error bars to extend above 100
            // if mean + SD exceeds that value.

            if (maximum <= 100.0) {

                return 100.0;
            }
        }

        if (maximum <= 0.0) {

            return 1.0;
        }

        return niceMaximum(
            maximum * 1.10
        );
    }

    // =========================================
    // CREATE READABLE AXIS MAXIMUM
    // =========================================

    private static double niceMaximum(
            double maximum) {

        double magnitude =
            Math.pow(
                10.0,
                Math.floor(
                    Math.log10(maximum)
                )
            );

        double normalized =
            maximum / magnitude;

        double rounded;

        if (normalized <= 1.0) {

            rounded = 1.0;

        } else if (normalized <= 2.0) {

            rounded = 2.0;

        } else if (normalized <= 2.5) {

            rounded = 2.5;

        } else if (normalized <= 5.0) {

            rounded = 5.0;

        } else {

            rounded = 10.0;
        }

        return rounded * magnitude;
    }

    // =========================================
    // DRAW GRID AND Y-AXIS VALUES
    // =========================================

    private static void drawGrid(
            Graphics2D g,
            int plotWidth,
            int plotHeight,
            double yMax) {

        final int divisions = 5;

        g.setFont(
            new Font(
                "SansSerif",
                Font.PLAIN,
                30
            )
        );

        for (int i = 0;
                i <= divisions;
                i++) {

            double value =
                yMax * i / divisions;

            int y =
                toY(
                    value,
                    yMax,
                    plotHeight
                );

            // Horizontal grid line.

            g.setColor(GRID_COLOR);

            g.setStroke(
                new BasicStroke(2.0f)
            );

            g.drawLine(

                LEFT,

                y,

                LEFT + plotWidth,

                y
            );

            // Y-axis tick label.

            g.setColor(TEXT_COLOR);

            String label =
                formatAxisValue(
                    value,
                    yMax
                );

            FontMetrics fm =
                g.getFontMetrics();

            int labelX =
                LEFT
                - fm.stringWidth(label)
                - 25;

            g.drawString(

                label,

                labelX,

                y + fm.getAscent() / 3
            );
        }

        // Draw chart axes.

        g.setColor(TEXT_COLOR);

        g.setStroke(
            new BasicStroke(3.0f)
        );

        g.drawLine(

            LEFT,

            TOP,

            LEFT,

            TOP + plotHeight
        );

        g.drawLine(

            LEFT,

            TOP + plotHeight,

            LEFT + plotWidth,

            TOP + plotHeight
        );
    }

    // =========================================
    // DRAW MEMORY-SIZE LABELS
    // =========================================

    private static void drawXAxis(
            Graphics2D g,
            List<Integer> memorySizes,
            int plotWidth,
            int plotHeight) {

        g.setColor(TEXT_COLOR);

        for (int i = 0;
                i < memorySizes.size();
                i++) {

            int memorySize =
                memorySizes.get(i);

            int x =
                toX(
                    i,
                    memorySizes.size(),
                    plotWidth
                );

            int exponent =
                Integer.numberOfTrailingZeros(
                    memorySize
                );

            g.setStroke(
                new BasicStroke(3.0f)
            );

            g.drawLine(

                x,

                TOP + plotHeight,

                x,

                TOP + plotHeight + 14
            );

            g.setFont(
                new Font(
                    "SansSerif",
                    Font.BOLD,
                    34
                )
            );

            drawCenteredText(

                g,

                "2^" + exponent,

                x,

                TOP + plotHeight + 65
            );

            g.setFont(
                new Font(
                    "SansSerif",
                    Font.PLAIN,
                    27
                )
            );

            drawCenteredText(

                g,

                String.format(
                    Locale.US,
                    "%,d blocks",
                    memorySize
                ),

                x,

                TOP + plotHeight + 105
            );
        }

        // Main X-axis title.

        g.setFont(
            new Font(
                "SansSerif",
                Font.BOLD,
                32
            )
        );

        drawCenteredText(

            g,

            "Memory Size (N)",

            LEFT + plotWidth / 2,

            TOP + plotHeight + 160
        );
    }

    // =========================================
    // DRAW Y-AXIS TITLE
    // =========================================

    private static void drawYAxisLabel(
            Graphics2D g,
            String label,
            int plotHeight) {

        Graphics2D rotated =
            (Graphics2D) g.create();

        try {

            rotated.setColor(TEXT_COLOR);

            rotated.setFont(
                new Font(
                    "SansSerif",
                    Font.BOLD,
                    34
                )
            );

            rotated.translate(

                65,

                TOP + plotHeight / 2
            );

            rotated.rotate(
                -Math.PI / 2.0
            );

            drawCenteredText(

                rotated,

                label,

                0,

                0
            );

        } finally {

            rotated.dispose();
        }
    }

    // =========================================
    // DRAW ONE ALGORITHM SERIES
    // =========================================

    private static void drawAlgorithmSeries(
            Graphics2D g,
            List<ScalabilitySummary> summaries,
            List<Integer> memorySizes,
            Algorithm algorithm,
            Function<ScalabilitySummary, Statistics>
                metricSelector,
            double divisor,
            double yMax,
            int plotWidth,
            int plotHeight) {

        List<ScalabilitySummary> series =
            new ArrayList<>();

        for (ScalabilitySummary summary :
                summaries) {

            if (summary.algorithm() == algorithm) {

                series.add(summary);
            }
        }

        series.sort(
            Comparator.comparingInt(
                ScalabilitySummary::totalBlocks
            )
        );

        Color color =
            getAlgorithmColor(algorithm);

        Integer previousX = null;

        Integer previousY = null;

        int previousIndex = -1;

        // Draw lines connecting measured points.

        for (ScalabilitySummary summary :
                series) {

            int index =
                memorySizes.indexOf(
                    summary.totalBlocks()
                );

            Statistics stats =
                metricSelector.apply(summary);

            double mean =
                stats.mean() / divisor;

            int x =
                toX(
                    index,
                    memorySizes.size(),
                    plotWidth
                );

            int y =
                toY(
                    mean,
                    yMax,
                    plotHeight
                );

            // Connect adjacent measured sizes only.
            // Do not interpolate missing results.

            if (previousX != null
                    && previousY != null
                    && index == previousIndex + 1) {

                g.setColor(color);

                g.setStroke(
                    new BasicStroke(
                        7.0f,
                        BasicStroke.CAP_ROUND,
                        BasicStroke.JOIN_ROUND
                    )
                );

                g.drawLine(

                    previousX,

                    previousY,

                    x,

                    y
                );
            }

            previousX = x;

            previousY = y;

            previousIndex = index;
        }

        // Draw markers and standard deviation bars.

        for (ScalabilitySummary summary :
                series) {

            int index =
                memorySizes.indexOf(
                    summary.totalBlocks()
                );

            Statistics stats =
                metricSelector.apply(summary);

            double mean =
                stats.mean() / divisor;

            double sd =
                Double.isFinite(
                    stats.standardDeviation()
                )

                ? stats.standardDeviation()
                    / divisor

                : 0.0;

            int x =
                toX(
                    index,
                    memorySizes.size(),
                    plotWidth
                );

            int y =
                toY(
                    mean,
                    yMax,
                    plotHeight
                );

            // Lower error bar cannot be negative.

            double lower =
                Math.max(
                    0.0,
                    mean - sd
                );

            double upper =
                mean + sd;

            int lowerY =
                toY(
                    lower,
                    yMax,
                    plotHeight
                );

            int upperY =
                toY(
                    upper,
                    yMax,
                    plotHeight
                );

            // Draw sample standard deviation.

            g.setColor(color.darker());

            g.setStroke(
                new BasicStroke(3.5f)
            );

            if (sd > 0.0) {

                g.drawLine(

                    x,

                    upperY,

                    x,

                    lowerY
                );

                g.drawLine(

                    x - 13,

                    upperY,

                    x + 13,

                    upperY
                );

                g.drawLine(

                    x - 13,

                    lowerY,

                    x + 13,

                    lowerY
                );
            }

            drawMarker(
                g,
                algorithm,
                x,
                y,
                color
            );
        }
    }

    // =========================================
    // DRAW ALGORITHM-SPECIFIC MARKERS
    // =========================================

    private static void drawMarker(
            Graphics2D g,
            Algorithm algorithm,
            int x,
            int y,
            Color color) {

        final int radius = 13;

        g.setColor(color);

        g.setStroke(
            new BasicStroke(2.5f)
        );

        switch (algorithm) {

            case NAIVE -> {

                // Circle.

                g.fillOval(

                    x - radius,

                    y - radius,

                    radius * 2,

                    radius * 2
                );
            }

            case IMPROVED -> {

                // Square.

                g.fillRect(

                    x - radius,

                    y - radius,

                    radius * 2,

                    radius * 2
                );
            }

            case OWNER_AWARE -> {

                // Triangle.

                int[] xs = {

                    x,

                    x - radius,

                    x + radius
                };

                int[] ys = {

                    y - radius - 3,

                    y + radius,

                    y + radius
                };

                g.fillPolygon(
                    xs,
                    ys,
                    3
                );
            }

            case TREAP_FIRST_FIT -> {

                // Diamond.

                int[] xs = {

                    x,

                    x + radius + 3,

                    x,

                    x - radius - 3
                };

                int[] ys = {

                    y - radius - 3,

                    y,

                    y + radius + 3,

                    y
                };

                g.fillPolygon(
                    xs,
                    ys,
                    4
                );
            }
        }
    }

    // =========================================
    // DRAW LEGEND
    // =========================================

    private static void drawLegend(
            Graphics2D g) {

        g.setFont(
            new Font(
                "SansSerif",
                Font.PLAIN,
                32
            )
        );

        FontMetrics fm =
            g.getFontMetrics();

        int gap = 65;

        int totalWidth = 0;

        for (Algorithm algorithm :
                Algorithm.values()) {

            totalWidth +=

                75
                + fm.stringWidth(
                    getAlgorithmLabel(algorithm)
                )
                + gap;
        }

        totalWidth -= gap;

        int x =
            (WIDTH - totalWidth) / 2;

        int y =
            HEIGHT - 115;

        for (Algorithm algorithm :
                Algorithm.values()) {

            Color color =
                getAlgorithmColor(algorithm);

            String label =
                getAlgorithmLabel(algorithm);

            g.setColor(color);

            g.setStroke(
                new BasicStroke(6.0f)
            );

            g.drawLine(

                x,

                y - 9,

                x + 55,

                y - 9
            );

            drawMarker(

                g,

                algorithm,

                x + 27,

                y - 9,

                color
            );

            g.setColor(TEXT_COLOR);

            g.drawString(

                label,

                x + 75,

                y
            );

            x +=

                75
                + fm.stringWidth(label)
                + gap;
        }
    }

    // =========================================
    // DRAW FOOTNOTES
    // =========================================

    private static void drawNotes(
            Graphics2D g) {

        g.setColor(
            new Color(90, 95, 105)
        );

        g.setFont(
            new Font(
                "SansSerif",
                Font.PLAIN,
                25
            )
        );

        drawCenteredText(

            g,

            "Error bars represent mean "
            + "\u00B1 1 sample standard deviation.",

            WIDTH / 2,

            HEIGHT - 63
        );

        drawCenteredText(

            g,

            "Naive was evaluated only at "
            + "N = 2^16 and N = 2^18. "
            + "Missing results are not estimated.",

            WIDTH / 2,

            HEIGHT - 25
        );
    }

    // =========================================
    // CONVERT MEMORY INDEX TO X COORDINATE
    // =========================================

    private static int toX(
            int index,
            int totalSizes,
            int plotWidth) {

        int padding = 100;

        if (totalSizes <= 1) {

            return LEFT + plotWidth / 2;
        }

        double availableWidth =
            plotWidth - 2.0 * padding;

        return LEFT
            + padding
            + (int) Math.round(

                availableWidth
                * index
                / (totalSizes - 1.0)
            );
    }

    // =========================================
    // CONVERT METRIC VALUE TO Y COORDINATE
    // =========================================

    private static int toY(
            double value,
            double yMax,
            int plotHeight) {

        double ratio =
            value / yMax;

        return TOP
            + plotHeight
            - (int) Math.round(
                ratio * plotHeight
            );
    }

    // =========================================
    // GET ALGORITHM COLOR
    // =========================================

    private static Color getAlgorithmColor(
            Algorithm algorithm) {

        return switch (algorithm) {

            case NAIVE ->
                NAIVE_COLOR;

            case IMPROVED ->
                IMPROVED_COLOR;

            case OWNER_AWARE ->
                OWNER_AWARE_COLOR;

            case TREAP_FIRST_FIT ->
                CONTROL_COLOR;
        };
    }

    // =========================================
    // GET ALGORITHM DISPLAY NAME
    // =========================================

    private static String getAlgorithmLabel(
            Algorithm algorithm) {

        return switch (algorithm) {

            case NAIVE ->
                "Naive";

            case IMPROVED ->
                "Improved";

            case OWNER_AWARE ->
                "Owner-Aware";

            case TREAP_FIRST_FIT ->
                "Treap First Fit";
        };
    }

    // =========================================
    // FORMAT Y-AXIS VALUES
    // =========================================

    private static String formatAxisValue(
            double value,
            double maximum) {

        if (maximum >= 1000.0) {

            return String.format(

                Locale.US,

                "%,.0f",

                value
            );
        }

        if (maximum >= 10.0) {

            return String.format(

                Locale.US,

                "%.1f",

                value
            );
        }

        if (maximum >= 1.0) {

            return String.format(

                Locale.US,

                "%.2f",

                value
            );
        }

        return String.format(

            Locale.US,

            "%.3f",

            value
        );
    }

    // =========================================
    // DRAW CENTERED TEXT
    // =========================================

    private static void drawCenteredText(
            Graphics2D g,
            String text,
            int centerX,
            int baselineY) {

        FontMetrics fm =
            g.getFontMetrics();

        int x =
            centerX
            - fm.stringWidth(text) / 2;

        g.drawString(

            text,

            x,

            baselineY
        );
    }
}
