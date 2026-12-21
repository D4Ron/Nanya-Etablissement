package com.nanya.etablissement.core;

import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** End-of-year exam report: counts per level and sex, mark ranges, and the Excel workbook. */
class EndOfYearReportTest extends ApiTest {

    private static String first(String json) {
        return json.replaceAll("[\\[\\]\"]", "").split(",")[0];
    }

    private String pupil(String token, String classId, String first, String last, String gender) throws Exception {
        String g = gender == null ? "null" : "\"" + gender + "\"";
        return read(send(post("/api/school/students"), """
                {"firstName":"%s","lastName":"%s","gender":%s,"birthDate":"2014-03-01","classId":"%s"}"""
                .formatted(first, last, g, classId), token, "tokoin").andExpect(status().isCreated()), "$.student.id");
    }

    private void marks(String token, String assignment, String period, String type, String json) throws Exception {
        String id = read(send(post("/api/academics/assessments"), "{\"assignmentId\":\"%s\",\"periodId\":\"%s\",\"title\":\"%s\",\"type\":\"%s\"}"
                .formatted(assignment, period, type.equals("QUIZ") ? "Interrogation" : "Composition", type), token, "tokoin")
                .andExpect(status().isCreated()), "$.id");
        send(put("/api/academics/assessments/" + id + "/grades"), json, token, "tokoin").andExpect(status().isOk());
    }

    @Test
    void countsPerLevelAndSexAndTheRangeOfMarks() throws Exception {
        String director = login("direction@nanya.test");
        // a 5e of our own, so every figure is known
        String cycle = first(read(get("/api/school/cycles", director, "tokoin"), "$[?(@.type == 'LOWER_SECONDARY')].id"));
        String level = read(send(post("/api/school/levels"), "{\"cycleId\":\"%s\",\"name\":\"5e\",\"position\":2}".formatted(cycle), director, "tokoin")
                .andExpect(status().isCreated()), "$.id");
        String year = first(read(get("/api/school/years", director, "tokoin"), "$[?(@.current == true)].id"));
        String campus = first(read(get("/api/campuses", director, "tokoin"), "$[*].id"));
        String cls = read(send(post("/api/school/classes"), "{\"yearId\":\"%s\",\"levelId\":\"%s\",\"campusId\":\"%s\",\"name\":\"5e A\"}"
                .formatted(year, level, campus), director, "tokoin").andExpect(status().isCreated()), "$.id");
        var subjects = get("/api/academics/subjects", director, "tokoin");
        String french = first(read(subjects, "$[?(@.name == 'Français')].id"));
        String maths = first(read(subjects, "$[?(@.name == 'Mathématiques')].id"));
        send(put("/api/academics/levels/" + level + "/curriculum"), "{\"subjectId\":\"%s\",\"coefficient\":2}".formatted(french), director, "tokoin").andExpect(status().isOk());
        send(put("/api/academics/levels/" + level + "/curriculum"), "{\"subjectId\":\"%s\",\"coefficient\":1}".formatted(maths), director, "tokoin").andExpect(status().isOk());
        String fr = read(send(put("/api/academics/classes/" + cls + "/assignments"), "{\"subjectId\":\"%s\"}".formatted(french), director, "tokoin"), "$.id");
        String ma = read(send(put("/api/academics/classes/" + cls + "/assignments"), "{\"subjectId\":\"%s\"}".formatted(maths), director, "tokoin"), "$.id");
        String t1 = first(read(get("/api/school/years/" + year + "/periods", director, "tokoin"), "$[0].id"));

        String koffi = pupil(director, cls, "Koffi", "AMEGAH", "M");   // 14 and 12: passes
        String elom = pupil(director, cls, "Elom", "DOGBE", "M");      // 8 and 4: fails
        String sena = pupil(director, cls, "Sena", "KPOTI", "F");      // 16 and 18: passes
        String dela = pupil(director, cls, "Dela", "AFANOU", "F");     // only a quiz: absent from the composition
        String yawa = pupil(director, cls, "Yawa", "TOSSOU", "F");     // leaves the school: dropped out
        String nosex = pupil(director, cls, "Mensah", "SANS", null);   // sex not recorded: counted apart
        marks(director, fr, t1, "EXAM", "[{\"studentId\":\"%s\",\"score\":14},{\"studentId\":\"%s\",\"score\":8},{\"studentId\":\"%s\",\"score\":16},{\"studentId\":\"%s\",\"score\":10}]"
                .formatted(koffi, elom, sena, nosex));
        marks(director, ma, t1, "EXAM", "[{\"studentId\":\"%s\",\"score\":12},{\"studentId\":\"%s\",\"score\":4},{\"studentId\":\"%s\",\"score\":18}]"
                .formatted(koffi, elom, sena));
        marks(director, ma, t1, "QUIZ", "[{\"studentId\":\"%s\",\"score\":15}]".formatted(dela));
        send(post("/api/school/students/" + yawa + "/leave"), "{}", director, "tokoin").andExpect(status().isOk());

        var report = get("/api/academics/end-of-year-report?cycle=LOWER_SECONDARY&period=1", director, "tokoin").andExpect(status().isOk())
                .andExpect(jsonPath("$.cycle").value("Collège"))
                .andExpect(jsonPath("$.levels", hasItems("6e", "5e", "3e")))
                .andExpect(jsonPath("$.establishments", hasSize(1)))
                .andExpect(jsonPath("$.establishments[0].missingGender").value(greaterThanOrEqualTo(1)));
        String l = "$.establishments[0].levels[?(@.level == '5e')]";
        assertThat(read(report, l + ".enrolled.g")).isEqualTo("[2]");
        assertThat(read(report, l + ".enrolled.f")).isEqualTo("[3]");
        assertThat(read(report, l + ".dropped.f")).isEqualTo("[1]");
        assertThat(read(report, l + ".sat.g")).isEqualTo("[2]");
        assertThat(read(report, l + ".sat.f")).isEqualTo("[1]");
        assertThat(read(report, l + ".passed.g")).isEqualTo("[1]");
        assertThat(read(report, l + ".passed.f")).isEqualTo("[1]");
        assertThat(read(report, l + ".absent.f")).isEqualTo("[1]");
        assertThat(read(report, l + ".failed.t")).isEqualTo("[1]");
        String fs = "$.establishments[0].ranges[?(@.level == '5e')].subjects[?(@.name == 'Français')]";
        assertThat(read(report, fs + ".min")).isEqualTo("[8.0]");
        assertThat(read(report, fs + ".max")).isEqualTo("[16.0]");
        assertThat(read(report, fs + ".mean")).isEqualTo("[12.67]");
        assertThat(read(report, fs + ".atLeastTen")).isEqualTo("[2]");
        String ms = "$.establishments[0].ranges[?(@.level == '5e')].subjects[?(@.name == 'Mathématiques')]";
        assertThat(read(report, ms + ".below6")).isEqualTo("[1]");
        assertThat(read(report, ms + ".from15to20")).isEqualTo("[1]");

        // counting every assessment, the quiz makes Dela sit
        assertThat(read(get("/api/academics/end-of-year-report?cycle=LOWER_SECONDARY&period=1&compositionsOnly=false", director, "tokoin"),
                l.replace("$.establishments[0]", "$.establishments[0]") + ".sat.f")).isEqualTo("[2]");

        // the workbook: two sheets laid out like the inspection's model, with live formulas
        byte[] xlsx = get("/api/academics/end-of-year-report.xlsx?cycle=LOWER_SECONDARY&period=1", director, "tokoin")
                .andExpect(status().isOk()).andExpect(header().string("Content-Disposition", containsString(".xlsx")))
                .andReturn().getResponse().getContentAsByteArray();
        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(xlsx))) {
            assertThat(wb.getSheetName(0)).isEqualTo("RAPPORT");
            assertThat(wb.getSheetName(1)).isEqualTo("FOURCHETTE");
            Sheet s = wb.getSheet("RAPPORT");
            assertThat(s.getRow(4).getCell(0).getStringCellValue()).startsWith("RAPPORT TRIMESTRE 1").contains("COLLÈGE");
            assertThat(s.getRow(6).getCell(1).getStringCellValue()).isEqualTo("ETABLISSEMENTS");
            int start = -1;
            for (Cell c : s.getRow(5)) {
                if (c.getCellType() == CellType.STRING && c.getStringCellValue().equals("5e")) start = c.getColumnIndex();
            }
            assertThat(start).isPositive();
            Row data = s.getRow(8);
            assertThat(data.getCell(1).getStringCellValue()).isEqualTo("Groupe Scolaire Nanya — Tokoin");
            assertThat(data.getCell(start + 2).getNumericCellValue()).isEqualTo(5);           // INSCRITS T
            assertThat(data.getCell(start + 4).getCellFormula()).contains("-");               // ABSENTS F is a formula
            assertThat(data.getCell(start + 4).getNumericCellValue()).isEqualTo(1);           // ABSENTS F
            assertThat(data.getCell(start + 26).getNumericCellValue()).isCloseTo(66.67, org.assertj.core.data.Offset.offset(0.01)); // % ADMIS T
            assertThat(s.getRow(5).getCell(start + 30 * 0).getCellStyle().getFillForegroundColorColor()).isNotNull();
            Sheet f = wb.getSheet("FOURCHETTE");
            assertThat(f.getRow(0).getCell(0).getStringCellValue()).startsWith("FOURCHETTES");
            assertThat(f.getRow(2).getCell(2).getStringCellValue()).isEqualTo("G");
            assertThat(f.getRow(1).getCell(1).getStringCellValue()).isEqualTo("ETABLISSEMENTS");
        }

        // a school's own staff cannot pull the whole group; the group administrator can
        get("/api/academics/end-of-year-report?group=true", director, "tokoin").andExpect(status().isForbidden());
        get("/api/academics/end-of-year-report?group=true&cycle=LOWER_SECONDARY", login("admin@nanya.test"), "tokoin")
                .andExpect(status().isOk()).andExpect(jsonPath("$.establishments", hasSize(greaterThanOrEqualTo(2))));
        // teachers do not see results of the whole school
        get("/api/academics/end-of-year-report", login("k.amouzou@nanya.test"), "tokoin").andExpect(status().isForbidden());
    }
}
