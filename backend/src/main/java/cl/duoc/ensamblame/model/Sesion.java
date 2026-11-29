package cl.duoc.ensamblame.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

/**
 * Una sesion iniciada: una fila por login. Guarda solo el identificador del token de renovacion vigente
 * (jti), no el token. Cada renovacion cambia el jti, de modo que el token anterior deja de servir; si
 * alguien presenta uno ya usado se borra la sesion entera, y el logout la borra tambien.
 */
@Entity
@Table(name = "sesiones", indexes = @Index(name = "ix_sesiones_expira_en", columnList = "expira_en"))
public class Sesion {

    // Es el claim "sid" del token de renovacion.
    @Id
    @Column(length = 36)
    private String id;

    // Si se elimina la cuenta, la base borra sus sesiones: no hay que tocar UsuarioService.
    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @OnDelete(action = OnDeleteAction.CASCADE)
    @JoinColumn(name = "usuario_run")
    private Usuario usuario;

    // jti del unico token de renovacion que hoy sirve para esta sesion.
    @Column(nullable = false, length = 36)
    private String jtiActual;

    @Column(nullable = false)
    private Instant expiraEn;

    public Sesion() {
    }

    public Sesion(Usuario usuario, String jtiActual, Instant expiraEn) {
        this.id = UUID.randomUUID().toString();
        this.usuario = usuario;
        this.jtiActual = jtiActual;
        this.expiraEn = expiraEn;
    }

    public String getId() {
        return id;
    }

    public Usuario getUsuario() {
        return usuario;
    }

    public String getJtiActual() {
        return jtiActual;
    }

    public Instant getExpiraEn() {
        return expiraEn;
    }
}
