package cl.duoc.ensamblame.model;

import jakarta.persistence.CheckConstraint;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;
import java.math.BigDecimal;

/** Una linea de la boleta: un producto, la cantidad y el precio vigente al momento de comprar. */
@Entity
@Table(name = "detalles_boleta")
public class DetalleBoleta {

    @EmbeddedId
    private DetalleBoletaId id;

    // Con @MapsId la columna sale del @JoinColumn y se ignora el length del id compuesto (quedaba varchar(255)):
    // el columnDefinition la iguala a la clave que referencia (boletas.numero y productos.sku).
    @MapsId("boleta")
    @ManyToOne(optional = false)
    @JoinColumn(name = "boleta_numero", columnDefinition = "varchar(14)")
    private Boleta boleta;

    @MapsId("producto")
    @ManyToOne(optional = false)
    @JoinColumn(name = "producto_sku", columnDefinition = "varchar(50)")
    private Producto producto;

    // Como en Producto: la base repite lo que ya valida la API (LineaBoletaRequest, @Min(1)).
    @Column(nullable = false, check = @CheckConstraint(name = "ck_detalles_boleta_cantidad", constraint = "cantidad > 0"))
    private Integer cantidad;

    // Precio con la oferta aplicada, congelado: el precio del producto puede cambiar despues.
    @Column(nullable = false, precision = 12, scale = 2,
            check = @CheckConstraint(name = "ck_detalles_boleta_precio_unitario", constraint = "precio_unitario >= 0"))
    private BigDecimal precioUnitario;

    public DetalleBoleta() {
    }

    public DetalleBoleta(Boleta boleta, Producto producto, int cantidad, BigDecimal precioUnitario) {
        this.id = new DetalleBoletaId(boleta.getNumero(), producto.getSku());
        this.boleta = boleta;
        this.producto = producto;
        this.cantidad = cantidad;
        this.precioUnitario = precioUnitario;
    }

    public DetalleBoletaId getId() {
        return id;
    }

    public Boleta getBoleta() {
        return boleta;
    }

    public Producto getProducto() {
        return producto;
    }

    public Integer getCantidad() {
        return cantidad;
    }

    public void setCantidad(Integer cantidad) {
        this.cantidad = cantidad;
    }

    public BigDecimal getPrecioUnitario() {
        return precioUnitario;
    }

    public void setPrecioUnitario(BigDecimal precioUnitario) {
        this.precioUnitario = precioUnitario;
    }

    public BigDecimal subtotal() {
        return precioUnitario.multiply(BigDecimal.valueOf(cantidad));
    }
}
