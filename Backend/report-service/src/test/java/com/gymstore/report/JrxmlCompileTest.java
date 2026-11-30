package com.gymstore.report;

import net.sf.jasperreports.engine.JasperCompileManager;
import org.junit.jupiter.api.Test;

import java.io.InputStream;

import static org.junit.jupiter.api.Assertions.assertNotNull;

class JrxmlCompileTest {

    @Test
    void allJrxmlTemplatesShouldCompile() throws Exception {
        for (String name : new String[]{"revenue", "invoice", "inventory", "top-products"}) {
            try (InputStream is = getClass().getResourceAsStream("/reports/" + name + ".jrxml")) {
                assertNotNull(is, "Missing " + name + ".jrxml");
                assertNotNull(JasperCompileManager.compileReport(is), "Failed compiling " + name);
            }
        }
    }
}
