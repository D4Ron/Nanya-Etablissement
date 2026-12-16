package com.nanya.etablissement.school;

import com.nanya.etablissement.core.common.BadRequestException;
import com.nanya.etablissement.core.org.ModuleKey;
import com.nanya.etablissement.core.tenancy.RequiresModule;
import com.nanya.etablissement.school.Repositories.Classes;
import com.nanya.etablissement.school.Repositories.Students;
import com.nanya.etablissement.school.Repositories.Years;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.*;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Pupils from a spreadsheet (Excel .xlsx or CSV), one row per pupil:
 * nom, prénom, sexe, date de naissance, classe, matricule (optional), parent, téléphone parent.
 * dryRun=true checks everything and saves nothing; a file with errors saves nothing either.
 */
@Tag(name = "Import Excel")
@RestController
@RequestMapping("/api/school/import")
@RequiresModule(ModuleKey.SCHOOL)
@RequiredArgsConstructor
public class ImportController {

    private final Classes classes;
    private final Years years;
    private final Students students;
    private final SchoolService school;

    public record Result(int rows, int created, int enrolled, boolean saved, List<String> errors) {
    }

    @Operation(summary = "Importer des élèves depuis Excel ou CSV")
    @PostMapping(value = "/students", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('students.manage')")
    @Transactional
    public Result students(@RequestParam MultipartFile file, @RequestParam(defaultValue = "false") boolean dryRun) throws IOException {
        List<List<String>> rows = read(file);
        if (rows.size() < 2) {
            throw new BadRequestException("Fichier vide.");
        }
        List<String> header = rows.get(0).stream().map(ImportController::slug).toList();
        int last = col(header, "nom", "nom_de_famille", "last_name");
        int first = col(header, "prenom", "prenoms", "first_name");
        int gender = col(header, "sexe", "genre", "gender");
        int birth = col(header, "date_de_naissance", "naissance", "ne_le", "birth_date");
        int klass = col(header, "classe", "class");
        int matricule = col(header, "matricule");
        int parent = col(header, "parent", "nom_du_parent", "tuteur");
        int phone = col(header, "telephone_parent", "telephone", "tel_parent", "contact");
        if (last < 0 || first < 0 || klass < 0) {
            throw new BadRequestException("Colonnes obligatoires : nom, prénom, classe.");
        }
        UUID year = years.findFirstByCurrentTrue().map(AcademicYear::getId)
                .orElseThrow(() -> new BadRequestException("Définissez d'abord l'année scolaire en cours."));
        Map<String, SchoolClass> byName = new HashMap<>();
        classes.findByAcademicYearIdOrderByName(year).forEach(c -> byName.put(slug(c.getName()), c));

        List<String> errors = new ArrayList<>();
        int created = 0;
        int enrolled = 0;
        for (int i = 1; i < rows.size(); i++) {
            List<String> r = rows.get(i);
            if (r.stream().allMatch(String::isBlank)) {
                continue;
            }
            String where = "Ligne " + (i + 1) + " : ";
            SchoolClass c = byName.get(slug(cell(r, klass)));
            if (cell(r, last).isBlank() || cell(r, first).isBlank()) {
                errors.add(where + "nom ou prénom manquant");
                continue;
            }
            if (c == null) {
                errors.add(where + "classe inconnue « " + cell(r, klass) + " »");
                continue;
            }
            String g = cell(r, gender).toUpperCase();
            g = g.startsWith("F") ? "F" : g.startsWith("M") || g.startsWith("G") ? "M" : null;
            LocalDate born = date(cell(r, birth));
            if (!cell(r, birth).isBlank() && born == null) {
                errors.add(where + "date de naissance illisible « " + cell(r, birth) + " »");
                continue;
            }
            if (dryRun) {
                continue;
            }
            Student s = matricule >= 0 && !cell(r, matricule).isBlank() ? students.findByMatricule(cell(r, matricule)).orElse(null) : null;
            if (s == null) {
                s = new Student();
                s.setFirstName(cell(r, first));
                s.setLastName(cell(r, last).toUpperCase());
                s.setGender(g);
                s.setBirthDate(born);
                s.setMatricule(matricule >= 0 ? cell(r, matricule) : null);
                s = school.createStudent(s);
                created++;
            }
            try {
                school.enrol(s, c, EnrolmentType.NEW);
                enrolled++;
                if (phone >= 0 && !cell(r, phone).isBlank()) {
                    String[] names = (cell(r, parent).isBlank() ? "Parent " + s.getLastName() : cell(r, parent)).split("\\s+", 2);
                    school.attachGuardian(s, names[0], names.length > 1 ? names[1] : s.getLastName(), cell(r, phone), null,
                            GuardianRelationship.OTHER, true);
                }
            } catch (BadRequestException e) {
                errors.add(where + e.getMessage());
            }
        }
        boolean saved = !dryRun && errors.isEmpty();
        if (!dryRun && !errors.isEmpty()) {
            TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
            created = 0;
            enrolled = 0;
        }
        return new Result(rows.size() - 1, created, enrolled, saved, errors);
    }

    static List<List<String>> read(MultipartFile file) throws IOException {
        String name = Objects.toString(file.getOriginalFilename(), "").toLowerCase();
        if (name.endsWith(".xlsx") || name.endsWith(".xls")) {
            try (InputStream in = file.getInputStream(); Workbook book = WorkbookFactory.create(in)) {
                Sheet sheet = book.getSheetAt(0);
                DataFormatter fmt = new DataFormatter(Locale.FRANCE);
                List<List<String>> rows = new ArrayList<>();
                for (Row row : sheet) {
                    List<String> cells = new ArrayList<>();
                    for (int i = 0; i < Math.max(row.getLastCellNum(), 0); i++) {
                        Cell c = row.getCell(i);
                        if (c != null && c.getCellType() == CellType.NUMERIC && DateUtil.isCellDateFormatted(c)) {
                            cells.add(c.getDateCellValue().toInstant().atZone(ZoneId.systemDefault()).toLocalDate().toString());
                        } else {
                            cells.add(c == null ? "" : fmt.formatCellValue(c).trim());
                        }
                    }
                    rows.add(cells);
                }
                return rows;
            }
        }
        String text = new String(file.getBytes(), StandardCharsets.UTF_8).replace("﻿", "");
        char d = text.lines().findFirst().orElse("").chars().filter(ch -> ch == ';').count() > 0 ? ';' : ',';
        return text.lines().map(l -> Arrays.stream(l.split(String.valueOf(d), -1)).map(String::trim).map(x -> x.replace("\"", "")).toList()).toList();
    }

    static String slug(String s) {
        return Normalizer.normalize(Objects.toString(s, ""), Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase()
                .replaceAll("[^a-z0-9]+", "_").replaceAll("^_|_$", "");
    }

    private static int col(List<String> header, String... names) {
        for (String n : names) {
            int i = header.indexOf(n);
            if (i >= 0) {
                return i;
            }
        }
        return -1;
    }

    private static String cell(List<String> r, int i) {
        return i >= 0 && i < r.size() ? r.get(i).trim() : "";
    }

    private static LocalDate date(String v) {
        for (String p : new String[]{"yyyy-MM-dd", "dd/MM/yyyy", "d/M/yyyy", "dd-MM-yyyy", "dd.MM.yyyy"}) {
            try {
                return LocalDate.parse(v, DateTimeFormatter.ofPattern(p));
            } catch (Exception ignored) {
                // next
            }
        }
        return null;
    }
}
