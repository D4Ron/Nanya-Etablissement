package com.nanya.etablissement.core.geo;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.text.NumberFormat;
import java.util.Locale;

/** A country the group operates in: its currency, phone prefix and time zone (TG, BI...). */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "countries")
public class Country {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** ISO 3166-1 alpha-2. */
    @Column(nullable = false, unique = true, length = 2)
    private String code;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false, length = 3)
    private String currencyCode;

    @Column(nullable = false, length = 8)
    private String currencySymbol;

    private int currencyDecimals;

    @Column(nullable = false, length = 6)
    private String phonePrefix;

    @Column(nullable = false)
    private String timezone;

    public Country(String code, String name, String currencyCode, String currencySymbol, String phonePrefix, String timezone) {
        this.code = code;
        this.name = name;
        this.currencyCode = currencyCode;
        this.currencySymbol = currencySymbol;
        this.phonePrefix = phonePrefix;
        this.timezone = timezone;
    }

    /** 150000 → "150 000 FCFA". */
    public String formatMoney(double amount) {
        NumberFormat format = NumberFormat.getNumberInstance(Locale.FRANCE);
        format.setMinimumFractionDigits(currencyDecimals);
        format.setMaximumFractionDigits(currencyDecimals);
        return format.format(amount).replace(' ', ' ').replace(' ', ' ') + " " + currencySymbol;
    }
}
