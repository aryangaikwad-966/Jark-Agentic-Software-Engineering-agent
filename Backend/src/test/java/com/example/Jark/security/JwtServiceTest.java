package com.example.Jark.security;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.boot.env.YamlPropertySourceLoader;

class JwtServiceTest {

    @Test
    void rejectsMissingSigningSecret() {
        assertThrows(IllegalArgumentException.class, () -> new JwtService("", 3600));
    }

    @Test
    void productionProfileRequiresAnExplicitSecret() throws IOException {
        YamlPropertySourceLoader loader = new YamlPropertySourceLoader();
        var baseConfig = loader.load("application", new ClassPathResource("application.yml")).get(0);
        var productionConfig = loader.load("application-prod", new ClassPathResource("application-prod.yml")).get(0);

        assertTrue(baseConfig.getProperty("jark.security.jwt.secret") == null);
        assertTrue("${JARK_JWT_SECRET}".equals(
                productionConfig.getProperty("jark.security.jwt.secret")));
    }
}
