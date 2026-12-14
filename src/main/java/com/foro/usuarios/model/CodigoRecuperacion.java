package com.foro.usuarios.model;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.type.NumericBooleanConverter;

import java.time.LocalDateTime;

// Codigo de un solo uso para restablecer la clave desde "Olvide mi clave"
@Entity
@Table(name = "CODIGO_RECUPERACION")
@Getter
@Setter
@NoArgsConstructor
public class CodigoRecuperacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ID_CODIGO")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ID_USUARIO", nullable = false, updatable = false)
    private Usuario usuario;

    @Column(name = "CODIGO", nullable = false, updatable = false, length = 6)
    private String codigo;

    @Column(name = "FECHA_CREACION", nullable = false, updatable = false)
    private LocalDateTime fechaCreacion;

    @Column(name = "FECHA_EXPIRACION", nullable = false, updatable = false)
    private LocalDateTime fechaExpiracion;

    // En la tabla es NUMBER(1): 1 ya se uso o fue reemplazado por otro codigo
    @Convert(converter = NumericBooleanConverter.class)
    @Column(name = "USADO", nullable = false)
    private boolean usado;

    @PrePersist
    void alCrear() {
        fechaCreacion = LocalDateTime.now();
    }

    public boolean estaVigente(LocalDateTime ahora) {
        return !usado && ahora.isBefore(fechaExpiracion);
    }
}
