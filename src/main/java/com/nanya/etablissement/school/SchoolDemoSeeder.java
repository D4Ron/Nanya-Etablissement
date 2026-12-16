package com.nanya.etablissement.school;

import com.nanya.etablissement.academics.*;
import com.nanya.etablissement.core.identity.AccountRepository;
import com.nanya.etablissement.core.org.Campus;
import com.nanya.etablissement.core.org.CampusRepository;
import com.nanya.etablissement.core.org.EstablishmentRepository;
import com.nanya.etablissement.core.tenancy.Tenants;
import com.nanya.etablissement.finance.FeeItem;
import com.nanya.etablissement.finance.FinanceRepos;
import com.nanya.etablissement.finance.BillingService;
import com.nanya.etablissement.school.Repositories.*;
import com.nanya.etablissement.university.*;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/** Demo school (tokoin) and university (bujumbura): classes, pupils, families, marks, fees. */
@Component
@Order(10)
@RequiredArgsConstructor
@ConditionalOnProperty(name = "nanya.seed.demo", havingValue = "true")
public class SchoolDemoSeeder implements ApplicationRunner {

    private final Tenants tenants;
    private final EstablishmentRepository establishments;
    private final AccountRepository accounts;
    private final CampusRepository campuses;
    private final Years years;
    private final Periods periods;
    private final Cycles cycles;
    private final Levels levels;
    private final Rooms rooms;
    private final Classes classes;
    private final Staff staff;
    private final RequiredDocuments documents;
    private final SchoolService school;
    private final Repos.Subjects subjects;
    private final Repos.Curriculum curriculum;
    private final Repos.Assignments assignments;
    private final Repos.Slots slots;
    private final Repos.Assessments assessments;
    private final Repos.Grades grades;
    private final Repos.Settings settings;
    private final FinanceRepos.Fees fees;
    private final BillingService billing;
    private final UniversityRepos.Faculties faculties;
    private final UniversityRepos.Departments departments;
    private final UniversityRepos.Programmes programmes;
    private final UniversityRepos.Units units;

    @Override
    public void run(ApplicationArguments args) {
        var tokoin = establishments.findBySlug("tokoin").orElse(null);
        if (tokoin == null) {
            return;
        }
        boolean done = tenants.inside(tenants.of(tokoin), () -> !years.findAll().isEmpty());
        if (done) {
            return;
        }
        tenants.inside(tenants.of(tokoin), () -> {
            seedSchool();
            return null;
        });
        establishments.findBySlug("bujumbura").ifPresent(b -> tenants.inside(tenants.of(b), () -> {
            seedUniversity();
            return null;
        }));
    }

    private void seedSchool() {
        Campus campus = campuses.findAll().get(0);
        AcademicYear year = year("2026 – 2027", LocalDate.of(2026, 9, 14), LocalDate.of(2027, 7, 10), PeriodType.TRIMESTER);
        Cycle pre = cycle(CycleType.PRESCHOOL, "Maternelle", 1);
        Cycle primary = cycle(CycleType.PRIMARY, "Primaire", 2);
        Cycle college = cycle(CycleType.LOWER_SECONDARY, "Collège", 3);
        level(pre, "Grande section", 1, true);
        Level cm2 = level(primary, "CM2", 6, true);
        level(college, "6e", 1, false);
        Level troisieme = level(college, "3e", 4, true);
        Room s1 = room(campus, "Salle 1", RoomType.CLASSROOM, 45);
        Room s2 = room(campus, "Salle 2", RoomType.CLASSROOM, 45);
        room(campus, "Laboratoire", RoomType.LABORATORY, 30);
        SchoolClass c3 = klass(year, troisieme, campus, s1, "3e A", 45);
        SchoolClass ccm2 = klass(year, cm2, campus, s2, "CM2 A", 45);
        for (String d : List.of("Acte de naissance", "Bulletins de l'année précédente", "Deux photos d'identité")) {
            RequiredDocument doc = new RequiredDocument();
            doc.setName(d);
            documents.save(doc);
        }

        StaffProfile teacher = new StaffProfile();
        teacher.setAccount(accounts.findByEmailIgnoreCase("k.amouzou@nanya.test").orElseThrow());
        teacher.setQualification("Licence de mathématiques");
        teacher.setContractType(ContractType.PART_TIME);
        teacher.setMaxWeeklyHours(18);
        teacher = staff.save(teacher);

        String[][] subjectList = {{"Mathématiques", "MATH", "4"}, {"Français", "FR", "4"}, {"Sciences de la vie et de la terre", "SVT", "2"},
                {"Histoire-Géographie", "HG", "2"}, {"Anglais", "ANG", "2"}};
        TeachingAssignment maths3 = null;
        for (String[] sub : subjectList) {
            Subject s = new Subject();
            s.setName(sub[0]);
            s.setCode(sub[1]);
            s = subjects.save(s);
            for (Level l : List.of(troisieme, cm2)) {
                CurriculumEntry e = new CurriculumEntry();
                e.setLevel(l);
                e.setSubject(s);
                e.setCoefficient(new BigDecimal(l == cm2 ? "1" : sub[2]));
                curriculum.save(e);
            }
            TeachingAssignment a = new TeachingAssignment();
            a.setSchoolClass(c3);
            a.setSubject(s);
            if (sub[1].equals("MATH")) {
                a.setTeacher(teacher);
                maths3 = a;
            }
            assignments.save(a);
            if (sub[1].equals("MATH") || sub[1].equals("FR")) {
                TeachingAssignment b = new TeachingAssignment();
                b.setSchoolClass(ccm2);
                b.setSubject(s);
                b.setTeacher(sub[1].equals("MATH") ? teacher : null);
                assignments.save(b);
            }
        }
        TimetableSlot slot = new TimetableSlot();
        slot.setAssignment(maths3);
        slot.setRoom(s1);
        slot.setWeekday(1);
        slot.setStartsAt(LocalTime.of(7, 30));
        slot.setEndsAt(LocalTime.of(9, 30));
        slots.save(slot);

        String[][] pupils = {{"Kossi", "MENSAH", "M"}, {"Afi", "KOUMA", "F"}, {"Yao", "AGBEKO", "M"}, {"Essi", "LAWSON", "F"},
                {"Komla", "ADJAVON", "M"}, {"Abla", "SOSSOU", "F"}};
        String[] phones = {"91234567", "90112233", "90223344", "90334455", "90445566", "90556677"};
        Student kossi = null;
        for (int i = 0; i < pupils.length; i++) {
            Student s = new Student();
            s.setFirstName(pupils[i][0]);
            s.setLastName(pupils[i][1]);
            s.setGender(pupils[i][2]);
            s.setBirthDate(LocalDate.of(2012, 1 + i, 10 + i));
            s = school.createStudent(s);
            school.enrol(s, c3, EnrolmentType.RE_ENROLMENT);
            school.attachGuardian(s, i == 0 ? "Ama" : "Parent", pupils[i][1], phones[i], null,
                    i == 0 ? GuardianRelationship.MOTHER : GuardianRelationship.FATHER, true);
            if (i == 0) {
                kossi = s;
            }
        }
        Student sister = new Student();
        sister.setFirstName("Akossiwa");
        sister.setLastName("MENSAH");
        sister.setGender("F");
        sister.setBirthDate(LocalDate.of(2015, 4, 2));
        sister = school.createStudent(sister);
        school.enrol(sister, ccm2, EnrolmentType.RE_ENROLMENT);
        school.attachGuardian(sister, "Ama", "MENSAH", "91234567", null, GuardianRelationship.MOTHER, true);

        // Trimester 1: a published maths test and an unpublished one.
        AcademicPeriod t1 = periods.findByAcademicYearIdOrderByPosition(year.getId()).get(0);
        Assessment test = new Assessment();
        test.setAssignment(maths3);
        test.setPeriod(t1);
        test.setTitle("Devoir 1 — équations");
        test.setHeldOn(LocalDate.of(2026, 10, 15));
        test.setPublishedAt(Instant.now());
        test = assessments.save(test);
        double[] marks = {14.5, 11, 8, 16, 12.5, 9.5};
        int i = 0;
        for (Enrolment e : sortedEnrolments(c3)) {
            Grade g = new Grade();
            g.setAssessment(test);
            g.setStudent(e.getStudent());
            g.setScore(BigDecimal.valueOf(marks[i++ % marks.length]));
            grades.save(g);
        }

        ReportSettings rs = new ReportSettings();
        rs.setMinistryLine("République Togolaise — Ministère des Enseignements Primaire et Secondaire");
        rs.setMotto("Travail — Liberté — Patrie");
        settings.save(rs);

        fee(year, null, "Inscription", "25000", LocalDate.of(2026, 9, 14));
        fee(year, troisieme, "Scolarité — 1re tranche", "60000", LocalDate.of(2026, 10, 15));
        fee(year, troisieme, "Scolarité — 2e tranche", "50000", LocalDate.of(2027, 1, 15));
        fee(year, troisieme, "Scolarité — 3e tranche", "40000", LocalDate.of(2027, 4, 15));
        fee(year, cm2, "Scolarité — tranche unique", "90000", LocalDate.of(2026, 10, 15));
        // Due a few days after the demo starts, so that the demo always shows a pupil in yellow.
        fee(year, cm2, "Sortie pédagogique", "5000", LocalDate.now().plusDays(4));
        sortedEnrolments(c3).forEach(billing::invoiceFor);
        sortedEnrolments(ccm2).forEach(billing::invoiceFor);

        // A mix of situations for the fee colours (AGBEKO and Kossi MENSAH stay unpaid: the tests pay for them).
        java.util.Map<String, String> paid = java.util.Map.of("KOUMA", "85000", "SOSSOU", "175000", "LAWSON", "25000");
        for (Enrolment e : sortedEnrolments(c3)) {
            String amount = paid.get(e.getStudent().getLastName());
            if (amount != null) {
                billing.record(billing.invoiceFor(e), new BigDecimal(amount), com.nanya.etablissement.finance.PaymentMethod.CASH, null,
                        "Famille " + e.getStudent().getLastName(), LocalDate.of(2026, 10, 10));
            }
        }
        sortedEnrolments(ccm2).forEach(e -> billing.record(billing.invoiceFor(e), new BigDecimal("115000"),
                com.nanya.etablissement.finance.PaymentMethod.MOBILE_MONEY, "TMONEY-88412", "Ama MENSAH", LocalDate.of(2026, 10, 12)));
    }

    private List<Enrolment> sortedEnrolments(SchoolClass c) {
        return school.enrolmentsOf(c);
    }

    private void seedUniversity() {
        List<Campus> list = campuses.findAll();
        Campus rohero = list.stream().filter(c -> c.getName().contains("Rohero")).findFirst().orElse(list.get(0));
        AcademicYear year = year("2026 – 2027", LocalDate.of(2026, 10, 5), LocalDate.of(2027, 9, 30), PeriodType.SEMESTER);
        Cycle licence = cycle(CycleType.UNIVERSITY, "Licence", 1);
        Level l1 = level(licence, "Licence 1", 1, false);
        level(licence, "Licence 2", 2, false);
        level(licence, "Licence 3", 3, true);
        Room amphi = room(rohero, "Amphi A", RoomType.AMPHITHEATRE, 250);

        Faculty sciences = new Faculty();
        sciences.setName("Faculté des Sciences économiques et de gestion");
        sciences.setCode("FSEG");
        sciences = faculties.save(sciences);
        Faculty institute = new Faculty();
        institute.setName("Institut supérieur de commerce");
        institute.setCode("ISC");
        institute.setKind(FacultyKind.INSTITUTE);
        faculties.save(institute);
        Department dept = new Department();
        dept.setFaculty(sciences);
        dept.setName("Gestion");
        dept = departments.save(dept);
        Programme gestion = new Programme();
        gestion.setDepartment(dept);
        gestion.setName("Gestion des entreprises");
        gestion.setCode("GE");
        gestion.setAdmissionRequirement("Diplôme d'État, 50 % au moins à l'examen national");
        gestion = programmes.save(gestion);

        SchoolClass ge1 = klass(year, l1, rohero, amphi, "GE L1", 250);
        ge1.setProgrammeId(gestion.getId());

        TeachingUnit ue1 = unit(l1, "UE101", "Fondamentaux de gestion", 6);
        TeachingUnit ue2 = unit(l1, "UE102", "Outils quantitatifs", 4);
        for (Object[] s : new Object[][]{{"Comptabilité générale", ue1, "2"}, {"Introduction au management", ue1, "1"},
                {"Mathématiques financières", ue2, "1"}}) {
            Subject sub = new Subject();
            sub.setName((String) s[0]);
            sub = subjects.save(sub);
            CurriculumEntry e = new CurriculumEntry();
            e.setLevel(l1);
            e.setSubject(sub);
            e.setCoefficient(new BigDecimal((String) s[2]));
            e.setTeachingUnitId(((TeachingUnit) s[1]).getId());
            curriculum.save(e);
            TeachingAssignment a = new TeachingAssignment();
            a.setSchoolClass(ge1);
            a.setSubject(sub);
            assignments.save(a);
        }
        for (String[] p : new String[][]{{"Aline", "NDAYISHIMIYE", "F"}, {"Eric", "HAKIZIMANA", "M"}, {"Divine", "IRAKOZE", "F"}}) {
            Student s = new Student();
            s.setFirstName(p[0]);
            s.setLastName(p[1]);
            s.setGender(p[2]);
            s = school.createStudent(s);
            school.enrol(s, ge1, EnrolmentType.NEW);
        }
        fee(year, l1, "Frais académiques — 1re tranche (février)", "450000", LocalDate.of(2027, 2, 28)).setProgrammeId(gestion.getId());
        fee(year, l1, "Frais académiques — 2e tranche (juin)", "450000", LocalDate.of(2027, 6, 30)).setProgrammeId(gestion.getId());
        fee(year, l1, "Frais académiques — 3e tranche (septembre)", "450000", LocalDate.of(2027, 9, 30)).setProgrammeId(gestion.getId());
        ReportSettings rs = new ReportSettings();
        rs.setShowRank(false);
        settings.save(rs);
    }

    private AcademicYear year(String name, LocalDate start, LocalDate end, PeriodType type) {
        AcademicYear y = new AcademicYear();
        y.setName(name);
        y.setStartsOn(start);
        y.setEndsOn(end);
        y.setCurrent(true);
        y = years.save(y);
        int count = type == PeriodType.TRIMESTER ? 3 : 2;
        long days = end.toEpochDay() - start.toEpochDay();
        for (int i = 0; i < count; i++) {
            AcademicPeriod p = new AcademicPeriod();
            p.setAcademicYear(y);
            p.setType(type);
            p.setPosition(i + 1);
            p.setName((type == PeriodType.TRIMESTER ? "Trimestre " : "Semestre ") + (i + 1));
            p.setStartsOn(start.plusDays(days * i / count));
            p.setEndsOn(i == count - 1 ? end : start.plusDays(days * (i + 1) / count - 1));
            periods.save(p);
        }
        return y;
    }

    private Cycle cycle(CycleType type, String name, int position) {
        Cycle c = new Cycle();
        c.setType(type);
        c.setName(name);
        c.setPosition(position);
        c.setPeriodType(type == CycleType.UNIVERSITY ? PeriodType.SEMESTER : PeriodType.TRIMESTER);
        return cycles.save(c);
    }

    private Level level(Cycle cycle, String name, int position, boolean last) {
        Level l = new Level();
        l.setCycle(cycle);
        l.setName(name);
        l.setPosition(position);
        l.setFinalLevel(last);
        return levels.save(l);
    }

    private Room room(Campus campus, String name, RoomType type, int capacity) {
        Room r = new Room();
        r.setCampus(campus);
        r.setName(name);
        r.setType(type);
        r.setCapacity(capacity);
        return rooms.save(r);
    }

    private SchoolClass klass(AcademicYear year, Level level, Campus campus, Room room, String name, int capacity) {
        SchoolClass c = new SchoolClass();
        c.setAcademicYear(year);
        c.setLevel(level);
        c.setCampus(campus);
        c.setRoom(room);
        c.setName(name);
        c.setCapacity(capacity);
        return classes.save(c);
    }

    private TeachingUnit unit(Level level, String code, String name, int credits) {
        TeachingUnit u = new TeachingUnit();
        u.setLevel(level);
        u.setSemester(1);
        u.setCode(code);
        u.setName(name);
        u.setCredits(credits);
        return units.save(u);
    }

    private FeeItem fee(AcademicYear year, Level level, String name, String amount, LocalDate due) {
        FeeItem f = new FeeItem();
        f.setAcademicYear(year);
        f.setLevel(level);
        f.setName(name);
        f.setAmount(new BigDecimal(amount));
        f.setDueOn(due);
        return fees.save(f);
    }
}
