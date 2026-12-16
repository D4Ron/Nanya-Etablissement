package com.nanya.etablissement.academics;

import com.nanya.etablissement.academics.Repos.*;
import com.nanya.etablissement.school.*;
import com.nanya.etablissement.school.Repositories.Enrolments;
import com.nanya.etablissement.school.Repositories.Periods;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Averages and ranks, same rules as the Établissement app: each mark brought back to /20,
 * subject average weighted by assessment weight, general average weighted by subject
 * coefficient (or plain mean), equal averages share a rank.
 */
@Service
@RequiredArgsConstructor
public class GradeBook {

    private final Assignments assignments;
    private final Grades grades;
    private final Enrolments enrolments;
    private final Curriculum curriculum;
    private final Periods periods;
    private final Settings settings;

    public record SubjectColumn(UUID assignmentId, UUID subjectId, String subject, String teacher, BigDecimal coefficient,
                                Integer credits, UUID teachingUnitId, BigDecimal min, BigDecimal max, BigDecimal mean) {
    }

    public record Row(UUID studentId, String matricule, String name, Map<UUID, BigDecimal> subjects, BigDecimal average, Integer rank) {
    }

    public record ClassReport(UUID classId, UUID periodId, List<SubjectColumn> subjects, List<Row> students, BigDecimal classMean,
                              int passed, BigDecimal passMark) {
    }

    public record YearRow(UUID studentId, UUID enrolmentId, String name, Map<UUID, BigDecimal> periods, BigDecimal average, Integer rank) {
    }

    public ReportSettings settings() {
        return settings.findFirstBy().orElseGet(ReportSettings::new);
    }

    public ClassReport classReport(SchoolClass schoolClass, AcademicPeriod period, boolean publishedOnly) {
        List<TeachingAssignment> list = assignments.findBySchoolClassId(schoolClass.getId()).stream()
                .sorted(Comparator.comparing(a -> a.getSubject().getName())).toList();
        Map<UUID, CurriculumEntry> entries = curriculum.findByLevelId(schoolClass.getLevel().getId()).stream()
                .collect(Collectors.toMap(e -> e.getSubject().getId(), e -> e, (a, b) -> a));
        boolean simple = "SIMPLE".equals(settings().getStyle());
        List<Student> students = enrolments.findBySchoolClassIdAndStatusOrderByStudentLastNameAscStudentFirstNameAsc(
                schoolClass.getId(), EnrolmentStatus.ACTIVE).stream().map(Enrolment::getStudent).toList();

        Map<String, List<Grade>> byCell = grades.forClassAndPeriod(period.getId(), schoolClass.getId()).stream()
                .filter(g -> !publishedOnly || g.getAssessment().getPublishedAt() != null)
                .collect(Collectors.groupingBy(g -> g.getAssessment().getAssignment().getId() + "|" + g.getStudent().getId()));

        Map<UUID, BigDecimal> coefficients = new HashMap<>();
        for (TeachingAssignment a : list) {
            CurriculumEntry e = entries.get(a.getSubject().getId());
            coefficients.put(a.getId(), simple || e == null || e.getCoefficient() == null ? BigDecimal.ONE : e.getCoefficient());
        }

        List<Row> rows = new ArrayList<>();
        for (Student s : students) {
            Map<UUID, BigDecimal> averages = new LinkedHashMap<>();
            for (TeachingAssignment a : list) {
                averages.put(a.getId(), subjectAverage(byCell.getOrDefault(a.getId() + "|" + s.getId(), List.of())));
            }
            rows.add(new Row(s.getId(), s.getMatricule(), s.fullName(), averages, weighted(averages, coefficients), null));
        }
        rows = ranked(rows, Row::average, (r, rank) -> new Row(r.studentId(), r.matricule(), r.name(), r.subjects(), r.average(), rank));

        List<SubjectColumn> columns = new ArrayList<>();
        for (TeachingAssignment a : list) {
            List<BigDecimal> values = rows.stream().map(r -> r.subjects().get(a.getId())).filter(Objects::nonNull).toList();
            CurriculumEntry e = entries.get(a.getSubject().getId());
            columns.add(new SubjectColumn(a.getId(), a.getSubject().getId(), a.getSubject().getName(),
                    a.getTeacher() == null ? null : a.getTeacher().getAccount().getName(), coefficients.get(a.getId()),
                    e == null ? null : e.getCredits(), e == null ? null : e.getTeachingUnitId(),
                    values.stream().min(Comparator.naturalOrder()).orElse(null), values.stream().max(Comparator.naturalOrder()).orElse(null),
                    mean(values)));
        }
        BigDecimal passMark = settings().getPassMark();
        List<BigDecimal> averages = rows.stream().map(Row::average).filter(Objects::nonNull).toList();
        int passed = (int) averages.stream().filter(a -> a.compareTo(passMark) >= 0).count();
        return new ClassReport(schoolClass.getId(), period.getId(), columns, rows, mean(averages), passed, passMark);
    }

    public List<YearRow> yearReport(SchoolClass schoolClass) {
        List<AcademicPeriod> list = periods.findByAcademicYearIdOrderByPosition(schoolClass.getAcademicYear().getId());
        Map<UUID, ClassReport> reports = new LinkedHashMap<>();
        list.forEach(p -> reports.put(p.getId(), classReport(schoolClass, p, false)));
        Map<UUID, UUID> enrolmentOf = enrolments.findBySchoolClassIdAndStatusOrderByStudentLastNameAscStudentFirstNameAsc(
                schoolClass.getId(), EnrolmentStatus.ACTIVE).stream().collect(Collectors.toMap(e -> e.getStudent().getId(), Enrolment::getId));
        List<YearRow> rows = new ArrayList<>();
        for (Enrolment e : enrolments.findBySchoolClassIdAndStatusOrderByStudentLastNameAscStudentFirstNameAsc(schoolClass.getId(), EnrolmentStatus.ACTIVE)) {
            Map<UUID, BigDecimal> byPeriod = new LinkedHashMap<>();
            reports.forEach((periodId, report) -> byPeriod.put(periodId, report.students().stream()
                    .filter(r -> r.studentId().equals(e.getStudent().getId())).findFirst().map(Row::average).orElse(null)));
            rows.add(new YearRow(e.getStudent().getId(), enrolmentOf.get(e.getStudent().getId()), e.getStudent().fullName(), byPeriod,
                    mean(byPeriod.values().stream().filter(Objects::nonNull).toList()), null));
        }
        return ranked(rows, YearRow::average, (r, rank) -> new YearRow(r.studentId(), r.enrolmentId(), r.name(), r.periods(), r.average(), rank));
    }

    public DecisionType suggest(BigDecimal annualAverage, Level level) {
        if (annualAverage == null) {
            return DecisionType.PENDING;
        }
        if (annualAverage.compareTo(settings().getPassMark()) >= 0) {
            return level.isFinalLevel() ? DecisionType.GRADUATED : DecisionType.PROMOTED;
        }
        return DecisionType.REPEAT;
    }

    public static BigDecimal subjectAverage(Collection<Grade> list) {
        BigDecimal sum = BigDecimal.ZERO;
        BigDecimal weights = BigDecimal.ZERO;
        for (Grade g : list) {
            if (g.getScore() == null) {
                continue;
            }
            sum = sum.add(g.onTwenty().multiply(g.getAssessment().getWeight()));
            weights = weights.add(g.getAssessment().getWeight());
        }
        return weights.signum() == 0 ? null : sum.divide(weights, 2, RoundingMode.HALF_UP);
    }

    public static BigDecimal weighted(Map<UUID, BigDecimal> averages, Map<UUID, BigDecimal> coefficients) {
        BigDecimal sum = BigDecimal.ZERO;
        BigDecimal total = BigDecimal.ZERO;
        for (var entry : averages.entrySet()) {
            if (entry.getValue() == null) {
                continue;
            }
            BigDecimal c = coefficients.getOrDefault(entry.getKey(), BigDecimal.ONE);
            sum = sum.add(entry.getValue().multiply(c));
            total = total.add(c);
        }
        return total.signum() == 0 ? null : sum.divide(total, 2, RoundingMode.HALF_UP);
    }

    public static BigDecimal mean(Collection<BigDecimal> values) {
        if (values.isEmpty()) {
            return null;
        }
        return values.stream().reduce(BigDecimal.ZERO, BigDecimal::add).divide(BigDecimal.valueOf(values.size()), 2, RoundingMode.HALF_UP);
    }

    /** Equal averages share a rank (1, 2, 2, 4). Rows without an average keep no rank. */
    static <R> List<R> ranked(List<R> rows, java.util.function.Function<R, BigDecimal> average, java.util.function.BiFunction<R, Integer, R> withRank) {
        List<R> sorted = rows.stream().filter(r -> average.apply(r) != null)
                .sorted(Comparator.comparing(average).reversed()).toList();
        Map<R, Integer> ranks = new IdentityHashMap<>();
        int position = 0;
        int rank = 0;
        BigDecimal previous = null;
        for (R r : sorted) {
            position++;
            if (previous == null || average.apply(r).compareTo(previous) != 0) {
                rank = position;
                previous = average.apply(r);
            }
            ranks.put(r, rank);
        }
        return rows.stream().map(r -> withRank.apply(r, ranks.get(r))).toList();
    }

    public static String ordinal(Integer rank) {
        return rank == null ? "—" : rank == 1 ? "1er" : rank + "e";
    }
}
