package cl.duoc.ensamblame.model;

import jakarta.persistence.CheckConstraint;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;

/** Producto del catalogo. Cada producto pertenece a una categoria. */
@Entity
@Table(name = "productos")
public class Producto {

    @Id
    @Column(length = 50)
    private String sku;

    @Column(nullable = false, length = 100)
    private String nombre;

    @Column(length = 500)
    private String descripcion;

    // Las restricciones CHECK repiten lo que valida la API (ProductoRequest): ella responde 400 con un mensaje, y
    // la base es la segunda linea de defensa si una escritura se salta la validacion.
    @Column(nullable = false, precision = 12, scale = 2,
            check = @CheckConstraint(name = "ck_productos_precio", constraint = "precio >= 0"))
    private BigDecimal precio;

    // Porcentaje de oferta de 0 a 90; null o 0 significa sin oferta.
    @Column(check = @CheckConstraint(name = "ck_productos_descuento", constraint = "descuento between 0 and 90"))
    private Integer descuento;

    @Column(nullable = false, check = @CheckConstraint(name = "ck_productos_stock", constraint = "stock >= 0"))
    private Integer stock;

    // Umbral de la alerta de bajo inventario; null si no hay alerta.
    @Column(check = @CheckConstraint(name = "ck_productos_stock_critico", constraint = "stock_critico >= 0"))
    private Integer stockCritico;

    private String imagen;

    private String video;

    @ManyToOne(optional = false)
    @JoinColumn(name = "categoria_codigo")
    private Categoria categoria;

    public Producto() {
    }

    public String getSku() {
        return sku;
    }

    public void setSku(String sku) {
        this.sku = sku;
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public void setDescripcion(String descripcion) {
        this.descripcion = descripcion;
    }

    public BigDecimal getPrecio() {
        return precio;
    }

    public void setPrecio(BigDecimal precio) {
        this.precio = precio;
    }

    public Integer getDescuento() {
        return descuento;
    }

    public void setDescuento(Integer descuento) {
        this.descuento = descuento;
    }

    public Integer getStock() {
        return stock;
    }

    public void setStock(Integer stock) {
        this.stock = stock;
    }

    public Integer getStockCritico() {
        return stockCritico;
    }

    public void setStockCritico(Integer stockCritico) {
        this.stockCritico = stockCritico;
    }

    public String getImagen() {
        return imagen;
    }

    public void setImagen(String imagen) {
        this.imagen = imagen;
    }

    public String getVideo() {
        return video;
    }

    public void setVideo(String video) {
        this.video = video;
    }

    public Categoria getCategoria() {
        return categoria;
    }

    public void setCategoria(Categoria categoria) {
        this.categoria = categoria;
    }
}
