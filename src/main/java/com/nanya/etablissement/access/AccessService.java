package com.nanya.etablissement.access;

import com.nanya.etablissement.access.AccessEvent.Decision;
import com.nanya.etablissement.access.AccessRepos.Badges;
import com.nanya.etablissement.access.AccessRepos.Events;
import com.nanya.etablissement.core.org.ModuleKey;
import com.nanya.etablissement.core.tenancy.TenantContext;
import com.nanya.etablissement.finance.FeeStanding;
import com.nanya.etablissement.school.Enrolment;
import com.nanya.etablissement.school.EnrolmentStatus;
import com.nanya.etablissement.school.Repositories.Enrolments;
import com.nanya.etablissement.school.Repositories.Years;
import com.nanya.etablissement.school.Student;
import com.nanya.etablissement.school.StudentStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * Decides whether a badge opens the door. Used by staff at a desk and by scanners at the gates.
 *
 * Refused: unknown or deactivated badge, pupil not enrolled this year, and, only when the
 * establishment chose to block access, fees in the red without a running waiver. The answer never
 * carries amounts: whoever stands at the gate sees a colour and a sentence, not the family's debts.
 */
@Service
@RequiredArgsConstructor
public class AccessService {

    /** No 0/O, 1/I/L: a code read aloud or typed by hand stays unambiguous. */
    private static final String ALPHABET = "23456789ABCDEFGHJKMNPQRSTUVWXYZ";
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final Badges badges;
    private final Events events;
    private final Enrolments enrolments;
    private final Years years;
    private final FeeStanding standing;

    /**
     * @param level   GREEN, YELLOW or RED when the fees were checked; null otherwise
     * @param title   one line for a screen at the gate ("Accès autorisé")
     * @param message the reason or reminder, without amounts
     */
    public record ScanResult(Decision decision, boolean open, String level, String title, String message, String student,
                             String matricule, String className, Instant at) {
    }

    /** "NY" + 20 random characters: about 100 bits, impossible to guess. */
    public static String newCode() {
        StringBuilder sb = new StringBuilder("NY");
        for (int i = 0; i < 20; i++) {
            sb.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        return sb.toString();
    }

    /** Scanners and people add spaces, dashes or lower case: keep letters and digits, upper case. */
    public static String normalize(String code) {
        return code == null ? "" : code.replaceAll("[^A-Za-z0-9]", "").toUpperCase(Locale.ROOT);
    }

    public static String sha256(String text) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Current-year class of an active pupil, if any. */
    public Optional<Enrolment> currentEnrolment(Student s) {
        return years.findFirstByCurrentTrue().flatMap(y -> enrolments.findByStudentIdAndAcademicYearId(s.getId(), y.getId()))
                .filter(e -> e.getStatus() == EnrolmentStatus.ACTIVE);
    }

    @Transactional
    public ScanResult scan(String rawCode, AccessDevice device, UUID scannedBy) {
        String code = normalize(rawCode);
        AccessEvent event = new AccessEvent();
        event.setScannedAt(Instant.now());
        event.setCode(code.length() > 64 ? code.substring(0, 64) : code);
        event.setDevice(device);
        event.setScannedBy(scannedBy);

        Badge badge = code.isEmpty() ? null : badges.findByCode(code).orElse(null);
        ScanResult result;
        if (badge == null) {
            result = denied("Badge inconnu", "Ce badge n'appartient pas à l'établissement.", null, null);
        } else {
            event.setBadge(badge);
            Student s = badge.getStudent();
            event.setStudentId(s.getId());
            Optional<Enrolment> enrolment = s.getStatus() == StudentStatus.ACTIVE ? currentEnrolment(s) : Optional.empty();
            String className = enrolment.map(e -> e.getSchoolClass().getName()).orElse(null);
            if (!badge.isActive()) {
                result = denied("Badge désactivé", "Badge déclaré perdu ou remplacé" + (badge.getRevokeReason() == null ? "" : " (" + badge.getRevokeReason() + ")")
                        + ". Passer au secrétariat.", s, className);
            } else if (s.getStatus() == StudentStatus.SUSPENDED) {
                result = denied("Élève suspendu", "Accès suspendu par la direction.", s, className);
            } else if (enrolment.isEmpty()) {
                result = denied("Pas inscrit cette année", "Aucune inscription en cours. Passer au secrétariat.", s, className);
            } else if (!TenantContext.require().has(ModuleKey.FINANCE)) {
                result = new ScanResult(Decision.ALLOWED, true, null, "Accès autorisé", "Bienvenue.", s.fullName(), s.getMatricule(), className, Instant.now());
            } else {
                FeeStanding.Standing f = standing.of(s, LocalDate.now());
                event.setStanding(f.level().name());
                result = switch (f.level()) {
                    case GREEN -> new ScanResult(Decision.ALLOWED, true, "GREEN", "Accès autorisé", "Frais à jour.", s.fullName(), s.getMatricule(), className, Instant.now());
                    case YELLOW -> new ScanResult(Decision.ALLOWED, true, "YELLOW", "Accès autorisé",
                            "Échéance proche (" + DAY.format(f.nextDue()) + ") : la famille est invitée à payer.", s.fullName(), s.getMatricule(), className, Instant.now());
                    case RED -> f.accessAllowed()
                            ? new ScanResult(Decision.ALLOWED, true, "RED", "Accès autorisé",
                            f.waiverUntil() != null ? "Retard de paiement, dérogation jusqu'au " + DAY.format(f.waiverUntil()) + "."
                                    : "Retard de paiement : orienter la famille vers la comptabilité.", s.fullName(), s.getMatricule(), className, Instant.now())
                            : new ScanResult(Decision.DENIED, false, "RED", "Accès refusé",
                            "Frais de scolarité en retard. Passer à la comptabilité.", s.fullName(), s.getMatricule(), className, Instant.now());
                };
            }
        }
        event.setDecision(result.decision());
        event.setMessage(result.message().length() > 255 ? result.message().substring(0, 255) : result.message());
        events.save(event);
        if (device != null) {
            device.setLastSeenAt(Instant.now());
        }
        return result;
    }

    private static ScanResult denied(String title, String message, Student s, String className) {
        return new ScanResult(Decision.DENIED, false, null, title, message, s == null ? null : s.fullName(),
                s == null ? null : s.getMatricule(), className, Instant.now());
    }
}
