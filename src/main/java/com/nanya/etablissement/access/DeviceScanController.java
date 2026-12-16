package com.nanya.etablissement.access;

import com.nanya.etablissement.access.AccessRepos.Devices;
import com.nanya.etablissement.access.AccessService.ScanResult;
import com.nanya.etablissement.core.common.NotFoundException;
import com.nanya.etablissement.core.org.Installation;
import com.nanya.etablissement.core.org.ModuleKey;
import com.nanya.etablissement.core.tenancy.Tenants;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * Scanners at the gates (vision devices, turnstiles, a phone in kiosk mode): no sign-in, a device key
 * instead. The key starts with the establishment's address, so one URL serves every establishment.
 *
 * <pre>
 * POST /api/access/device/scan
 * X-Device-Key: tokoin.Xc9...
 * {"code": "NY7KQ2..."}
 *  -> {"decision": "ALLOWED", "open": true, "level": "YELLOW", "title": "Accès autorisé", ...}
 * </pre>
 */
@Tag(name = "Badges et contrôle d'accès")
@RestController
@RequestMapping("/api/access/device")
@RequiredArgsConstructor
public class DeviceScanController {

    private final AccessService access;
    private final Devices devices;
    private final Tenants tenants;
    private final Installation installation;

    @Operation(summary = "Scanner d'entrée : envoie le code lu, reçoit la décision (open = ouvrir la porte)",
            description = "En-tête X-Device-Key : la clé donnée à l'ajout du scanner. La réponse ne contient aucun montant.")
    @PostMapping("/scan")
    public ScanResult scan(@RequestHeader("X-Device-Key") String key, @Valid @RequestBody AccessController.ScanRequest r) {
        int dot = key.indexOf('.');
        if (!installation.offers(ModuleKey.ACCESS) || dot <= 0) {
            throw new NotFoundException("Scanner inconnu");
        }
        var tenant = tenants.bySlug(key.substring(0, dot), ModuleKey.ACCESS);
        return tenants.inside(tenant, () -> {
            AccessDevice device = devices.findByKeyHash(AccessService.sha256(key)).filter(AccessDevice::isActive)
                    .orElseThrow(() -> new NotFoundException("Scanner inconnu"));
            return access.scan(r.code(), device, null);
        });
    }
}
