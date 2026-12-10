package integracion;

import paciente.Rol;

/** Identidad operativa confirmada por el Sistema SSO (CU45). */
public record IdentidadValidada(String usuario, Rol rol, long sistemaId) {
}
