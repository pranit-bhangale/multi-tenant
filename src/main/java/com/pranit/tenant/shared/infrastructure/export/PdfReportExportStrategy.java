package com.pranit.tenant.shared.infrastructure.export;

import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Dependency-free PDF 1.4 {@link ReportExportStrategy} rendering structured multi-page
 * analytical reports with summary KPIs and tabular data using Helvetica fonts.
 */
@Component
public final class PdfReportExportStrategy implements ReportExportStrategy {

    private static final int PAGE_WIDTH = 612;
    private static final int PAGE_HEIGHT = 792;
    private static final int MARGIN_LEFT = 36;
    private static final int TOP_Y = 752;
    private static final int BOTTOM_Y = 48;
    private static final int MAX_LINE_CHARS = 98;

    @Override
    public ExportFormat supports() {
        return ExportFormat.PDF;
    }

    @Override
    public byte[] render(final ExportReportData data) {
        final List<String> lines = buildLines(data);
        final List<List<String>> pages = paginate(lines);
        return buildPdfBytes(pages);
    }

    private List<String> buildLines(final ExportReportData data) {
        final List<String> lines = new ArrayList<>();
        lines.add("TITLE:" + safeText(data.title()));
        if (data.subtitle() != null && !data.subtitle().isBlank()) {
            lines.add("SUB:" + safeText(data.subtitle()));
        }
        lines.add("RULE:");
        if (!data.summaryMetrics().isEmpty()) {
            final StringBuilder kpi = new StringBuilder();
            for (final Map.Entry<String, String> entry : data.summaryMetrics().entrySet()) {
                if (!kpi.isEmpty()) kpi.append("  |  ");
                kpi.append(entry.getKey()).append(": ").append(entry.getValue());
            }
            wrapText(kpi.toString(), MAX_LINE_CHARS).forEach(line -> lines.add("BOLD:" + line));
            lines.add("SPACE:");
        }
        if (!data.headers().isEmpty()) {
            final String headerLine = String.join(" | ", data.headers());
            wrapText(headerLine, MAX_LINE_CHARS).forEach(line -> lines.add("BOLD:" + line));
            lines.add("RULE:");
        }
        if (data.rows().isEmpty()) {
            lines.add("TEXT:(No rows matching report criteria)");
        } else {
            for (final List<String> row : data.rows()) {
                final String rowText = String.join(" | ", row.stream().map(this::safeText).toList());
                wrapText(rowText, MAX_LINE_CHARS).forEach(line -> lines.add("TEXT:" + line));
            }
        }
        return lines;
    }

    private List<List<String>> paginate(final List<String> lines) {
        final List<List<String>> pages = new ArrayList<>();
        List<String> current = new ArrayList<>();
        int y = TOP_Y;
        for (final String line : lines) {
            final int step = line.startsWith("TITLE:") ? 22 : line.startsWith("RULE:") ? 12 : 14;
            if (y - step < BOTTOM_Y && !current.isEmpty()) {
                pages.add(current);
                current = new ArrayList<>();
                y = TOP_Y;
            }
            current.add(line);
            y -= step;
        }
        if (current.isEmpty()) current.add("TEXT:(Empty Report)");
        pages.add(current);
        return pages;
    }

    private byte[] buildPdfBytes(final List<List<String>> pages) {
        final List<String> objects = new ArrayList<>();
        // 1: Catalog, 2: Pages, 3: Regular Font (F1), 4: Bold Font (F2)
        objects.add("<< /Type /Catalog /Pages 2 0 R >>");
        final StringBuilder kids = new StringBuilder();
        final int firstPageObjNum = 5;
        for (int i = 0; i < pages.size(); i++) {
            final int pageObjNum = firstPageObjNum + (i * 2);
            kids.append(pageObjNum).append(" 0 R ");
        }
        objects.add("<< /Type /Pages /Kids [ " + kids + "] /Count " + pages.size() + " >>");
        objects.add("<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>");
        objects.add("<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold >>");

        for (int i = 0; i < pages.size(); i++) {
            final int pageObjNum = firstPageObjNum + (i * 2);
            final int contentObjNum = pageObjNum + 1;
            final String stream = buildPageStream(pages.get(i), i + 1, pages.size());
            objects.add("<< /Type /Page /Parent 2 0 R /MediaBox [0 0 " + PAGE_WIDTH + " " + PAGE_HEIGHT
                    + "] /Resources << /Font << /F1 3 0 R /F2 4 0 R >> >> /Contents " + contentObjNum + " 0 R >>");
            objects.add("<< /Length " + stream.getBytes(StandardCharsets.US_ASCII).length + " >>\nstream\n"
                    + stream + "\nendstream");
        }

        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        writeAscii(out, "%PDF-1.4\n");
        final List<Integer> offsets = new ArrayList<>();
        for (int i = 0; i < objects.size(); i++) {
            offsets.add(out.size());
            writeAscii(out, (i + 1) + " 0 obj\n" + objects.get(i) + "\nendobj\n");
        }
        final int xrefOffset = out.size();
        writeAscii(out, "xref\n0 " + (objects.size() + 1) + "\n");
        writeAscii(out, "0000000000 65535 f \n");
        for (final int offset : offsets) {
            writeAscii(out, String.format("%010d 00000 n \n", offset));
        }
        writeAscii(out, "trailer\n<< /Size " + (objects.size() + 1) + " /Root 1 0 R >>\nstartxref\n"
                + xrefOffset + "\n%%EOF\n");
        return out.toByteArray();
    }

    private String buildPageStream(final List<String> lines, final int pageNumber, final int totalPages) {
        final StringBuilder sb = new StringBuilder();
        int y = TOP_Y;
        for (final String line : lines) {
            if (line.startsWith("TITLE:")) {
                appendText(sb, "F2", 15, MARGIN_LEFT, y, line.substring(6));
                y -= 22;
            } else if (line.startsWith("SUB:")) {
                appendText(sb, "F1", 9, MARGIN_LEFT, y, line.substring(4));
                y -= 14;
            } else if (line.startsWith("BOLD:")) {
                appendText(sb, "F2", 9, MARGIN_LEFT, y, line.substring(5));
                y -= 14;
            } else if (line.startsWith("RULE:")) {
                sb.append("0.75 w 0.82 0.84 0.87 RG ")
                        .append(MARGIN_LEFT).append(" ").append(y + 4).append(" m ")
                        .append(PAGE_WIDTH - MARGIN_LEFT).append(" ").append(y + 4).append(" l S\n");
                y -= 12;
            } else if (line.startsWith("SPACE:")) {
                y -= 8;
            } else if (line.startsWith("TEXT:")) {
                appendText(sb, "F1", 8, MARGIN_LEFT, y, line.substring(5));
                y -= 13;
            }
        }
        appendText(sb, "F1", 8, MARGIN_LEFT, 24, "Page " + pageNumber + " of " + totalPages);
        return sb.toString();
    }

    private void appendText(
            final StringBuilder sb, final String font, final int size, final int x, final int y, final String text
    ) {
        sb.append("BT /").append(font).append(" ").append(size).append(" Tf ")
                .append(x).append(" ").append(y).append(" Td (")
                .append(escapePdfString(text)).append(") Tj ET\n");
    }

    private List<String> wrapText(final String text, final int maxLen) {
        final String clean = safeText(text);
        if (clean.length() <= maxLen) return List.of(clean);
        final List<String> result = new ArrayList<>();
        int idx = 0;
        while (idx < clean.length()) {
            final int end = Math.min(clean.length(), idx + maxLen);
            result.add(clean.substring(idx, end));
            idx = end;
        }
        return result;
    }

    private String safeText(final String raw) {
        if (raw == null) return "";
        final StringBuilder sb = new StringBuilder(raw.length());
        for (final char ch : raw.toCharArray()) {
            sb.append((ch >= 32 && ch <= 126) ? ch : ' ');
        }
        return sb.toString();
    }

    private String escapePdfString(final String text) {
        return text.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)");
    }

    private void writeAscii(final ByteArrayOutputStream out, final String value) {
        out.writeBytes(value.getBytes(StandardCharsets.US_ASCII));
    }
}
