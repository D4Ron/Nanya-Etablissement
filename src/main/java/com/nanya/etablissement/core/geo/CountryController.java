package com.nanya.etablissement.core.geo;

import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Pays")
@RestController
@RequestMapping("/api/countries")
@RequiredArgsConstructor
public class CountryController {

    private final CountryRepository countries;

    public record CountryDto(String code, String name, String currencyCode, String currencySymbol, String phonePrefix, String timezone) {
        static CountryDto from(Country c) {
            return new CountryDto(c.getCode(), c.getName(), c.getCurrencyCode(), c.getCurrencySymbol(), c.getPhonePrefix(), c.getTimezone());
        }
    }

    @GetMapping
    public List<CountryDto> list() {
        return countries.findAll().stream().map(CountryDto::from).toList();
    }
}
