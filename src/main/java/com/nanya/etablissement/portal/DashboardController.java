package com.nanya.etablissement.portal;

import com.nanya.etablissement.core.tenancy.TenantContext;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Figures for the establishment's home page, one query each, filtered by establishment explicitly. */
@Tag(name = "Tableau de bord")
@RestController
@RequestMapping("/api/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final JdbcTemplate jdbc;

    @GetMapping
    @PreAuthorize("hasAuthority('dashboard.view')")
    public Map<String, Object> dashboard() {
        return figures(TenantContext.require().id());
    }

    /** The same figures for any establishment, by id (the group view reads several). */
    public Map<String, Object> figures(UUID e) {
        Date today = Date.valueOf(LocalDate.now());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("activeStudents", count("select count(*) from students where establishment_id = ? and status = 'ACTIVE'", e));
        out.put("classes", count("select count(*) from school_classes c join academic_years y on y.id = c.academic_year_id where c.establishment_id = ? and y.is_current = true", e));
        out.put("staff", count("select count(*) from staff_profiles where establishment_id = ? and active = true", e));
        out.put("absentToday", count("select count(*) from attendance_records where establishment_id = ? and on_day = ? and status = 'ABSENT'", e, today));
        out.put("pendingAdmissions", count("select count(*) from admission_applications where establishment_id = ? and status in ('SUBMITTED','UNDER_REVIEW','TEST_SCHEDULED')", e));
        out.put("collectedToday", sum("select coalesce(sum(amount), 0) from payments where establishment_id = ? and paid_on = ?", e, today));
        out.put("outstanding", sum("select coalesce(sum(total - paid), 0) from invoices where establishment_id = ?", e));
        out.put("pendingSlips", count("select count(*) from bank_slips where establishment_id = ? and status = 'PENDING'", e));
        out.put("messagesSentToday", count("select count(*) from outbound_messages where establishment_id = ? and status = 'sent' and cast(sent_at as date) = ?", e, today));
        return out;
    }

    private long count(String sql, Object... args) {
        Long n = jdbc.queryForObject(sql, Long.class, args);
        return n == null ? 0 : n;
    }

    private BigDecimal sum(String sql, Object... args) {
        return jdbc.queryForObject(sql, BigDecimal.class, args);
    }
}
