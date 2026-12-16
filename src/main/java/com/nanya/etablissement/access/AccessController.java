package com.nanya.etablissement.access;

import com.nanya.etablissement.access.AccessRepos.Badges;
import com.nanya.etablissement.access.AccessRepos.Devices;
import com.nanya.etablissement.access.AccessRepos.Events;
import com.nanya.etablissement.access.AccessService.ScanResult;
import com.nanya.etablissement.core.auth.AuthenticatedAccount;
import com.nanya.etablissement.core.common.BadRequestException;
import com.nanya.etablissement.core.common.NotFoundException;
import com.nanya.etablissement.core.org.ModuleKey;
import com.nanya.etablissement.core.tenancy.RequiresModule;
import com.nanya.etablissement.core.tenancy.TenantContext;
import com.nanya.etablissement.school.*;
import com.nanya.etablissement.school.Repositories.Enrolments;
import com.nanya.etablissement.school.Repositories.Students;
import com.nanya.etablissement.school.Repositories.Years;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;

import static com.nanya.etablissement.core.common.Lookup.get;

/** Badges, scanners and the entrance log. Works only where the "Badges et contrôle d'accès" module is on. */
@Tag(name = "Badges et contrôle d'accès")
@RestController
@RequestMapping("/api/access")
@RequiredArgsConstructor
@RequiresModule(ModuleKey.ACCESS)
public class AccessController {

    private static final String KEY_ALPHABET = "abcdefghijkmnpqrstuvwxyzABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final AccessService access;
    private final Badges badges;
    private final Devices devices;
    private final Events events;
    private final Students students;
    private final Enrolments enrolments;
    private final Years years;
    private final SchoolService school;

    public record ScanRequest(@NotBlank String code) {
    }

    public record BadgeRow(UUID studentId, String student, String matricule, String className, UUID badgeId, String code,
                           LocalDate issuedOn) {
    }

    public record BadgeDto(UUID id, UUID studentId, String student, String code, boolean active, LocalDate issuedOn, Instant revokedAt,
                           String revokeReason) {
        static BadgeDto from(Badge b) {
            return new BadgeDto(b.getId(), b.getStudent().getId(), b.getStudent().fullName(), b.getCode(), b.isActive(), b.getIssuedOn(),
                    b.getRevokedAt(), b.getRevokeReason());
        }
    }

    public record DeviceRequest(@NotBlank String name, String location) {
    }

    public record DeviceDto(UUID id, String name, String location, boolean active, Instant lastSeenAt) {
        static DeviceDto from(AccessDevice d) {
            return new DeviceDto(d.getId(), d.getName(), d.getLocation(), d.isActive(), d.getLastSeenAt());
        }
    }

    /** The key is shown once: it is stored hashed. */
    public record NewDevice(DeviceDto device, String key) {
    }

    public record EventDto(Instant at, String decision, String standing, String message, String student, String where) {
    }

    // ---- scanning at a desk (USB / Bluetooth scanner acting as a keyboard, or the phone camera)

    @Operation(summary = "Scanner un badge à l'accueil")
    @PostMapping("/scan")
    @PreAuthorize("hasAuthority('access.scan')")
    public ScanResult scan(@Valid @RequestBody ScanRequest r) {
        return access.scan(r.code(), null, AuthenticatedAccount.require().id());
    }

    // ---- badges

    @Operation(summary = "Élèves d'une classe et leur badge actif (sans classe : tous les badges actifs)")
    @GetMapping("/badges")
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('access.manage')")
    public List<BadgeRow> list(@RequestParam(required = false) UUID classId) {
        if (classId == null) {
            return badges.findByActiveTrue().stream().map(b -> row(b.getStudent(), null, b))
                    .sorted(Comparator.comparing(BadgeRow::student)).toList();
        }
        return enrolments.findBySchoolClassIdAndStatusOrderByStudentLastNameAscStudentFirstNameAsc(classId, EnrolmentStatus.ACTIVE).stream()
                .map(e -> row(e.getStudent(), e.getSchoolClass().getName(), badges.findFirstByStudentIdAndActiveTrue(e.getStudent().getId()).orElse(null)))
                .toList();
    }

    @GetMapping("/students/{id}/badges")
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('access.manage')")
    public List<BadgeDto> studentBadges(@PathVariable UUID id) {
        return badges.findByStudentIdOrderByIssuedOnDesc(id).stream().map(BadgeDto::from).toList();
    }

    @Operation(summary = "Délivrer un badge (remplace et désactive le précédent)")
    @PostMapping("/students/{id}/badge")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    @PreAuthorize("hasAuthority('access.manage')")
    public BadgeDto issue(@PathVariable UUID id) {
        return BadgeDto.from(issueFor(get(students, id, "Élève"), "Remplacé par un nouveau badge"));
    }

    @Operation(summary = "Délivrer un badge à chaque élève de la classe qui n'en a pas")
    @PostMapping("/classes/{classId}/badges")
    @Transactional
    @PreAuthorize("hasAuthority('access.manage')")
    public Map<String, Integer> issueClass(@PathVariable UUID classId) {
        int issued = 0;
        for (Enrolment e : enrolments.findBySchoolClassIdAndStatusOrderByStudentLastNameAscStudentFirstNameAsc(classId, EnrolmentStatus.ACTIVE)) {
            if (badges.findFirstByStudentIdAndActiveTrue(e.getStudent().getId()).isEmpty()) {
                issueFor(e.getStudent(), null);
                issued++;
            }
        }
        return Map.of("issued", issued);
    }

    @Operation(summary = "Désactiver un badge (perdu, volé, élève parti)")
    @DeleteMapping("/badges/{id}")
    @Transactional
    @PreAuthorize("hasAuthority('access.manage')")
    public BadgeDto revoke(@PathVariable UUID id, @RequestParam(required = false) String reason) {
        Badge b = get(badges, id, "Badge");
        b.setActive(false);
        b.setRevokedAt(Instant.now());
        b.setRevokeReason(reason == null || reason.isBlank() ? "Désactivé" : reason.trim());
        return BadgeDto.from(b);
    }

    @Operation(summary = "Cartes à imprimer (PDF A4, dix par page) : une classe ou un élève")
    @GetMapping(value = "/cards", produces = MediaType.APPLICATION_PDF_VALUE)
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('access.manage')")
    public ResponseEntity<byte[]> cards(@RequestParam(required = false) UUID classId, @RequestParam(required = false) UUID studentId) {
        if (classId == null && studentId == null) {
            throw new BadRequestException("Choisissez une classe ou un élève.");
        }
        String est = Objects.toString(school.establishment().getShortName(), school.establishment().getName());
        String year = years.findFirstByCurrentTrue().map(AcademicYear::getName).orElse(null);
        List<BadgeRow> rows = studentId != null
                ? badges.findFirstByStudentIdAndActiveTrue(studentId).map(b -> List.of(row(b.getStudent(), null, b))).orElse(List.of())
                : list(classId).stream().filter(r -> r.code() != null).toList();
        List<BadgeCards.Card> cards = rows.stream().map(r -> new BadgeCards.Card(est, r.student(), r.matricule(),
                r.className() != null ? r.className() : students.findById(r.studentId()).flatMap(access::currentEnrolment)
                        .map(e -> e.getSchoolClass().getName()).orElse(null), year, r.code())).toList();
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"badges.pdf\"")
                .contentType(MediaType.APPLICATION_PDF).body(BadgeCards.pdf(cards));
    }

    // ---- scanners

    @GetMapping("/devices")
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('access.manage')")
    public List<DeviceDto> devices() {
        return devices.findAllByOrderByName().stream().map(DeviceDto::from).toList();
    }

    @Operation(summary = "Ajouter un scanner : renvoie sa clé, affichée une seule fois")
    @PostMapping("/devices")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    @PreAuthorize("hasAuthority('access.manage')")
    public NewDevice addDevice(@Valid @RequestBody DeviceRequest r) {
        StringBuilder secret = new StringBuilder();
        for (int i = 0; i < 32; i++) {
            secret.append(KEY_ALPHABET.charAt(RANDOM.nextInt(KEY_ALPHABET.length())));
        }
        // The establishment's address is part of the key: a scanner needs nothing else to call the server.
        String key = TenantContext.require().slug() + "." + secret;
        AccessDevice d = new AccessDevice();
        d.setName(r.name().trim());
        d.setLocation(r.location());
        d.setKeyHash(AccessService.sha256(key));
        return new NewDevice(DeviceDto.from(devices.save(d)), key);
    }

    @Operation(summary = "Retirer un scanner (sa clé ne marche plus)")
    @DeleteMapping("/devices/{id}")
    @Transactional
    @PreAuthorize("hasAuthority('access.manage')")
    public DeviceDto removeDevice(@PathVariable UUID id) {
        AccessDevice d = get(devices, id, "Scanner");
        d.setActive(false);
        return DeviceDto.from(d);
    }

    // ---- log

    @Operation(summary = "Derniers passages")
    @GetMapping("/events")
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('access.view')")
    public List<EventDto> events(@RequestParam(defaultValue = "100") int limit) {
        Map<UUID, String> names = new HashMap<>();
        return events.findAllByOrderByScannedAtDesc(PageRequest.of(0, Math.min(Math.max(limit, 1), 500))).stream()
                .map(e -> new EventDto(e.getScannedAt(), e.getDecision().name(), e.getStanding(), e.getMessage(),
                        e.getStudentId() == null ? null : names.computeIfAbsent(e.getStudentId(),
                                sid -> students.findById(sid).map(Student::fullName).orElse(null)),
                        e.getDevice() != null ? e.getDevice().getName() : "Accueil")).toList();
    }

    private Badge issueFor(Student s, String replacedReason) {
        badges.findFirstByStudentIdAndActiveTrue(s.getId()).ifPresent(old -> {
            old.setActive(false);
            old.setRevokedAt(Instant.now());
            old.setRevokeReason(replacedReason == null ? "Remplacé" : replacedReason);
        });
        badges.flush();
        Badge b = new Badge();
        b.setStudent(s);
        b.setCode(AccessService.newCode());
        b.setIssuedOn(LocalDate.now());
        return badges.save(b);
    }

    private static BadgeRow row(Student s, String className, Badge b) {
        return new BadgeRow(s.getId(), s.fullName(), s.getMatricule(), className, b == null ? null : b.getId(),
                b == null ? null : b.getCode(), b == null ? null : b.getIssuedOn());
    }
}
