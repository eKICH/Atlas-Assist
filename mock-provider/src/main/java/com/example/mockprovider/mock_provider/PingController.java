package com.example.mockprovider.mock_provider;

import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.GetMapping;


@RestController
public class PingController {

    @GetMapping("/ping")
    public String ping() {
        return "Ping Successful!..";
    }
    
}
