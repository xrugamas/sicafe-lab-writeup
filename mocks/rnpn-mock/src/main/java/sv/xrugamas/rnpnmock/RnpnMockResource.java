package sv.xrugamas.rnpnmock;

import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import java.util.List;
import java.util.Map;

/**
 * MOCK de la RNPN (registro-api) para el laboratorio SICAFE. NO conecta con registro.example.local:
 * devuelve personas FICTICIAS con el mismo JSON que espera RNPNResponseDto del sicafe-market.
 *
 * El market hace POST a .../searchperson/ con un body que trae numDui; aqui se responde
 * {"resp":"00","data":[{...}]} y el market mapea data[0] a PersonDto. La fecha de nacimiento la
 * valida el propio market contra fechNaci (formato dd/MM/yyyy).
 */
@Path("/registro-api/rest/searchperson")
public class RnpnMockResource {

    // DUI (solo digitos) -> persona ficticia de prueba. Agrega las que necesites.
    private static final Map<String, Map<String, String>> PERSONAS = Map.of(
        "000000001", persona("000000001", "VENDEDOR", "", "DE", "PRUEBA", "", "M", "15/01/1990", "AGRICULTOR(A)"),
        "000000002", persona("000000002", "PRODUCTOR", "DE", "", "EJEMPLO", "", "M", "20/06/1985", "AGRICULTOR(A)")
    );

    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    public Map<String, Object> buscar(Map<String, Object> peticion) {
        String dui = soloDigitos(valor(peticion.get("numDui")));
        Map<String, String> p = PERSONAS.get(dui);
        if (p == null) {
            // Ciudadano no encontrado: data vacio (el market responde "No se encontro al ciudadano").
            return Map.of("resp", "01", "data", List.of());
        }
        return Map.of("resp", "00", "data", List.of(p));
    }

    private static Map<String, String> persona(String dui, String nom1, String nom2, String nom3,
                                               String ape1, String ape2, String sexo, String fechNaci, String profe) {
        return Map.ofEntries(
            Map.entry("type", "NATURAL"),
            Map.entry("dui", dui),
            Map.entry("nom1", nom1), Map.entry("nom2", nom2), Map.entry("nom3", nom3),
            Map.entry("ape1", ape1), Map.entry("ape2", ape2),
            Map.entry("apeConyuge", ""), Map.entry("nomConyuge", ""), Map.entry("apelCsda", ""),
            Map.entry("profe", profe),
            Map.entry("fechVencDui", "31/12/2030"), Map.entry("fech_expe", "01/01/2020"),
            Map.entry("foto", ""), Map.entry("firma", ""),
            Map.entry("sexo", sexo), Map.entry("fechNaci", fechNaci),
            Map.entry("paisDomi", "EL SALVADOR"), Map.entry("deptDomi", "AHUACHAPAN"),
            Map.entry("muniDomi", "AHUACHAPAN NORTE"), Map.entry("estaCdno", "ACTIVO")
        );
    }

    private static String valor(Object o) {
        return o == null ? "" : o.toString();
    }

    private static String soloDigitos(String s) {
        return s.replaceAll("[^0-9]", "");
    }
}
