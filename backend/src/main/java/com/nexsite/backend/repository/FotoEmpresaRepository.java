package com.nexsite.backend.repository;

import com.nexsite.backend.model.FotoEmpresa;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface FotoEmpresaRepository extends JpaRepository<FotoEmpresa, Long> {

    /** Ids das fotos da galeria (sem o logo), na ordem em que foram enviadas. Não carrega as imagens. */
    @Query("select f.id from FotoEmpresa f where f.empresa.id = :empresaId and f.logo = false order by f.id")
    List<Long> idsDaGaleria(@Param("empresaId") Long empresaId);

    /** Galeria de várias empresas de uma vez (painel do admin): pares empresaId / fotoId, sem as imagens. */
    @Query("select f.empresa.id as empresaId, f.id as fotoId from FotoEmpresa f where f.logo = false and f.empresa.id in :ids order by f.id")
    List<FotoDaEmpresa> galeriasDe(@Param("ids") Collection<Long> ids);

    @Query("select max(f.id) from FotoEmpresa f where f.empresa.id = :empresaId and f.logo = true")
    Optional<Long> idDoLogo(@Param("empresaId") Long empresaId);

    @Query("select count(f) from FotoEmpresa f where f.empresa.id = :empresaId and f.logo = false")
    long contarGaleria(@Param("empresaId") Long empresaId);

    /** A imagem para servir, só se a empresa aparece no site. */
    @Query("select f from FotoEmpresa f where f.id = :id and f.empresa.visivel = true")
    Optional<FotoEmpresa> buscarPublica(@Param("id") Long id);

    @Modifying(flushAutomatically = true)
    @Query("delete from FotoEmpresa f where f.empresa.id = :empresaId and f.logo = true")
    int apagarLogo(@Param("empresaId") Long empresaId);

    /** Para não carregar a imagem só para saber de quem é. */
    @Query("select f.empresa.id as empresaId, f.id as fotoId, f.logo as logo from FotoEmpresa f where f.id = :id")
    Optional<DonoDaFoto> donoDa(@Param("id") Long id);

    interface FotoDaEmpresa {
        Long getEmpresaId();
        Long getFotoId();
    }

    interface DonoDaFoto {
        Long getEmpresaId();
        Long getFotoId();
        boolean getLogo();
    }
}
