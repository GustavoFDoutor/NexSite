package com.nexsite.backend.repository;

import com.nexsite.backend.model.MetricaEmpresa;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface MetricaEmpresaRepository extends JpaRepository<MetricaEmpresa, Long> {

    /**
     * Soma no dia da empresa (cria a linha do dia se ainda não existe).
     * Um comando só no PostgreSQL ("insert ... on conflict"): duas visitas ao mesmo tempo nunca se perdem.
     */
    @Modifying
    @Query(value = """
            insert into metricas_empresa (empresa_id, dia, visitas, cliques_site, cliques_whatsapp, cliques_ligar)
            values (:empresaId, :dia, :visitas, :site, :whatsapp, :ligar)
            on conflict (empresa_id, dia) do update set
                visitas = metricas_empresa.visitas + excluded.visitas,
                cliques_site = metricas_empresa.cliques_site + excluded.cliques_site,
                cliques_whatsapp = metricas_empresa.cliques_whatsapp + excluded.cliques_whatsapp,
                cliques_ligar = metricas_empresa.cliques_ligar + excluded.cliques_ligar
            """, nativeQuery = true)
    void somar(@Param("empresaId") Long empresaId, @Param("dia") LocalDate dia,
               @Param("visitas") int visitas, @Param("site") int site,
               @Param("whatsapp") int whatsapp, @Param("ligar") int ligar);

    /** Dias com algum número entre "de" e "ate" (os dias sem nada não têm linha). */
    @Query("select m from MetricaEmpresa m where m.empresa.id = :empresaId and m.dia between :de and :ate order by m.dia")
    List<MetricaEmpresa> doPeriodo(@Param("empresaId") Long empresaId, @Param("de") LocalDate de, @Param("ate") LocalDate ate);
}
