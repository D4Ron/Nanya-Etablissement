package com.nanya.platform.core;

import com.nanya.platform.core.org.ModuleKey;
import com.nanya.platform.core.tenancy.RequiresModule;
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
