package org.gbarillas.inventariorrhh;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.gbarillas.inventariorrhh.model.LineaIngresoDraft;
import org.gbarillas.inventariorrhh.service.ComprasService;
import org.junit.jupiter.api.Test;

public class ComprasServiceJsonTest {

    @Test
    public void jsonDeIngresoDebeMarcarAdicionalComoNumero() {
        String json = ComprasService.serializarLineasIngreso(List.of(
                new LineaIngresoDraft(null, "MAT-2", "Material Adicional", 5, "BUEN_ESTADO", true, "Sobre-recepcion")));
        assertTrue(json.contains("\"material_adicional\":1"));
        assertFalse(json.contains("true}"));
    }
}
