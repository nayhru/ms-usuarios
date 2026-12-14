package com.foro.usuarios.repository;

import com.foro.usuarios.model.CodigoRecuperacion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CodigoRecuperacionRepository extends JpaRepository<CodigoRecuperacion, Long> {

    List<CodigoRecuperacion> findByUsuarioIdAndUsadoFalse(Long usuarioId);

    Optional<CodigoRecuperacion> findFirstByUsuarioIdAndCodigoAndUsadoFalseOrderByFechaCreacionDesc(Long usuarioId,
                                                                                                    String codigo);
}
