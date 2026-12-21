package com.nanya.etablissement.academics;

import com.nanya.etablissement.academics.EndOfYearReport.*;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.ss.util.CellReference;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.poi.xssf.usermodel.XSSFFormulaEvaluator;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.*;

/**
 * The end-of-year report as the inspection's spreadsheet: sheet RAPPORT (enrolled, absent, dropped out, sat,
 * passed, failed and their percentages, boys/girls/total, per level then in total) and sheet FOURCHETTE (range of
 * marks per level and subject). Same layout, font and formulas as the paper model, so a school can keep
 * correcting a figure by hand and see the totals follow. Counts typed by the school are on a green background.
 */
final class EndOfYearWorkbook {

    private static final String FONT = "Bookman Old Style";
    private static final String[] MEASURES = {"INSCRITS", "ABSENTS", "ABANDONS", "COMPOSE", "ADMIS", "ECHOUES",
            "%ABSENTS", "%ABANDONS", "% ADMIS", "% ECHOUES"};
    private static final String[] GFT = {"G", "F", "T"};
    private static final int BLOCK = MEASURES.length * 3;
    private static final String[] RANGE = {"Note minimale", "Note maximale", "Moyenne note", "Eff  0 <=Note< 6",
            "Eff  6 <=Note< 10", "Eff  10 <=Note< 15", "Eff  15 <=Note<= 20"};

    private final XSSFWorkbook wb = new XSSFWorkbook();
    private final CellStyle title, header, headerSmall, levelHead, input, data, percent, name, mark;

    private EndOfYearWorkbook() {
        title = style(12, true, false, null, HorizontalAlignment.LEFT, null);
        header = style(11, true, true, null, HorizontalAlignment.CENTER, null);
        headerSmall = style(11, false, true, null, HorizontalAlignment.CENTER, null);
        levelHead = style(11, true, true, "FFFF00", HorizontalAlignment.CENTER, null);
        input = style(8, false, true, "92D050", HorizontalAlignment.CENTER, null);
        data = style(8, false, true, null, HorizontalAlignment.CENTER, null);
        percent = style(8, false, true, null, HorizontalAlignment.CENTER, "0.00");
        mark = style(8, false, true, null, HorizontalAlignment.CENTER, "0.00");
        name = style(8, true, true, null, HorizontalAlignment.LEFT, null);
        header.setWrapText(true);
    }

    static byte[] build(Report report) throws IOException {
        EndOfYearWorkbook w = new EndOfYearWorkbook();
        w.rapport(report);
        w.fourchette(report);
        XSSFFormulaEvaluator.evaluateAllFormulaCells(w.wb);
        w.wb.setForceFormulaRecalculation(true);
        try (var out = new ByteArrayOutputStream()) {
            w.wb.write(out);
            w.wb.close();
            return out.toByteArray();
        }
    }

    private static String titleOf(String prefix, Report r) {
        String when = "Année entière".equals(r.scope()) ? "FIN D'ANNEE" : r.scope().toUpperCase(Locale.FRENCH);
        return prefix + " " + when + " " + r.year() + " — " + r.cycle().toUpperCase(Locale.FRENCH)
                + (r.compositionsOnly() ? "" : " (toutes les évaluations)");
    }

    /* ------------------------------------------------------------------ RAPPORT */

    private void rapport(Report r) {
        Sheet s = wb.createSheet("RAPPORT");
        List<String> levels = r.levels();
        int blocks = levels.size() + 1;
        // rows 1-4 are left free, as on the model, for the ministry and school lines written by hand
        Row t = row(s, 4, 40.9f);
        cell(t, 0, titleOf("RAPPORT", r), title);
        s.addMergedRegion(new CellRangeAddress(4, 4, 0, 1));
        Row lv = row(s, 5, 35.45f), hd = row(s, 6, 25.15f), sx = row(s, 7, 21f);
        cell(hd, 0, "N°", header);
        cell(hd, 1, "ETABLISSEMENTS", header);
        cell(sx, 0, null, header);
        cell(sx, 1, null, header);
        s.addMergedRegion(new CellRangeAddress(6, 7, 0, 0));
        s.addMergedRegion(new CellRangeAddress(6, 7, 1, 1));
        for (int b = 0; b < blocks; b++) {
            int start = 2 + b * BLOCK;
            for (int c = start; c < start + BLOCK; c++) {
                cell(lv, c, c == start ? (b < levels.size() ? levels.get(b) : "TOTAL") : null, levelHead);
            }
            s.addMergedRegion(new CellRangeAddress(5, 5, start, start + BLOCK - 1));
            for (int m = 0; m < MEASURES.length; m++) {
                int c = start + m * 3;
                for (int k = 0; k < 3; k++) {
                    cell(hd, c + k, k == 0 ? MEASURES[m] : null, headerSmall);
                    cell(sx, c + k, GFT[k], headerSmall);
                }
                s.addMergedRegion(new CellRangeAddress(6, 6, c, c + 2));
            }
        }
        int first = 8;
        int n = 0;
        for (EstablishmentReport e : r.establishments()) {
            Row row = row(s, first + n, 37.15f);
            cell(row, 0, null, data).setCellValue(n + 1);
            cell(row, 1, e.establishment(), name);
            for (int b = 0; b < levels.size(); b++) {
                String level = levels.get(b);
                LevelStats st = e.levels().stream().filter(x -> x.level().equals(level)).findFirst().orElse(null);
                levelBlock(row, 2 + b * BLOCK, st);
            }
            totalBlock(row, 2 + levels.size() * BLOCK, levels.size());
            n++;
        }
        if (r.establishments().size() > 1) {
            Row row = row(s, first + n, 30f);
            cell(row, 0, null, data);
            cell(row, 1, "TOTAL", name);
            for (int b = 0; b < blocks; b++) {
                int start = 2 + b * BLOCK;
                for (int m = 0; m < 6; m++) {
                    for (int k = 0; k < 3; k++) {
                        int c = start + m * 3 + k;
                        cell(row, c, null, data).setCellFormula("SUM(" + ref(first, c) + ":" + ref(first + n - 1, c) + ")");
                    }
                }
                percents(row, start);
            }
        }
        s.setColumnWidth(0, 5 * 256 + 80);
        s.setColumnWidth(1, 40 * 256);
        for (int c = 2; c < 2 + blocks * BLOCK; c++) {
            s.setColumnWidth(c, (int) (5.5 * 256));
        }
        s.createFreezePane(2, 8);
        landscape(s);
    }

    /** Inputs of one level: enrolled, dropped out, sat, passed (boys, girls); the rest are formulas. */
    private void levelBlock(Row row, int start, LevelStats st) {
        Count[] inputs = st == null ? new Count[4] : new Count[]{st.enrolled(), st.dropped(), st.sat(), st.passed()};
        int[] at = {0, 2, 3, 4}; // INSCRITS, ABANDONS, COMPOSE, ADMIS
        for (int i = 0; i < 4; i++) {
            int c = start + at[i] * 3;
            Cell g = cell(row, c, null, input), f = cell(row, c + 1, null, input);
            g.setCellValue(inputs[i] == null ? 0 : inputs[i].g());
            f.setCellValue(inputs[i] == null ? 0 : inputs[i].f());
            sumGF(row, c);
        }
        int r = row.getRowNum();
        for (int k = 0; k < 2; k++) {
            // ABSENTS = INSCRITS - COMPOSE - ABANDONS ; ECHOUES = COMPOSE - ADMIS
            cell(row, start + 3 + k, null, data).setCellFormula(ref(r, start + k) + "-" + ref(r, start + 9 + k) + "-" + ref(r, start + 6 + k));
            cell(row, start + 15 + k, null, data).setCellFormula(ref(r, start + 9 + k) + "-" + ref(r, start + 12 + k));
        }
        sumGF(row, start + 3);
        sumGF(row, start + 15);
        percents(row, start);
    }

    private void totalBlock(Row row, int start, int levels) {
        int r = row.getRowNum();
        for (int m = 0; m < 6; m++) {
            for (int k = 0; k < 3; k++) {
                int c = start + m * 3 + k;
                StringJoiner sum = new StringJoiner("+");
                for (int b = levels - 1; b >= 0; b--) {
                    sum.add(ref(r, 2 + b * BLOCK + m * 3 + k));
                }
                cell(row, c, null, data).setCellFormula(levels == 0 ? "0" : sum.toString());
            }
        }
        percents(row, start);
    }

    private void sumGF(Row row, int c) {
        int r = row.getRowNum();
        cell(row, c + 2, null, data).setCellFormula(ref(r, c) + "+" + ref(r, c + 1));
    }

    /** %ABSENTS and %ABANDONS over the enrolled, % ADMIS and % ECHOUES over those who sat, "-" when dividing by 0. */
    private void percents(Row row, int start) {
        int r = row.getRowNum();
        int[][] pairs = {{3, 0}, {6, 0}, {12, 9}, {15, 9}};
        for (int i = 0; i < 4; i++) {
            for (int k = 0; k < 3; k++) {
                int c = start + 18 + i * 3 + k;
                cell(row, c, null, percent).setCellFormula("IFERROR(" + ref(r, start + pairs[i][0] + k) + "*100/" + ref(r, start + pairs[i][1] + k) + ",\"-\")");
            }
        }
    }

    /* ------------------------------------------------------------------ FOURCHETTE */

    private void fourchette(Report r) {
        Sheet s = wb.createSheet("FOURCHETTE");
        List<String> levels = r.levels();
        // the same subject columns for a level in every establishment
        Map<String, List<String>> subjects = new LinkedHashMap<>();
        levels.forEach(l -> subjects.put(l, new ArrayList<>()));
        for (EstablishmentReport e : r.establishments()) {
            for (LevelRange lr : e.ranges()) {
                List<String> list = subjects.computeIfAbsent(lr.level(), k -> new ArrayList<>());
                lr.subjects().forEach(x -> {
                    if (!list.contains(x.subject())) list.add(x.subject());
                });
            }
        }
        Row t = row(s, 0, 33f);
        cell(t, 0, titleOf("FOURCHETTES", r), title);
        s.addMergedRegion(new CellRangeAddress(0, 0, 0, 1));
        Row lv = row(s, 1, 24f), hd = row(s, 2, 45f);
        cell(lv, 0, "N°", header);
        cell(lv, 1, "ETABLISSEMENTS", header);
        cell(hd, 0, null, header);
        cell(hd, 1, null, header);
        s.addMergedRegion(new CellRangeAddress(1, 2, 0, 0));
        s.addMergedRegion(new CellRangeAddress(1, 2, 1, 1));
        Map<String, Integer> starts = new LinkedHashMap<>();
        int col = 2;
        for (String level : levels) {
            int width = 3 + 8 * subjects.get(level).size();
            starts.put(level, col);
            for (int c = col; c < col + width; c++) {
                cell(lv, c, c == col ? level.toUpperCase(Locale.FRENCH) : null, levelHead);
            }
            if (width > 1) {
                s.addMergedRegion(new CellRangeAddress(1, 1, col, col + width - 1));
            }
            for (int k = 0; k < 3; k++) {
                cell(hd, col + k, GFT[k], header);
            }
            int c = col + 3;
            for (String subject : subjects.get(level)) {
                cell(hd, c, subject, header);
                s.setColumnWidth(c, (int) (11.4 * 256));
                for (int i = 0; i < RANGE.length; i++) {
                    cell(hd, c + 1 + i, RANGE[i], header);
                    s.setColumnWidth(c + 1 + i, 9 * 256);
                }
                c += 8;
            }
            col += width;
        }
        int n = 0;
        for (EstablishmentReport e : r.establishments()) {
            Row row = row(s, 3 + n, 37.9f);
            int rr = row.getRowNum();
            cell(row, 0, null, data).setCellValue(n + 1);
            cell(row, 1, e.establishment(), name);
            for (String level : levels) {
                int start = starts.get(level);
                LevelRange lr = e.ranges().stream().filter(x -> x.level().equals(level)).findFirst().orElse(null);
                cell(row, start, null, input).setCellValue(lr == null ? 0 : lr.sat().g());
                cell(row, start + 1, null, input).setCellValue(lr == null ? 0 : lr.sat().f());
                cell(row, start + 2, null, data).setCellFormula(ref(rr, start) + "+" + ref(rr, start + 1));
                int c = start + 3;
                for (String subject : subjects.get(level)) {
                    SubjectRange sr = lr == null ? null : lr.subjects().stream().filter(x -> x.subject().equals(subject)).findFirst().orElse(null);
                    // the subject column counts the pupils at 10 or more, as on the model
                    cell(row, c, null, data).setCellFormula(ref(rr, c + 6) + "+" + ref(rr, c + 7));
                    number(cell(row, c + 1, null, mark), sr == null ? null : sr.min());
                    number(cell(row, c + 2, null, mark), sr == null ? null : sr.max());
                    number(cell(row, c + 3, null, mark), sr == null ? null : sr.mean());
                    int[] buckets = sr == null ? new int[4] : new int[]{sr.below6(), sr.from6to10(), sr.from10to15(), sr.from15to20()};
                    for (int i = 0; i < 4; i++) {
                        cell(row, c + 4 + i, null, input).setCellValue(buckets[i]);
                    }
                    c += 8;
                }
            }
            n++;
        }
        s.setColumnWidth(0, 5 * 256);
        s.setColumnWidth(1, 40 * 256);
        for (String level : levels) {
            for (int k = 0; k < 3; k++) {
                s.setColumnWidth(starts.get(level) + k, 5 * 256);
            }
        }
        s.createFreezePane(2, 3);
        landscape(s);
    }

    /* ------------------------------------------------------------------ helpers */

    private static void number(Cell c, BigDecimal v) {
        if (v != null) {
            c.setCellValue(v.doubleValue());
        }
    }

    private static String ref(int row, int col) {
        return CellReference.convertNumToColString(col) + (row + 1);
    }

    private static Row row(Sheet s, int index, float height) {
        Row r = s.getRow(index) == null ? s.createRow(index) : s.getRow(index);
        r.setHeightInPoints(height);
        return r;
    }

    private static Cell cell(Row row, int col, String value, CellStyle style) {
        Cell c = row.getCell(col) == null ? row.createCell(col) : row.getCell(col);
        if (value != null) {
            c.setCellValue(value);
        }
        c.setCellStyle(style);
        return c;
    }

    private static void landscape(Sheet s) {
        s.getPrintSetup().setLandscape(true);
        s.getPrintSetup().setPaperSize(PrintSetup.A4_PAPERSIZE);
        s.setFitToPage(true);
        s.getPrintSetup().setFitWidth((short) 1);
        s.getPrintSetup().setFitHeight((short) 0);
    }

    private CellStyle style(int size, boolean bold, boolean border, String fill, HorizontalAlignment align, String format) {
        XSSFCellStyle st = wb.createCellStyle();
        Font f = wb.createFont();
        f.setFontName(FONT);
        f.setFontHeightInPoints((short) size);
        f.setBold(bold);
        st.setFont(f);
        st.setAlignment(align);
        st.setVerticalAlignment(VerticalAlignment.CENTER);
        if (border) {
            st.setBorderTop(BorderStyle.THIN);
            st.setBorderBottom(BorderStyle.THIN);
            st.setBorderLeft(BorderStyle.THIN);
            st.setBorderRight(BorderStyle.THIN);
        }
        if (fill != null) {
            st.setFillForegroundColor(new XSSFColor(HexFormat.of().parseHex(fill)));
            st.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        }
        if (format != null) {
            st.setDataFormat(wb.createDataFormat().getFormat(format));
        }
        return st;
    }
}
