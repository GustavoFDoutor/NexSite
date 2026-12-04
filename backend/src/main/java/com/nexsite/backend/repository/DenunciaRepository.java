package com.nexsite.backend.repository;

import com.nexsite.backend.model.Denuncia;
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
public interface DenunciaRepository extends JpaRepository<Denuncia, Long> {

    @Query("select count(d) > 0 from Denuncia d where d.avaliacao.id = :avaliacaoId and d.autor.id = :autorId")
    boolean jaDenunciou(@Param("avaliacaoId") Long avaliacaoId, @Param("autorId") Long autorId);

    /** CR-19: ids das avaliações desta empresa que esta conta já denunciou (pendentes ou já decididas). */
    @Query("select d.avaliacao.id from Denuncia d where d.autor.id = :autorId and d.avaliacao.empresa.id = :empresaId")
    List<Long> avaliacoesDenunciadasPor(@Param("empresaId") Long empresaId, @Param("autorId") Long autorId);

    /** Avaliações com denúncia pendente, da denúncia mais recente para a mais antiga (área "Denúncias" do admin). */
    @Query(value = "select d.avaliacao.id from Denuncia d where d.resolvida = false group by d.avaliacao.id order by max(d.criadaEm) desc, d.avaliacao.id desc",
           countQuery = "select count(distinct d.avaliacao.id) from Denuncia d where d.resolvida = false")
    Page<Long> avaliacoesComPendentes(Pageable pageable);

    /** As denúncias pendentes destas avaliações, já com quem denunciou. */
    @Query("select d from Denuncia d join fetch d.autor where d.resolvida = false and d.avaliacao.id in :ids order by d.criadaEm desc, d.id desc")
    List<Denuncia> pendentesDas(@Param("ids") Collection<Long> ids);

    /** Quantas denúncias pendentes cada uma destas avaliações tem (as sem pendência não aparecem). */
    @Query("select d.avaliacao.id as avaliacaoId, count(d) as total from Denuncia d where d.resolvida = false and d.avaliacao.id in :ids group by d.avaliacao.id")
    List<PendentesPorAvaliacao> contarPendentes(@Param("ids") Collection<Long> ids);

    /** Quantas avaliações esperam decisão do admin. */
    @Query("select count(distinct d.avaliacao.id) from Denuncia d where d.resolvida = false")
    long contarAvaliacoesPendentes();

    /** O admin decidiu (ocultar ou manter): as denúncias pendentes desta avaliação ficam resolvidas. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Denuncia d set d.resolvida = true where d.avaliacao.id = :avaliacaoId and d.resolvida = false")
    int resolverDaAvaliacao(@Param("avaliacaoId") Long avaliacaoId);

    interface PendentesPorAvaliacao {
        Long getAvaliacaoId();
        long getTotal();
    }
}
