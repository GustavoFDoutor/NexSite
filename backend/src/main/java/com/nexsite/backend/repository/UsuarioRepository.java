package com.nexsite.backend.repository;

import com.nexsite.backend.model.TipoPerfil;
import com.nexsite.backend.model.Usuario;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UsuarioRepository extends JpaRepository<Usuario, Long> {
    // O Spring cria a query de busca automaticamente só de ler o nome do método
    boolean existsByEmail(String email);

    Optional<Usuario> findByEmail(String email);

    // ---------- área do administrador ----------

    long countByTipoPerfil(TipoPerfil tipoPerfil);

    long countByTipoPerfilAndAtivoFalse(TipoPerfil tipoPerfil);

    long countByTipoPerfilAndSuspensaTrue(TipoPerfil tipoPerfil);

    /** Contas de um tipo, buscando por nome ou e-mail (padrao já vem como "%texto%" em minúsculas). Mais novas primeiro. */
    @Query("select u from Usuario u where u.tipoPerfil = :tipo and (lower(u.nome) like :padrao or lower(u.email) like :padrao) order by u.id desc")
    Page<Usuario> buscarParaAdmin(@Param("tipo") TipoPerfil tipo, @Param("padrao") String padrao, Pageable pageable);
}
