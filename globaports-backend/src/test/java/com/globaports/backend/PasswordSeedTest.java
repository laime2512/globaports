package com.globaports.backend;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/** Garantiza que el hash del parche SQL realmente corresponde a la clave de prueba documentada. */
class PasswordSeedTest {

    @Test
    void hashDelParcheCorrespondeAGlobaports2026() throws Exception {
        String sql = Files.readString(Path.of("db/02_parche_v3_1.sql"));
        Matcher m = Pattern.compile("password_hash = '([^']+)'").matcher(sql);
        assertTrue(m.find(), "No se encontró el hash en el parche SQL");

        var encoder = new BCryptPasswordEncoder(12);
        assertTrue(encoder.matches("Globaports2026*", m.group(1)));
        assertFalse(encoder.matches("otra-clave", m.group(1)));
    }

    @Test
    void elHashOriginalDelScriptV3NoCorrespondiaALaClaveDocumentada() {
        var encoder = new BCryptPasswordEncoder();
        assertFalse(encoder.matches("Globaports2026*", "$2a$12$R9h/cIPz0gi.URNNX3kh2OPST9/PgBkqquzi.Ss7KIUgO2t0jWMUW"));
    }
}
