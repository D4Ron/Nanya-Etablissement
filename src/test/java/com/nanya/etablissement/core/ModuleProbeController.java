package com.nanya.etablissement.core;

import com.nanya.etablissement.core.org.ModuleKey;
import com.nanya.etablissement.core.tenancy.RequiresModule;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Test-only endpoint behind the University module. */
@RestController
@RequiresModule(ModuleKey.UNIVERSITY)
public class ModuleProbeController {

    @GetMapping("/api/test/university-probe")
    public String probe() {
        return "ok";
    }
}
