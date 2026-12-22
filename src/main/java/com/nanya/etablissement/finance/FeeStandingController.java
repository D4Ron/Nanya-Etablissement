package com.nanya.etablissement.finance;

import com.nanya.etablissement.core.auth.AuthenticatedAccount;
import com.nanya.etablissement.core.common.BadRequestException;
import com.nanya.etablissement.core.org.ModuleKey;
import com.nanya.etablissement.core.tenancy.RequiresModule;
import com.nanya.etablissement.finance.FeeStanding.Level;
import com.nanya.etablissement.finance.FeeStanding.Standing;
import com.nanya.etablissement.finance.FinanceRepos.Waivers;
import com.nanya.etablissement.school.FamilyNotifier;
import com.nanya.etablissement.school.Repositories.Students;
import com.nanya.etablissement.school.SchoolService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

import static com.nanya.etablissement.core.common.Lookup.get;

/** Payment deadlines: each pupil's colour, the rules behind it, waivers and reminders to families. */
@Tag(name = "Échéances et situation des frais")
@RestController
@RequestMapping("/api/finance")
@RequiredArgsConstructor
@RequiresModule(ModuleKey.FINANCE)
public class FeeStandingController {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM");

    private final FeeStanding standing;
    private final Waivers waivers;
    private final Students students;
    private final FamilyNotifier families;
    private final BillingService billing;
    private final SchoolService school;

    public record Summary(int green, int yellow, int red, int blocked, FinanceSettingsDto settings, List<Standing> pupils) {
    }

    public record FinanceSettingsDto(int warningDays, int graceDays, boolean blockAccess) {
        static FinanceSettingsDto from(FinanceSettings s) {
            return new FinanceSettingsDto(s.getWarningDays(), s.getGraceDays(), s.isBlockAccess());
        }
    }

    public record SettingsRequest(@Min(0) @Max(90) int warningDays, @Min(0) @Max(120) int graceDays, boolean blockAccess) {
    }

    public record WaiverRequest(@NotNull LocalDate until, @NotBlank String reason) {
    }

    public record ReminderRequest(Set<Level> levels, boolean dryRun) {
    }

    public record ReminderResult(int pupils, int messages, boolean sent) {
    }

    @Operation(summary = "Situation de chaque élève facturé cette année : vert, jaune ou rouge")
    @GetMapping("/standing")
    @Transactional
    @PreAuthorize("hasAuthority('billing.view')")
    public Summary all(@RequestParam(required = false) Level level) {
        List<Standing> list = standing.all(LocalDate.now());
        int g = 0, y = 0, r = 0, b = 0;
        for (Standing s : list) {
            switch (s.level()) {
                case GREEN -> g++;
                case YELLOW -> y++;
                case RED -> r++;
            }
            if (!s.accessAllowed()) {
                b++;
            }
        }
        List<Standing> shown = level == null ? list : list.stream().filter(s -> s.level() == level).toList();
        return new Summary(g, y, r, b, FinanceSettingsDto.from(standing.settings()), shown);
    }

    @GetMapping("/students/{id}/standing")
    @Transactional
    @PreAuthorize("hasAuthority('billing.view')")
    public Standing one(@PathVariable UUID id) {
        return standing.of(get(students, id, "Élève"), LocalDate.now());
    }

    @GetMapping("/settings")
    @Transactional
    @PreAuthorize("hasAuthority('billing.view')")
    public FinanceSettingsDto settings() {
        return FinanceSettingsDto.from(standing.settings());
    }

    @Operation(summary = "Règles des échéances : jours d'alerte, délai de grâce, blocage de l'accès des élèves en rouge")
    @PutMapping("/settings")
    @Transactional
    @PreAuthorize("hasAuthority('fees.manage')")
    public FinanceSettingsDto saveSettings(@Valid @RequestBody SettingsRequest r) {
        FinanceSettings s = standing.settings();
        s.setWarningDays(r.warningDays());
        s.setGraceDays(r.graceDays());
        s.setBlockAccess(r.blockAccess());
        return FinanceSettingsDto.from(standing.save(s));
    }

    @Operation(summary = "Dérogation : l'élève en retard garde l'accès jusqu'à une date")
    @PostMapping("/students/{id}/waiver")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    @PreAuthorize("hasAuthority('fees.manage')")
    public Standing waive(@PathVariable UUID id, @Valid @RequestBody WaiverRequest r) {
        if (r.until().isBefore(LocalDate.now())) {
            throw new BadRequestException("La date de fin est déjà passée.");
        }
        if (r.until().isAfter(LocalDate.now().plusMonths(6))) {
            throw new BadRequestException("Une dérogation dure six mois au plus.");
        }
        var student = get(students, id, "Élève");
        FeeWaiver w = new FeeWaiver();
        w.setStudent(student);
        w.setUntilOn(r.until());
        w.setReason(r.reason().trim());
        w.setGrantedBy(AuthenticatedAccount.require().id());
        waivers.save(w);
        return standing.of(student, LocalDate.now());
    }

    @Operation(summary = "Mettre fin aux dérogations en cours de l'élève")
    @DeleteMapping("/students/{id}/waiver")
    @Transactional
    @PreAuthorize("hasAuthority('fees.manage')")
    public Standing endWaiver(@PathVariable UUID id) {
        var student = get(students, id, "Élève");
        LocalDate yesterday = LocalDate.now().minusDays(1);
        waivers.findByStudentIdAndUntilOnGreaterThanEqualOrderByUntilOnDesc(id, LocalDate.now()).forEach(w -> w.setUntilOn(yesterday));
        return standing.of(student, LocalDate.now());
    }

    @Operation(summary = "Rappel par SMS aux familles des élèves en jaune et/ou en rouge (dryRun : compter sans envoyer)")
    @PostMapping("/reminders")
    @Transactional
    @PreAuthorize("hasAuthority('fees.manage')")
    public ReminderResult remind(@RequestBody ReminderRequest r) {
        Set<Level> levels = r.levels() == null || r.levels().isEmpty() ? EnumSet.of(Level.YELLOW, Level.RED) : r.levels();
        levels.remove(Level.GREEN);
        List<Standing> targets = standing.all(LocalDate.now()).stream().filter(s -> levels.contains(s.level())).toList();
        if (r.dryRun()) {
            return new ReminderResult(targets.size(), 0, false);
        }
        String name = Objects.toString(school.establishment().getShortName(), school.establishment().getName());
        int messages = 0;
        for (Standing s : targets) {
            String text = s.level() == Level.RED
                    ? name + " : les frais de " + s.student() + " sont en retard (" + billing.format(s.overdue()) + " depuis le "
                    + DAY.format(s.overdueSince()) + "). Merci de régulariser à la caisse ou en ligne."
                    : name + " : rappel, " + billing.format(s.dueSoon()) + " à payer pour " + s.student() + " avant le "
                    + DAY.format(s.nextDue()) + ".";
            messages += families.notify(get(students, s.studentId(), "Élève"), text, "FEE_REMINDER");
        }
        return new ReminderResult(targets.size(), messages, true);
    }
}
