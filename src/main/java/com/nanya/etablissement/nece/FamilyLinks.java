package com.nanya.etablissement.nece;

import com.nanya.etablissement.core.auth.AuthenticatedAccount;
import com.nanya.etablissement.core.common.BadRequestException;
import com.nanya.etablissement.core.common.ForbiddenException;
import com.nanya.etablissement.core.common.NotFoundException;
import com.nanya.etablissement.core.identity.AccountRepository;
import com.nanya.etablissement.core.notify.Inbox;
import com.nanya.etablissement.learning.LearnerController;
import com.nanya.etablissement.learning.LearningRepos;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * NECE parent space. A parent asks to follow a learner (by the e-mail or phone of the
 * learner's account) and gets a code; the learner confirms with it. The parent then sees
 * the learner's progression on the four platforms and can buy subscriptions for them.
 */
@Tag(name = "NECE — espace parent")
@RestController
@RequestMapping("/api/family")
@RequiredArgsConstructor
@Transactional
public class FamilyLinks {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final NeceRepos.Links links;
    private final AccountRepository accounts;
    private final LearningRepos.Events events;
    private final Inbox inbox;

    public record LinkView(UUID learnerAccountId, String learnerName, boolean confirmed, String code) {
    }

    public boolean isParentOf(UUID parent, UUID learner) {
        return links.existsByParentAccountIdAndLearnerAccountIdAndConfirmedAtIsNotNull(parent, learner);
    }

    @Operation(summary = "Demander à suivre un apprenant (e-mail ou téléphone de son compte)")
    @PostMapping("/links")
    public LinkView request(@RequestParam String learner) {
        UUID me = AuthenticatedAccount.require().id();
        var account = accounts.findByEmailIgnoreCase(learner.trim()).or(() -> accounts.findByPhone(learner.trim()))
                .orElseThrow(() -> new NotFoundException("Aucun compte apprenant avec cet identifiant."));
        if (account.getId().equals(me)) {
            throw new BadRequestException("C'est votre propre compte.");
        }
        FamilyLink link = links.findByParentAccountIdAndLearnerAccountId(me, account.getId()).orElseGet(FamilyLink::new);
        link.setParentAccountId(me);
        link.setLearnerAccountId(account.getId());
        if (link.getConfirmedAt() == null) {
            link.setCode(String.format("%06d", RANDOM.nextInt(1_000_000)));
        }
        links.save(link);
        if (link.getConfirmedAt() == null) {
            String parent = accounts.findById(me).map(a -> a.getName()).orElse("Un parent");
            inbox.send(account.getId(), "FAMILY", parent + " demande à suivre votre progression",
                    "Si c'est bien votre parent ou tuteur, demandez-lui le code à 6 chiffres et saisissez-le dans « Ma famille ».", "/family");
        }
        return new LinkView(account.getId(), account.getName(), link.getConfirmedAt() != null, link.getCode());
    }

    @Operation(summary = "L'apprenant confirme avec le code que son parent lui donne")
    @PostMapping("/links/confirm")
    public Map<String, Object> confirm(@RequestParam String code) {
        UUID me = AuthenticatedAccount.require().id();
        FamilyLink link = links.findByLearnerAccountIdAndConfirmedAtIsNull(me).stream().filter(l -> code.trim().equals(l.getCode())).findFirst()
                .orElseThrow(() -> new BadRequestException("Code incorrect."));
        link.setConfirmedAt(Instant.now());
        link.setCode(null);
        return Map.of("confirmed", true);
    }

    @GetMapping("/links")
    public List<LinkView> mine() {
        return links.findByParentAccountId(AuthenticatedAccount.require().id()).stream().map(l -> new LinkView(l.getLearnerAccountId(),
                accounts.findById(l.getLearnerAccountId()).map(a -> a.getName()).orElse("?"), l.getConfirmedAt() != null, l.getCode())).toList();
    }

    @Operation(summary = "Progression d'un enfant sur les plateformes NECE")
    @GetMapping("/learners/{learner}/history")
    public List<LearnerController.HistoryLine> history(@PathVariable UUID learner) {
        if (!isParentOf(AuthenticatedAccount.require().id(), learner)) {
            throw new ForbiddenException("Cet apprenant n'est pas rattaché à votre compte.");
        }
        return events.findTop200ByAccountIdOrderByCreatedAtDesc(learner).stream()
                .map(e -> new LearnerController.HistoryLine(e.getCreatedAt(), e.getProduct(), e.getKind(), e.getLabel(), e.getScorePercent())).toList();
    }
}
