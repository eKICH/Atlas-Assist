package com.example.atlas.atlas_assist.security;

import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class WhoAmIController {


    @GetMapping("/api/whoami")
    Map<String, String> whoAmI() {
        return Map.of("tenantId", TenantContext.require());
    }
    
}
