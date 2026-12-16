package com.nanya.etablissement.university;

import com.nanya.etablissement.academics.GradeBook;
import com.nanya.etablissement.school.AcademicPeriod;
import com.nanya.etablissement.school.SchoolClass;
import com.nanya.etablissement.university.UniversityRepos.Units;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

/**
 * LMD rules. A teaching unit (UE) groups subjects; its average is the coefficient-weighted
 * mean of its subjects. A UE is acquired at 10/20, or compensated when the semester average
 * reaches 10 and the UE stays above its eliminatory mark. Credits of acquired and
 * compensated UEs are earned for good.
 */
@Service
@RequiredArgsConstructor
public class Lmd {

    public static final BigDecimal PASS = BigDecimal.TEN;

    private final GradeBook book;
    private final Units units;

    public enum UnitStatus { ACQUIRED, COMPENSATED, FAILED, INCOMPLETE }

    public record UnitResult(UUID unitId, String code, String name, int credits, BigDecimal average, UnitStatus status) {
    }

    public record StudentSemester(UUID studentId, String matricule, String name, List<UnitResult> units, BigDecimal average,
                                  int creditsEarned, int creditsTotal, boolean validated) {
    }

    public List<StudentSemester> semester(SchoolClass schoolClass, AcademicPeriod period) {
        GradeBook.ClassReport report = book.classReport(schoolClass, period, false);
        List<TeachingUnit> list = units.findByLevelIdAndSemesterOrderByCode(schoolClass.getLevel().getId(), period.getPosition());
        List<StudentSemester> result = new ArrayList<>();
        for (GradeBook.Row row : report.students()) {
            List<UnitResult> unitResults = new ArrayList<>();
            BigDecimal weighted = BigDecimal.ZERO;
            int totalCredits = 0;
            boolean complete = true;
            for (TeachingUnit unit : list) {
                Map<UUID, BigDecimal> averages = new HashMap<>();
                Map<UUID, BigDecimal> coefficients = new HashMap<>();
                for (GradeBook.SubjectColumn c : report.subjects()) {
                    if (unit.getId().equals(c.teachingUnitId())) {
                        averages.put(c.assignmentId(), row.subjects().get(c.assignmentId()));
                        coefficients.put(c.assignmentId(), c.coefficient());
                    }
                }
                BigDecimal avg = averages.values().stream().anyMatch(Objects::isNull) ? null : GradeBook.weighted(averages, coefficients);
                unitResults.add(new UnitResult(unit.getId(), unit.getCode(), unit.getName(), unit.getCredits(), avg, null));
                totalCredits += unit.getCredits();
                if (avg == null) {
                    complete = false;
                } else {
                    weighted = weighted.add(avg.multiply(BigDecimal.valueOf(unit.getCredits())));
                }
            }
            BigDecimal average = complete && totalCredits > 0 ? weighted.divide(BigDecimal.valueOf(totalCredits), 2, RoundingMode.HALF_UP) : null;
            boolean compensation = average != null && average.compareTo(PASS) >= 0;
            int earned = 0;
            List<UnitResult> finalUnits = new ArrayList<>();
            for (int i = 0; i < unitResults.size(); i++) {
                UnitResult u = unitResults.get(i);
                UnitStatus status = u.average() == null ? UnitStatus.INCOMPLETE
                        : u.average().compareTo(PASS) >= 0 ? UnitStatus.ACQUIRED
                        : compensation && u.average().compareTo(list.get(i).getEliminatoryMark()) >= 0 ? UnitStatus.COMPENSATED
                        : UnitStatus.FAILED;
                if (status == UnitStatus.ACQUIRED || status == UnitStatus.COMPENSATED) {
                    earned += u.credits();
                }
                finalUnits.add(new UnitResult(u.unitId(), u.code(), u.name(), u.credits(), u.average(), status));
            }
            result.add(new StudentSemester(row.studentId(), row.matricule(), row.name(), finalUnits, average, earned, totalCredits,
                    totalCredits > 0 && earned == totalCredits));
        }
        return result;
    }
}
