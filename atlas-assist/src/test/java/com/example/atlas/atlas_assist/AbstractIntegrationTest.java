package com.example.atlas.atlas_assist;

import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
public abstract class AbstractIntegrationTest {

    protected static final String TOKEN_A = "Bearer demo-token-tenant-a";
    protected static final String TOKEN_B = "Bearer demo-token-tenant-b";

}
