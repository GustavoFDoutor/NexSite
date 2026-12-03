package com.nexsite.backend.repository;

import com.nexsite.backend.model.DenunciaEmpresa;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface DenunciaEmpresaRepository extends JpaRepository<DenunciaEmpresa, Long> {

    @Query("select count(d) > 0 from DenunciaEmpresa d where d.empresa.id = :empresaId and d.autor.id = :autorId and d.resolvida = false")
    boolean temPendente(@Param("empresaId") Long empresaId, @Param("autorId") Long autorId);

    /** Empresas com denúncia pendente, da denúncia mais recente para a mais antiga. */
    @Query(value = "select d.empresa.id from DenunciaEmpresa d where d.resolvida = false group by d.empresa.id order by max(d.criadaEm) desc, d.empresa.id desc",
           countQuery = "select count(distinct d.empresa.id) from DenunciaEmpresa d where d.resolvida = false")
    Page<Long> empresasComPendentes(Pageable pageable);

    @Query("select d from DenunciaEmpresa d join fetch d.autor where d.resolvida = false and d.empresa.id in :ids order by d.criadaEm desc, d.id desc")
    List<DenunciaEmpresa> pendentesDas(@Param("ids") Collection<Long> ids);

    @Query("select count(distinct d.empresa.id) from DenunciaEmpresa d where d.resolvida = false")
    long contarEmpresasPendentes();

    /** O admin decidiu (encerrou ou suspendeu): as denúncias pendentes desta empresa ficam resolvidas. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update DenunciaEmpresa d set d.resolvida = true where d.empresa.id = :empresaId and d.resolvida = false")
    int resolverDaEmpresa(@Param("empresaId") Long empresaId);
}
