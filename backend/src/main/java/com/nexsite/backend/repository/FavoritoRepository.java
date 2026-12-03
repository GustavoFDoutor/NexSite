package com.nexsite.backend.repository;

import com.nexsite.backend.model.Favorito;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface FavoritoRepository extends JpaRepository<Favorito, Long> {

    @Query("select count(f) > 0 from Favorito f where f.usuario.id = :usuarioId and f.empresa.id = :empresaId")
    boolean jaFavoritou(@Param("usuarioId") Long usuarioId, @Param("empresaId") Long empresaId);

    /** Ids das empresas favoritas do usuário (o front usa para pintar os corações). */
    @Query("select f.empresa.id from Favorito f where f.usuario.id = :usuarioId")
    List<Long> idsDasEmpresas(@Param("usuarioId") Long usuarioId);

    @Modifying
    @Query("delete from Favorito f where f.usuario.id = :usuarioId and f.empresa.id = :empresaId")
    int remover(@Param("usuarioId") Long usuarioId, @Param("empresaId") Long empresaId);
}
