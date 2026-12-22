package com.nanya.etablissement.core.auth;

import com.nanya.etablissement.core.common.BadRequestException;
import com.nanya.etablissement.core.common.Phone;
import com.nanya.etablissement.core.geo.Country;
import com.nanya.etablissement.core.geo.CountryRepository;
import com.nanya.etablissement.core.identity.Account;
import com.nanya.etablissement.core.identity.AccountRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final AccountRepository accounts;
    private final CountryRepository countries;
    private final PasswordEncoder encoder;
    private final LoginThrottle throttle;

    /** Sign-in with an e-mail address or a phone number, typed the way people type it. */
    @Transactional
    public Account login(String identifier, String password) {
        if (throttle.blocked(identifier)) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Trop d'essais. Réessayez dans 15 minutes.");
        }
        Optional<Account> found = find(identifier).filter(Account::isEnabled);
        if (found.isEmpty() || !encoder.matches(password, found.get().getPasswordHash())) {
            throttle.failed(identifier);
            throw new BadCredentialsException("bad credentials");
        }
        throttle.succeeded(identifier);
        Account account = found.get();
        account.setLastLoginAt(Instant.now());
        return account;
    }

    public Optional<Account> find(String identifier) {
        String login = identifier == null ? "" : identifier.trim();
        if (login.contains("@")) {
            return accounts.findByEmailIgnoreCase(login);
        }
        String plain = login.replaceAll("\\D", "");
        if (login.startsWith("+") || plain.startsWith("00")) {
            return accounts.findByPhone(Phone.normalize(login, null));
        }
        // A local number: try each country we work in.
        for (Country country : countries.findAll()) {
            Optional<Account> account = accounts.findByPhone(Phone.normalize(login, country.getPhonePrefix()));
            if (account.isPresent()) {
                return account;
            }
        }
        return Optional.empty();
    }

    @Transactional
    public Account changePassword(AuthenticatedAccount caller, String current, String next) {
        Account account = accounts.findById(caller.id()).orElseThrow();
        if (!encoder.matches(current, account.getPasswordHash())) {
            throw new BadRequestException("Mot de passe actuel incorrect.");
        }
        if (encoder.matches(next, account.getPasswordHash())) {
            throw new BadRequestException("Le nouveau mot de passe doit être différent de l'ancien.");
        }
        account.setPasswordHash(encoder.encode(next));
        account.setMustChangePassword(false);
        return account;
    }
}
