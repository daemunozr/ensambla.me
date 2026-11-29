package cl.duoc.ensamblame.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Comuna de despacho. Es lo unico geografico que guarda el sistema: del despacho se encarga una empresa
 * de logistica que ya conoce la region y el resto de la geografia, asi que aqui no hay regiones.
 */
@Entity
@Table(name = "comunas")
public class Comuna {

    // Nombre en minusculas y con guiones (nunoa, vina-del-mar): identifica a la comuna en la API.
    @Id
    @Column(length = 40)
    private String codigo;

    @Column(nullable = false, length = 50)
    private String nombre;

    public Comuna() {
    }

    public Comuna(String codigo, String nombre) {
        this.codigo = codigo;
        this.nombre = nombre;
    }

    public String getCodigo() {
        return codigo;
    }

    public void setCodigo(String codigo) {
        this.codigo = codigo;
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }
}
