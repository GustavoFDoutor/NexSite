package com.nexsite.backend.repository;

import com.nexsite.backend.model.Categoria;
import com.nexsite.backend.model.Empresa;
import com.nexsite.backend.model.Plano;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface EmpresaRepository extends JpaRepository<Empresa, Long>, JpaSpecificationExecutor<Empresa> {

    boolean existsByCnpj(String cnpj);

    /** Trava a linha da empresa até o fim da transação (regras de limite, como as 6 fotos, sem corrida). */
    @Query(value = "select id from empresas where id = :id for update", nativeQuery = true)
    Long travar(@Param("id") Long id);

    /** A empresa de que este usuário é o dono (a conta de empresa tem exatamente uma). */
    @Query("select e from Empresa e join fetch e.responsavel where e.responsavel.id = :usuarioId")
    Optional<Empresa> buscarDoResponsavel(@Param("usuarioId") Long usuarioId);

    // "Visível" = a empresa aparece no site: conta ativa e plano em dia (ver Empresa.visivel).

    /** A empresa existe e aparece no site? (perfil, avaliar, favoritar) */
    @Query("select count(e) > 0 from Empresa e where e.id = :id and e.visivel = true")
    boolean existeVisivel(@Param("id") Long id);

    @Query("select e from Empresa e join fetch e.responsavel where e.id = :id and e.visivel = true")
    Optional<Empresa> buscarVisivel(@Param("id") Long id);

    /** Total de empresas visíveis (número da home). */
    @Query("select count(e) from Empresa e where e.visivel = true")
    long contarVisiveis();

    /** Quantas empresas visíveis há em cada categoria (só aparecem categorias que têm pelo menos uma). */
    @Query("select e.categoria as categoria, count(e) as total from Empresa e where e.visivel = true group by e.categoria")
    List<ContagemCategoria> contarPorCategoria();

    /** Quantas empresas visíveis têm cada categoria como ADICIONAL (somam às da principal). */
    @Query("select x as categoria, count(e) as total from Empresa e join e.categoriasAdicionais x where e.visivel = true group by x")
    List<ContagemCategoria> contarAdicionaisPorCategoria();

    // ---------- área do administrador (vê todas, inclusive as que estão fora do site) ----------

    @Query("select e.plano as plano, count(e) as total from Empresa e group by e.plano")
    List<ContagemPlano> contarPorPlano();

    /** Empresas no gratuito, com conta ativa, cujo período acaba entre agora e o limite. */
    @Query("select count(e) from Empresa e where e.plano = :gratuito and e.responsavel.ativo = true and e.gratisAte > :agora and e.gratisAte <= :limite")
    long contarGratisAcabando(@Param("gratuito") Plano gratuito, @Param("agora") Instant agora, @Param("limite") Instant limite);

    /** Empresas cujo gratuito já acabou (estão fora do site até escolher outro plano). */
    @Query("select count(e) from Empresa e where e.plano = :gratuito and (e.gratisAte is null or e.gratisAte <= :agora)")
    long contarGratisVencidos(@Param("gratuito") Plano gratuito, @Param("agora") Instant agora);

    /** Busca por nome, e-mail ou CNPJ (padrao já vem como "%texto%" em minúsculas). Mais novas primeiro. */
    @Query(value = "select e from Empresa e join fetch e.responsavel r where lower(r.nome) like :padrao or lower(r.email) like :padrao or e.cnpj like :padrao order by e.criadoEm desc, e.id desc",
           countQuery = "select count(e) from Empresa e join e.responsavel r where lower(r.nome) like :padrao or lower(r.email) like :padrao or e.cnpj like :padrao")
    Page<Empresa> buscarParaAdmin(@Param("padrao") String padrao, Pageable pageable);

    @Query("select e from Empresa e join fetch e.responsavel where e.id in :ids")
    List<Empresa> buscarComDonos(@Param("ids") java.util.Collection<Long> ids);

    interface ContagemPlano {
        Plano getPlano();
        long getTotal();
    }

    interface ContagemCategoria {
        Categoria getCategoria();
        long getTotal();
    }
}
