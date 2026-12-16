package com.nanya.etablissement.finance;

import com.nanya.etablissement.core.common.BadRequestException;
import com.nanya.etablissement.finance.FinanceRepos.Slips;
import com.nanya.etablissement.finance.FinanceRepos.StatementLines;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Families pay at the bank and bring the slip. A slip is only a claim until the same bank
 * reference and amount appear on the bank statement; then the payment is recorded.
 */
@Service
@RequiredArgsConstructor
public class BankReconciliation {

    private final StatementLines lines;
    private final Slips slips;
    private final BillingService billing;

    public record ImportResult(int added, int known, List<String> errors) {
    }

    public record MatchResult(int confirmed, int flagged) {
    }

    public static String key(String reference) {
        return reference == null ? "" : reference.toUpperCase().replaceAll("[^A-Z0-9]", "");
    }

    @Transactional
    public ImportResult importCsv(String bank, String csv) {
        csv = csv.replace("﻿", "");
        String[] rows = csv.trim().split("\\r?\\n|\\r");
        if (rows.length < 2) {
            throw new BadRequestException("Relevé vide.");
        }
        char delimiter = ';';
        int best = -1;
        for (char d : new char[]{';', '\t', ','}) {
            int n = rows[0].length() - rows[0].replace(String.valueOf(d), "").length();
            if (n > best) {
                best = n;
                delimiter = d;
            }
        }
        List<String> header = split(rows[0], delimiter).stream().map(h -> java.text.Normalizer.normalize(h, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").toLowerCase().replaceAll("[^a-z]+", "_").replaceAll("^_|_$", "")).toList();
        int date = column(header, "date", "date_operation", "date_valeur");
        int reference = column(header, "reference", "ref", "bordereau", "n_bordereau", "no_bordereau");
        int amount = column(header, "montant", "credit", "amount");
        int label = column(header, "libelle", "description", "motif");
        if (date < 0 || reference < 0 || amount < 0) {
            throw new BadRequestException("Le relevé doit avoir les colonnes « date », « référence » et « montant ».");
        }
        int added = 0;
        int known = 0;
        List<String> errors = new ArrayList<>();
        Map<String, Integer> seen = new HashMap<>();
        for (int n = 1; n < rows.length; n++) {
            if (rows[n].isBlank()) {
                continue;
            }
            List<String> cells = split(rows[n], delimiter);
            BigDecimal money = money(cell(cells, amount));
            LocalDate day = day(cell(cells, date));
            if (money == null || day == null) {
                errors.add("Ligne " + (n + 1) + " illisible");
                continue;
            }
            if (money.signum() <= 0) {
                continue;
            }
            String base = String.join("|", bank, day.toString(), cell(cells, reference), money.toPlainString(), label < 0 ? "" : cell(cells, label));
            int occurrence = seen.merge(base, 1, Integer::sum);
            String fingerprint = sha256(base + "|" + occurrence);
            if (lines.findByFingerprint(fingerprint).isPresent()) {
                known++;
                continue;
            }
            BankStatementLine line = new BankStatementLine();
            line.setBank(bank);
            line.setBookedOn(day);
            line.setReference(cell(cells, reference));
            line.setReferenceKey(key(cell(cells, reference)));
            line.setAmount(money);
            line.setDescription(label < 0 ? null : truncate(cell(cells, label)));
            line.setFingerprint(fingerprint);
            lines.save(line);
            added++;
        }
        return new ImportResult(added, known, errors);
    }

    @Transactional
    public MatchResult match() {
        int confirmed = 0;
        int flagged = 0;
        for (BankSlip slip : slips.findByStatusOrderByPaidOn(SlipStatus.PENDING)) {
            List<BankStatementLine> found = lines.findByBankAndReferenceKey(slip.getBank(), slip.getReferenceKey());
            List<BankStatementLine> free = found.stream().filter(l -> l.getPayment() == null).toList();
            Optional<BankStatementLine> line = free.stream().filter(l -> l.getAmount().compareTo(slip.getAmount()) == 0).findFirst();
            String issue = null;
            if (line.isPresent()) {
                try {
                    Payment p = pay(line.get(), slip.getInvoice(), slip.getPayerName());
                    slip.setStatus(SlipStatus.CONFIRMED);
                    slip.setPayment(p);
                    slip.setIssue(null);
                    confirmed++;
                    continue;
                } catch (BadRequestException e) {
                    issue = e.getMessage();
                }
            } else if (!free.isEmpty()) {
                issue = "Montant différent sur le relevé : " + billing.format(free.get(0).getAmount());
            } else if (!found.isEmpty()) {
                issue = "Versement déjà utilisé pour un autre paiement";
            } else if (lines.coversFrom(slip.getBank(), slip.getPaidOn())) {
                issue = "Introuvable sur le relevé de la banque";
            }
            slip.setIssue(issue);
            flagged += issue == null ? 0 : 1;
        }
        return new MatchResult(confirmed, flagged);
    }

    /** A deposit without a slip, assigned by hand to an invoice. */
    @Transactional
    public Payment assign(BankStatementLine line, Invoice invoice) {
        return pay(line, invoice, null);
    }

    private Payment pay(BankStatementLine line, Invoice invoice, String payer) {
        if (line.getPayment() != null) {
            throw new BadRequestException("Ce versement est déjà affecté.");
        }
        Payment p = billing.record(invoice, line.getAmount(), PaymentMethod.BANK_DEPOSIT, line.getReference(), payer, line.getBookedOn());
        line.setPayment(p);
        return p;
    }

    private static int column(List<String> header, String... names) {
        for (int i = 0; i < header.size(); i++) {
            if (Arrays.asList(names).contains(header.get(i))) {
                return i;
            }
        }
        return -1;
    }

    private static List<String> split(String row, char delimiter) {
        List<String> cells = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        boolean quoted = false;
        for (char c : row.toCharArray()) {
            if (c == '"') {
                quoted = !quoted;
            } else if (c == delimiter && !quoted) {
                cells.add(cur.toString().trim());
                cur.setLength(0);
            } else {
                cur.append(c);
            }
        }
        cells.add(cur.toString().trim());
        return cells;
    }

    private static String cell(List<String> cells, int i) {
        return i >= 0 && i < cells.size() ? cells.get(i) : "";
    }

    /** "300.000" and "300,000" are thousands; "300 000,50" has decimals. */
    static BigDecimal money(String value) {
        String v = value.replaceAll("[^\\d,.\\-]", "").replaceAll("[.,](?=\\d{3}(?:\\D|$))", "").replace(',', '.');
        try {
            return v.isEmpty() ? null : new BigDecimal(v);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    static LocalDate day(String value) {
        for (String pattern : new String[]{"dd/MM/yyyy", "yyyy-MM-dd", "dd-MM-yyyy", "dd.MM.yyyy"}) {
            try {
                return LocalDate.parse(value.trim(), DateTimeFormatter.ofPattern(pattern));
            } catch (Exception ignored) {
                // next format
            }
        }
        return null;
    }

    private static String truncate(String s) {
        return s.length() > 250 ? s.substring(0, 250) : s;
    }

    private static String sha256(String s) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
