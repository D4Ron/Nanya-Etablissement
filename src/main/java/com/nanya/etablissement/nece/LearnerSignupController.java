package com.nanya.etablissement.nece;

import com.nanya.etablissement.core.auth.AuthController;
import com.nanya.etablissement.core.common.BadRequestException;
import com.nanya.etablissement.core.identity.Account;
import com.nanya.etablissement.core.identity.AccountRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * A learner (or parent) creates a NECE account on their own: one account for the four
 * platforms. Families of a school use the SMS signup instead, which links their children.
 * To do before production: e-mail verification and rate limiting.
 */
@Tag(name = "Inscription des familles")
@RestController
@RequiredArgsConstructor
public class LearnerSignupController {

    private final AccountRepository accounts;
    private final PasswordEncoder encoder;
    private final TransactionTemplate transactions;
    private final AuthController auth;

    public record LearnerSignup(@NotBlank @Size(max = 120) String name, @NotBlank @Email String email,
                                @NotBlank @Size(min = 8, message = "8 caractères au moins") String password) {
    }

    @Operation(summary = "Créer un compte apprenant NECE (e-mail) ; renvoie un jeton de connexion")
    @PostMapping("/api/auth/signup/learner")
    public AuthController.LoginResponse signup(@Valid @RequestBody LearnerSignup r) {
        String email = r.email().trim().toLowerCase();
        transactions.executeWithoutResult(s -> {
            if (accounts.findByEmailIgnoreCase(email).isPresent()) {
                throw new BadRequestException("Un compte existe déjà avec cet e-mail : connectez-vous.");
            }
            Account a = new Account(r.name().trim(), email, null);
            a.setPasswordHash(encoder.encode(r.password()));
            accounts.save(a);
        });
        return auth.login(new AuthController.LoginRequest(email, r.password(), false));
    }
}
