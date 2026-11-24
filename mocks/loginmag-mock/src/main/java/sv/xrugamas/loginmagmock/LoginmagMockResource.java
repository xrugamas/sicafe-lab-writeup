package sv.xrugamas.loginmagmock;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import java.util.List;
import sv.gob.mag.loginmag.dtos.EmployeeVM;
import sv.gob.mag.loginmag.dtos.FilterMetadataVW;
import sv.gob.mag.loginmag.dtos.ResponseEmployeeVM;
import sv.gob.mag.loginmag.dtos.ResponseFiltermetadataVM;

/**
 * MOCK de corp-login-api para el laboratorio SICAFE (sicafe-admin). NO conecta con el MAG: autentica
 * a un EMPLEADO FICTICIO y entrega permisos de menu abiertos. Usa las clases reales de loginmag-dto,
 * asi el JSON calza exacto con lo que el admin deserializa.
 *
 * Login unico del laboratorio: email admin@lab.local / cualquier contrasena (el mock no valida).
 */
@Path("/corp-login-api")
@Produces(MediaType.APPLICATION_JSON)
public class LoginmagMockResource {

    @GET
    @Path("/login")
    public ResponseEmployeeVM login(@QueryParam("email") String email,
                                    @QueryParam("pass") String pass,
                                    @QueryParam("IdApp") Integer idApp) {
        return loginResp(email);
    }

    @POST
    @Path("/login")
    public ResponseEmployeeVM loginPost(@QueryParam("email") String email,
                                        @QueryParam("pass") String pass) {
        return loginResp(email);
    }

    @GET
    @Path("/filters")
    public ResponseFiltermetadataVM filters(@QueryParam("IdApp") Integer idApp) {
        return filtersResp();
    }

    @POST
    @Path("/filters")
    public ResponseFiltermetadataVM filtersPost(@QueryParam("IdApp") Integer idApp) {
        return filtersResp();
    }

    // El admin llama a employee/setrole tras el login; en el laboratorio devuelve el mismo empleado.
    @GET
    @Path("/employee/setrole")
    public ResponseEmployeeVM setroleGet(@QueryParam("idEmployee") Integer idEmployee) {
        return loginResp("admin@lab.local");
    }

    @POST
    @Path("/employee/setrole")
    public ResponseEmployeeVM setrolePost(@QueryParam("idEmployee") Integer idEmployee) {
        return loginResp("admin@lab.local");
    }

    private ResponseEmployeeVM loginResp(String email) {
        EmployeeVM e = new EmployeeVM();
        e.setEmployeeID(2346);
        e.setName("ADMINISTRADOR DE PRUEBA");
        e.setLogin(email == null || email.isBlank() ? "admin@lab.local" : email);
        e.setEmail(email == null || email.isBlank() ? "admin@lab.local" : email);
        e.setPositionname("ADMINISTRADOR SICAFE");
        e.setHireDate(java.sql.Date.valueOf("2020-01-01"));
        e.setActive(true);
        e.setRoles(List.of("ADMINISTRADOR"));
        ResponseEmployeeVM r = new ResponseEmployeeVM();
        r.setEmployee(e);
        r.setStatus(true);
        r.setMessage("OK");
        r.setErrorCode(0);
        return r;
    }

    private ResponseFiltermetadataVM filtersResp() {
        // El admin evalua por PRIMER match en el orden de la lista: paginas publicas primero
        // (login, recursos JSF, acceso denegado, raiz) y el resto exige sesion. Sin esto, /** tambien
        // cubre /login.xhtml y provoca un bucle de redireccion.
        List<FilterMetadataVW> filtros = List.of(
            filtro(1, "/login**", "permitAll"),
            filtro(2, "/javax.faces.resources/**", "permitAll"),
            filtro(3, "/access.xhtml", "permitAll"),
            filtro(4, "/", "permitAll"),
            filtro(5, "/**", "isAuthenticated()")
        );
        ResponseFiltermetadataVM r = new ResponseFiltermetadataVM();
        r.setFilters(filtros);
        r.setStatus(true);
        r.setMessage("OK");
        return r;
    }

    private FilterMetadataVW filtro(int orden, String patron, String expresion) {
        FilterMetadataVW f = new FilterMetadataVW();
        f.setId(orden);
        f.setIdApplication(108);
        f.setAntPattern(patron);
        f.setExpression(expresion);
        f.setLevelorder(orden);
        return f;
    }
}
