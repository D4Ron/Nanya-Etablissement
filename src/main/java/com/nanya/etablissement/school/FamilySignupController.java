package com.nanya.etablissement.school;

import com.nanya.etablissement.core.auth.AuthController;
import com.nanya.etablissement.core.common.BadRequestException;
import com.nanya.etablissement.core.common.Phone;
import com.nanya.etablissement.core.geo.CountryRepository;
import com.nanya.etablissement.core.identity.*;
import com.nanya.etablissement.core.notify.Notifier;
import com.nanya.etablissement.core.tenancy.TenantContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.annotation.*;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Families create their own account with the phone number the school has on file:
 * they receive a code by SMS, choose a password, and see their children in every
 * establishment that has that number. Unknown numbers get the same answer (no leak).
 */
@Tag(name = "Inscription des familles")
@RestController
@RequestMapping("/api/auth/signup")
@RequiredArgsConstructor
public class FamilySignupController {

    public interface Codes extends JpaRepository<SignupCode, UUID> {
        Optional<SignupCode> findFirstByPhoneAndUsedAtIsNullOrderByCreatedAtDesc(String phone);

        long countByPhoneAndCreatedAtAfter(String phone, Instant since);
    }

    private static final SecureRandom RANDOM = new SecureRandom();

    private final Codes codes;
    private final Repositories.Guardians guardians;
    private final AccountRepository accounts;
    private final MembershipRepository memberships;
    private final com.nanya.etablissement.core.org.EstablishmentRepository establishments;
    private final CountryRepository countries;
    private final Notifier notifier;
    private final PasswordEncoder encoder;
    private final TransactionTemplate transactions;
    private final AuthController auth;

    public record CodeRequest(@NotBlank String phone, String countryCode) {
    }

    public record VerifyRequest(@NotBlank String phone, String countryCode, @NotBlank String code, @NotBlank String name,
                                @NotBlank @Size(min = 8) String password) {
    }

    @Operation(summary = "Recevoir un code par SMS (numéro connu de l'école)")
    @PostMapping("/code")
    public java.util.Map<String, String> code(@Valid @RequestBody CodeRequest request) {
        String phone = normalize(request.phone(), request.countryCode());
        boolean known = !TenantContext.asRoot(() -> transactions.execute(t -> guardians.findByPhone(phone))).isEmpty();
        transactions.executeWithoutResult(s -> {
            if (codes.countByPhoneAndCreatedAtAfter(phone, Instant.now().minus(Duration.ofHours(1))) >= 3) {
                return;
            }
            if (!known || accounts.findByPhone(phone).isPresent()) {
                return;
            }
            String code = String.format("%06d", RANDOM.nextInt(1_000_000));
            SignupCode c = new SignupCode();
            c.setPhone(phone);
            c.setCodeHash(encoder.encode(code));
            c.setExpiresAt(Instant.now().plus(Duration.ofMinutes(15)));
            codes.save(c);
            notifier.sms(null, phone, "Nanya : votre code de création de compte est " + code + ". Il expire dans 15 minutes.", "signup");
        });
        return java.util.Map.of("message", "Si ce numéro est connu d'un établissement, un code vient d'être envoyé par SMS.");
    }

    @Operation(summary = "Créer le compte avec le code reçu ; renvoie directement un jeton de connexion")
    @PostMapping("/verify")
    public AuthController.LoginResponse verify(@Valid @RequestBody VerifyRequest request) {
        String phone = normalize(request.phone(), request.countryCode());
        transactions.executeWithoutResult(s -> {
            SignupCode c = codes.findFirstByPhoneAndUsedAtIsNullOrderByCreatedAtDesc(phone)
                    .filter(x -> x.getExpiresAt().isAfter(Instant.now()) && x.getAttempts() < 5)
                    .orElseThrow(() -> new BadRequestException("Code expiré ou inconnu. Demandez-en un nouveau."));
            c.setAttempts(c.getAttempts() + 1);
            if (!encoder.matches(request.code().trim(), c.getCodeHash())) {
                codes.saveAndFlush(c);
                throw new BadRequestException("Code incorrect.");
            }
            if (accounts.findByPhone(phone).isPresent()) {
                throw new BadRequestException("Un compte existe déjà pour ce numéro : connectez-vous.");
            }
            c.setUsedAt(Instant.now());
            Account account = new Account(request.name().trim(), null, phone);
            account.setPasswordHash(encoder.encode(request.password()));
            accounts.save(account);
        });
        // Link the guardian files of every establishment, each in its own establishment.
        Account account = accounts.findByPhone(phone).orElseThrow();
        List<Guardian> found = TenantContext.asRoot(() -> transactions.execute(t -> guardians.findByPhone(phone)));
        for (Guardian g : found) {
            TenantContext.asRoot(() -> transactions.execute(t -> {
                Guardian fresh = guardians.findById(g.getId()).orElseThrow();
                fresh.setAccount(account);
                var e = establishments.findById(fresh.getEstablishmentId()).orElseThrow();
                memberships.findByAccountIdAndEstablishmentIdAndRole(account.getId(), e.getId(), Role.PARENT)
                        .orElseGet(() -> memberships.save(new Membership(account, e, Role.PARENT)));
                return null;
            }));
        }
        return auth.login(new AuthController.LoginRequest(phone, request.password(), true));
    }

    private String normalize(String raw, String countryCode) {
        String prefix = countries.findByCode(countryCode == null ? "TG" : countryCode.toUpperCase()).map(c -> c.getPhonePrefix()).orElse("+228");
        String phone = Phone.normalize(raw, prefix);
        if (phone == null || !Phone.isPlausible(phone)) {
            throw new BadRequestException("Numéro de téléphone invalide.");
        }
        return phone;
    }
}
