package com.nanya.etablissement.finance;

import com.nanya.etablissement.core.identity.Grants;
import com.nanya.etablissement.core.identity.PermissionContributor;
import com.nanya.etablissement.core.identity.Role;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;

@Component
public class FinancePermissions implements PermissionContributor {
    public static final String FEES_MANAGE = "fees.manage";
    public static final String BILLING_VIEW = "billing.view";
    public static final String PAYMENTS_RECORD = "payments.record";
    public static final String BANK_RECONCILE = "bank.reconcile";
    public static final String FINANCE_REPORTS = "finance.reports";

    @Override
    public Map<String, String> permissions() {
        return Map.of(FEES_MANAGE, "Fixer les frais et facturer",
                BILLING_VIEW, "Voir factures, soldes et impayés",
                PAYMENTS_RECORD, "Encaisser et enregistrer les bordereaux",
                BANK_RECONCILE, "Importer les relevés et rapprocher",
                FINANCE_REPORTS, "Rapports financiers");
    }

    @Override
    public Map<Role, Set<String>> grants() {
        return Grants.of()
                .to(Role.DIRECTOR, FEES_MANAGE, BILLING_VIEW, FINANCE_REPORTS)
                .to(Role.ACCOUNTANT, FEES_MANAGE, BILLING_VIEW, PAYMENTS_RECORD, BANK_RECONCILE, FINANCE_REPORTS)
                .to(Role.CASHIER, BILLING_VIEW, PAYMENTS_RECORD)
                .to(Set.of(Role.SECRETARY, Role.STUDENT_AFFAIRS), BILLING_VIEW)
                .to(Grants.OVERSIGHT, BILLING_VIEW, FINANCE_REPORTS)
                .build();
    }
}
