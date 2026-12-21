package com.nanya.etablissement.academics;

import com.nanya.etablissement.school.*;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

/**
 * End-of-year exam report, as the inspection asks for it ("rapport de compo"): for each level of a cycle,
 * pupils enrolled, absent, dropped out, who sat the exam, passed and failed, boys and girls apart; and for each
 * subject the range of marks (lowest, highest, mean, and how many pupils in 0–6, 6–10, 10–15, 15–20).
 *
 * <ul>
 *   <li>Enrolled: this year's enrolments in the cycle's classes, pending ones left out.</li>
 *   <li>Dropped out: enrolments marked withdrawn (departure from the school).</li>
 *   <li>Sat the exam: not withdrawn, with at least one mark in the chosen period (only compositions,
 *       that is exams, unless asked otherwise).</li>
 *   <li>Passed: for the whole year, the jury's decision when there is one (promoted or graduated), otherwise
 *       the average against the pass mark of the report-card settings; for one period, the period average.</li>
 *   <li>Absent: enrolled minus dropped out minus sat the exam, as on the paper report.</li>
 * </ul>
 * Pupils without a recorded sex are counted apart ({@code missingGender}) since every figure is split boys/girls.
 */
@Service
@RequiredArgsConstructor
public class EndOfYearReport {

    /** Whole year: periods averaged, like the year report of the grade book. */
    public static final int WHOLE_YEAR = 0;
    static final Set<AssessmentType> COMPOSITIONS = EnumSet.of(AssessmentType.EXAM, AssessmentType.FINAL);
    static final BigDecimal SIX = BigDecimal.valueOf(6), TEN = BigDecimal.TEN, FIFTEEN = BigDecimal.valueOf(15);

    private final EntityManager em;
    private final GradeBook book;
    private final Repositories.Years years;
    private final Repositories.Periods periods;
    private final Repositories.Cycles cycles;
    private final Repositories.Levels levels;
    private final Repos.Curriculum curriculum;
    private final Repos.Decisions decisions;

    /** Boys and girls; the total is their sum. */
    public record Count(int g, int f) {
        @JsonProperty
        public int t() {
            return g + f;
        }

        Count plus(Count o) {
            return new Count(g + o.g, f + o.f);
        }
    }

    public record LevelStats(String level, Count enrolled, Count dropped, Count sat, Count passed) {
        @JsonProperty
        public Count absent() {
            return new Count(enrolled.g - sat.g - dropped.g, enrolled.f - sat.f - dropped.f);
        }

        @JsonProperty
        public Count failed() {
            return new Count(sat.g - passed.g, sat.f - passed.f);
        }

        /** Share of pupils who passed, out of those who sat the exam (null when nobody sat). */
        @JsonProperty
        public BigDecimal passRate() {
            return sat.t() == 0 ? null : BigDecimal.valueOf(passed.t() * 100L).divide(BigDecimal.valueOf(sat.t()), 2, java.math.RoundingMode.HALF_UP);
        }

        LevelStats plus(LevelStats o) {
            return new LevelStats(level, enrolled.plus(o.enrolled), dropped.plus(o.dropped), sat.plus(o.sat), passed.plus(o.passed));
        }
    }

    public record SubjectRange(String subject, String name, int atLeastTen, BigDecimal min, BigDecimal max, BigDecimal mean,
                               int below6, int from6to10, int from10to15, int from15to20) {
    }

    public record LevelRange(String level, Count sat, List<SubjectRange> subjects) {
    }

    public record EstablishmentReport(String establishment, List<LevelStats> levels, LevelStats total, List<LevelRange> ranges,
                                      int missingGender) {
    }

    public record Report(String year, String cycle, String scope, boolean compositionsOnly, BigDecimal passMark,
                         List<String> levels, List<EstablishmentReport> establishments) {
    }

    public record Options(CycleType cycle, int period, boolean compositionsOnly) {
    }

    /** The cycle used when none is asked for: lower secondary, else the first cycle that is not preschool. */
    public CycleType defaultCycle() {
        List<Cycle> all = cycles.findAllByOrderByPosition();
        return all.stream().map(Cycle::getType).filter(t -> t == CycleType.LOWER_SECONDARY).findFirst()
                .or(() -> all.stream().map(Cycle::getType).filter(t -> t != CycleType.PRESCHOOL).findFirst())
                .orElse(CycleType.LOWER_SECONDARY);
    }

    public BigDecimal passMark() {
        return book.settings().getPassMark();
    }

    /** Year, cycle and period labels of the current establishment, for the title of the report. */
    public String[] labels(Options o) {
        AcademicYear year = years.findFirstByCurrentTrue().orElse(null);
        String cycle = cycles.findAllByOrderByPosition().stream().filter(c -> c.getType() == o.cycle()).map(Cycle::getName)
                .findFirst().orElse(o.cycle().name());
        String scope = "Année entière";
        if (o.period() != WHOLE_YEAR && year != null) {
            scope = periods.findByAcademicYearIdOrderByPosition(year.getId()).stream().filter(p -> p.getPosition() == o.period())
                    .map(AcademicPeriod::getName).findFirst().orElse("Période " + o.period());
        }
        return new String[]{year == null ? "" : year.getName(), cycle, scope};
    }

    /** The figures of the current establishment (call inside its tenant). */
    public EstablishmentReport compute(String establishmentName, Options o) {
        AcademicYear year = years.findFirstByCurrentTrue().orElse(null);
        Optional<Cycle> cycle = cycles.findAllByOrderByPosition().stream().filter(c -> c.getType() == o.cycle()).findFirst();
        if (year == null || cycle.isEmpty()) {
            return new EstablishmentReport(establishmentName, List.of(), new LevelStats("TOTAL", z(), z(), z(), z()), List.of(), 0);
        }
        List<Level> cycleLevels = levels.findAllByOrderByCyclePositionAscPositionAsc().stream()
                .filter(l -> l.getCycle().getId().equals(cycle.get().getId())).toList();
        List<AcademicPeriod> yearPeriods = periods.findByAcademicYearIdOrderByPosition(year.getId());
        List<UUID> scopePeriods = yearPeriods.stream().filter(p -> o.period() == WHOLE_YEAR || p.getPosition() == o.period())
                .map(AcademicPeriod::getId).toList();
        BigDecimal passMark = book.settings().getPassMark();
        boolean simple = "SIMPLE".equals(book.settings().getStyle());

        List<Enrolment> enrolments = em.createQuery("""
                        select e from Enrolment e join fetch e.student join fetch e.schoolClass c join fetch c.level
                        where e.academicYear.id = :year and e.status <> :pending""", Enrolment.class)
                .setParameter("year", year.getId()).setParameter("pending", EnrolmentStatus.PENDING).getResultList();
        List<Grade> grades = scopePeriods.isEmpty() ? List.of() : em.createQuery("""
                        select g from Grade g join fetch g.assessment a join fetch a.assignment s join fetch s.subject
                        where a.period.id in :periods and g.score is not null""", Grade.class)
                .setParameter("periods", scopePeriods).getResultList().stream()
                .filter(g -> !o.compositionsOnly() || COMPOSITIONS.contains(g.getAssessment().getType())).toList();
        // pupil -> period -> subject -> marks
        Map<UUID, Map<UUID, Map<UUID, List<Grade>>>> marks = new HashMap<>();
        Map<UUID, Subject> subjectsById = new HashMap<>();
        for (Grade g : grades) {
            Subject s = g.getAssessment().getAssignment().getSubject();
            subjectsById.put(s.getId(), s);
            marks.computeIfAbsent(g.getStudent().getId(), k -> new HashMap<>())
                    .computeIfAbsent(g.getAssessment().getPeriod().getId(), k -> new HashMap<>())
                    .computeIfAbsent(s.getId(), k -> new ArrayList<>()).add(g);
        }
        Map<UUID, DecisionType> decided = o.period() != WHOLE_YEAR ? Map.of() : decisions.findByEnrolmentIdIn(
                        enrolments.stream().map(Enrolment::getId).toList()).stream()
                .filter(d -> d.getDecision() != null && d.getDecision() != DecisionType.PENDING)
                .collect(Collectors.toMap(d -> d.getEnrolment().getId(), YearDecision::getDecision, (a, b) -> a));

        List<LevelStats> stats = new ArrayList<>();
        List<LevelRange> ranges = new ArrayList<>();
        int missingGender = 0;
        for (Level level : cycleLevels) {
            Map<UUID, BigDecimal> coefficients = new HashMap<>();
            List<Subject> programme = new ArrayList<>();
            for (CurriculumEntry e : curriculum.findByLevelId(level.getId())) {
                coefficients.put(e.getSubject().getId(), simple || e.getCoefficient() == null ? BigDecimal.ONE : e.getCoefficient());
                programme.add(e.getSubject());
            }
            int[] enrolled = new int[2], dropped = new int[2], sat = new int[2], passed = new int[2];
            Map<UUID, List<BigDecimal>> bySubject = new LinkedHashMap<>();
            List<Enrolment> here = enrolments.stream().filter(e -> e.getSchoolClass().getLevel().getId().equals(level.getId())).toList();
            for (Enrolment e : here) {
                int sex = sex(e.getStudent().getGender());
                if (sex < 0) {
                    missingGender++;
                    continue;
                }
                enrolled[sex]++;
                if (e.getStatus() == EnrolmentStatus.WITHDRAWN) {
                    dropped[sex]++;
                    continue;
                }
                Map<UUID, Map<UUID, List<Grade>>> mine = marks.getOrDefault(e.getStudent().getId(), Map.of());
                if (mine.isEmpty()) {
                    continue;
                }
                sat[sex]++;
                // subject average per period, then the period general average
                Map<UUID, List<BigDecimal>> subjectAcrossPeriods = new HashMap<>();
                List<BigDecimal> generals = new ArrayList<>();
                for (UUID p : scopePeriods) {
                    Map<UUID, BigDecimal> averages = new HashMap<>();
                    mine.getOrDefault(p, Map.of()).forEach((subject, list) -> {
                        BigDecimal avg = GradeBook.subjectAverage(list);
                        if (avg != null) {
                            averages.put(subject, avg);
                            subjectAcrossPeriods.computeIfAbsent(subject, k -> new ArrayList<>()).add(avg);
                        }
                    });
                    BigDecimal general = GradeBook.weighted(averages, coefficients);
                    if (general != null) {
                        generals.add(general);
                    }
                }
                subjectAcrossPeriods.forEach((subject, list) -> bySubject.computeIfAbsent(subject, k -> new ArrayList<>()).add(GradeBook.mean(list)));
                BigDecimal average = GradeBook.mean(generals);
                DecisionType decision = decided.get(e.getId());
                boolean ok = decision != null
                        ? decision == DecisionType.PROMOTED || decision == DecisionType.GRADUATED
                        : average != null && average.compareTo(passMark) >= 0;
                if (ok) {
                    passed[sex]++;
                }
            }
            stats.add(new LevelStats(level.getName(), c(enrolled), c(dropped), c(sat), c(passed)));

            // subjects of the programme first (by name), then any other subject that has marks
            List<Subject> columns = new ArrayList<>(programme.stream().sorted(Comparator.comparing(Subject::getName)).toList());
            bySubject.keySet().stream().filter(id -> columns.stream().noneMatch(s -> s.getId().equals(id)))
                    .map(subjectsById::get).sorted(Comparator.comparing(Subject::getName)).forEach(columns::add);
            List<SubjectRange> subjectRanges = columns.stream().map(s -> range(s, bySubject.getOrDefault(s.getId(), List.of()))).toList();
            ranges.add(new LevelRange(level.getName(), c(sat), subjectRanges));
        }
        LevelStats total = stats.stream().reduce(new LevelStats("TOTAL", z(), z(), z(), z()), LevelStats::plus);
        return new EstablishmentReport(establishmentName, stats, new LevelStats("TOTAL", total.enrolled(), total.dropped(), total.sat(), total.passed()),
                ranges, missingGender);
    }

    static SubjectRange range(Subject s, List<BigDecimal> values) {
        int b0 = 0, b6 = 0, b10 = 0, b15 = 0;
        for (BigDecimal v : values) {
            if (v.compareTo(SIX) < 0) b0++;
            else if (v.compareTo(TEN) < 0) b6++;
            else if (v.compareTo(FIFTEEN) < 0) b10++;
            else b15++;
        }
        String label = s.getCode() == null || s.getCode().isBlank() ? s.getName() : s.getCode();
        return new SubjectRange(label, s.getName(), b10 + b15, values.stream().min(Comparator.naturalOrder()).orElse(null),
                values.stream().max(Comparator.naturalOrder()).orElse(null), GradeBook.mean(values), b0, b6, b10, b15);
    }

    /** 0 boy, 1 girl, -1 unknown. */
    static int sex(String gender) {
        if (gender == null) return -1;
        return switch (gender.trim().toUpperCase()) {
            case "M", "G", "H" -> 0;
            case "F" -> 1;
            default -> -1;
        };
    }

    private static Count c(int[] v) {
        return new Count(v[0], v[1]);
    }

    private static Count z() {
        return new Count(0, 0);
    }
}
