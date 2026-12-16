package com.nanya.etablissement.core.certification;

import com.lowagie.text.Element;
import com.nanya.etablissement.core.auth.AuthenticatedAccount;
import com.nanya.etablissement.core.common.ForbiddenException;
import com.nanya.etablissement.core.common.NotFoundException;
import com.nanya.etablissement.core.pdf.Pdf;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.Year;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Issues certificates, lists the learner's, prints them, and lets anyone verify one. */
@Tag(name = "Certificats")
@RestController
@RequiredArgsConstructor
@Service
public class Certificates {

    public interface Repo extends JpaRepository<Certificate, UUID> {
        Optional<Certificate> findByVerificationCode(String code);

        List<Certificate> findByAccountIdOrderByIssuedAtDesc(UUID accountId);

        Optional<Certificate> findByAccountIdAndRefId(UUID accountId, UUID refId);

        Optional<Certificate> findByNumber(String number);

        List<Certificate> findByPartnerIdAndCoSignedAtIsNull(UUID partnerId);

        long count();
    }

    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final Repo certificates;
    @Value("${nanya.public-url:https://nanya.app}")
    private String publicUrl;

    public record Verification(boolean valid, String number, String holderName, String title, Instant issuedAt, Double scorePercent,
                               String partnerName, boolean coSigned, boolean revoked) {
        static Verification from(Certificate c) {
            return new Verification(c.getRevokedAt() == null, c.getNumber(), c.getHolderName(), c.getTitle(), c.getIssuedAt(), c.getScorePercent(),
                    c.getPartnerName(), c.getCoSignedAt() != null, c.getRevokedAt() != null);
        }
    }

    /** One certificate per learner and thing achieved (refId): issuing twice returns the first. */
    @Transactional
    public Certificate issue(UUID accountId, String holderName, String title, String product, UUID refId, Double score, UUID partnerId,
                             String partnerName) {
        return certificates.findByAccountIdAndRefId(accountId, refId).orElseGet(() -> {
            Certificate c = new Certificate();
            c.setAccountId(accountId);
            c.setHolderName(holderName);
            c.setTitle(title);
            c.setProduct(product);
            c.setRefId(refId);
            c.setScorePercent(score);
            c.setPartnerId(partnerId);
            c.setPartnerName(partnerName);
            c.setIssuedAt(Instant.now());
            c.setNumber("NECE-" + Year.now() + "-" + code(6));
            c.setVerificationCode(code(10));
            return certificates.save(c);
        });
    }

    @GetMapping("/api/certificates")
    public List<Verification> mine() {
        return certificates.findByAccountIdOrderByIssuedAtDesc(AuthenticatedAccount.require().id()).stream().map(Verification::from).toList();
    }

    @Operation(summary = "Vérification publique d'un certificat (code imprimé sur le certificat)")
    @GetMapping("/api/public/certificates/{code}")
    public Verification verify(@PathVariable String code) {
        return certificates.findByVerificationCode(code.trim().toUpperCase()).map(Verification::from)
                .orElseThrow(() -> new NotFoundException("Aucun certificat ne porte ce code."));
    }

    @GetMapping(value = "/api/certificates/{number}/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> pdf(@PathVariable String number) {
        Certificate c = certificates.findByNumber(number)
                .orElseThrow(() -> new NotFoundException("Certificat introuvable"));
        if (!c.getAccountId().equals(AuthenticatedAccount.require().id())) {
            throw new ForbiddenException("Ce certificat n'est pas le vôtre.");
        }
        byte[] bytes = Pdf.a4(pdf -> {
            pdf.space().space();
            pdf.text("NANYA — Écosystème d'apprentissage", 11, true, Element.ALIGN_CENTER);
            pdf.title("Certificat");
            pdf.text("décerné à", 10, false, Element.ALIGN_CENTER);
            pdf.text(c.getHolderName(), 18, true, Element.ALIGN_CENTER);
            pdf.text("pour : " + c.getTitle(), 12, false, Element.ALIGN_CENTER);
            if (c.getScorePercent() != null) {
                pdf.text("Résultat : " + Math.round(c.getScorePercent()) + " %", 10, false, Element.ALIGN_CENTER);
            }
            pdf.text("Délivré le " + c.getIssuedAt().atZone(ZoneOffset.UTC).toLocalDate(), 10, false, Element.ALIGN_CENTER);
            if (c.getPartnerName() != null) {
                pdf.text("En partenariat avec " + c.getPartnerName() + (c.getCoSignedAt() != null ? " — cosigné par " + c.getPartnerSignatory() : " — cosignature en attente"),
                        10, false, Element.ALIGN_CENTER);
            }
            pdf.space();
            pdf.muted("N° " + c.getNumber() + " · Vérifier : " + publicUrl + "/verifier/" + c.getVerificationCode() + " (code " + c.getVerificationCode() + ")");
        });
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"certificat.pdf\"")
                .contentType(MediaType.APPLICATION_PDF).body(bytes);
    }

    public List<Certificate> awaitingCoSignature(UUID partnerId) {
        return certificates.findByPartnerIdAndCoSignedAtIsNull(partnerId);
    }

    /** The partner university co-signs one of its programmes' certificates. */
    @Transactional
    public Certificate coSign(String number, UUID partnerId, String signatory) {
        Certificate c = certificates.findByNumber(number).filter(x -> partnerId.equals(x.getPartnerId()))
                .orElseThrow(() -> new NotFoundException("Certificat introuvable pour ce partenaire."));
        if (c.getCoSignedAt() == null) {
            c.setCoSignedAt(Instant.now());
            c.setPartnerSignatory(signatory);
        }
        return c;
    }

    private static String code(int n) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < n; i++) {
            sb.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        return sb.toString();
    }
}
