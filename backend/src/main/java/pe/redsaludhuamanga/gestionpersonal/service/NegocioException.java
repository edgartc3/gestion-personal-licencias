package pe.redsaludhuamanga.gestionpersonal.service;

import org.springframework.http.HttpStatus;

/** Error de negocio que se muestra al usuario tal cual (título + mensaje). */
public class NegocioException extends RuntimeException {

    private final HttpStatus status;
    private final String titulo;

    public NegocioException(HttpStatus status, String titulo, String mensaje) {
        super(mensaje);
        this.status = status;
        this.titulo = titulo;
    }

    public static NegocioException noEncontrado(String que) {
        return new NegocioException(HttpStatus.NOT_FOUND, "No encontrado", que + " no existe.");
    }

    public HttpStatus getStatus() { return status; }
    public String getTitulo() { return titulo; }
}
