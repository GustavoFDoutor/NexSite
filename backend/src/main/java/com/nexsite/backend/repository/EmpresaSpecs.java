package com.nexsite.backend.repository;

import com.nexsite.backend.dto.FiltroEmpresa;
import com.nexsite.backend.model.Categoria;
import com.nexsite.backend.model.Avaliacao;
import com.nexsite.backend.model.Empresa;
import com.nexsite.backend.model.Favorito;
import com.nexsite.backend.model.TipoEmpresa;
import com.nexsite.backend.model.Usuario;
import com.nexsite.backend.util.RankingNotas;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Order;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Monta a consulta de empresas a partir dos filtros. Só entram as condições que foram preenchidas. */
public final class EmpresaSpecs {

    private static final int MAX_TERMOS = 5;

    private EmpresaSpecs() {}

    @SuppressWarnings("unchecked")
    public static Specification<Empresa> comFiltros(FiltroEmpresa f) {
        return (root, query, cb) -> {

            // A consulta de contagem (total de páginas) não pode ter "fetch"; a da lista tem,
            // para trazer o usuário junto e não fazer uma consulta extra por empresa.
            Class<?> tipoResultado = query.getResultType();
            boolean contagem = tipoResultado == Long.class || tipoResultado == long.class;
            Join<Empresa, Usuario> responsavel = contagem
                    ? root.join("responsavel", JoinType.INNER)
                    : (Join<Empresa, Usuario>) root.<Empresa, Usuario>fetch("responsavel", JoinType.INNER);

            List<Predicate> condicoes = new ArrayList<>();

            // Só empresas visíveis (conta ativa e plano em dia) aparecem nas listas: busca, home, favoritas, ranking
            condicoes.add(cb.isTrue(root.get("visivel")));

            // ---- Texto livre: cada palavra precisa aparecer no nome, descrição, cidade ou categoria/tipo ----
            for (String termo : separarTermos(f.q())) {
                // sem acento dos dois lados: "programacao" acha "Programação" e vice-versa
                String padrao = "%" + escaparLike(semAcento(termo)) + "%";
                List<Predicate> ou = new ArrayList<>();
                ou.add(cb.like(semAcento(cb, responsavel.get("nome")), padrao, '\\'));
                ou.add(cb.like(semAcento(cb, root.get("descricao")), padrao, '\\'));
                ou.add(cb.like(semAcento(cb, root.get("cidade")), padrao, '\\'));

                List<Categoria> categoriasDoTermo = categoriasQueContem(termo);
                if (!categoriasDoTermo.isEmpty()) {
                    ou.add(comAlgumaCategoria(root, cb, categoriasDoTermo));
                }
                List<TipoEmpresa> tiposDoTermo = tiposQueContem(termo);
                if (!tiposDoTermo.isEmpty()) {
                    ou.add(root.get("tipo").in(tiposDoTermo));
                }
                condicoes.add(cb.or(ou.toArray(new Predicate[0])));
            }

            // ---- Filtros marcados ----
            if (f.categorias() != null && !f.categorias().isEmpty()) {
                // a empresa entra se QUALQUER uma das suas categorias (principal ou adicionais) estiver entre as marcadas
                condicoes.add(comAlgumaCategoria(root, cb, f.categorias()));
            }
            if (f.tipos() != null && !f.tipos().isEmpty()) {
                condicoes.add(root.get("tipo").in(f.tipos()));
            }
            if (f.estado() != null) {
                condicoes.add(cb.equal(root.get("estado"), f.estado()));
            }
            if (f.cidade() != null && !f.cidade().isBlank()) {
                // "goiania" acha "Goiânia"
                condicoes.add(cb.equal(semAcento(cb, root.get("cidade")), semAcento(f.cidade().trim())));
            }

            // ---- Só as favoritas de um usuário ----
            if (f.favoritosDeUsuarioId() != null) {
                Subquery<Long> favorito = query.subquery(Long.class);
                Root<Favorito> fav = favorito.from(Favorito.class);
                favorito.select(fav.<Long>get("id")).where(
                        cb.equal(fav.get("empresa"), root),
                        cb.equal(fav.get("usuario").get("id"), f.favoritosDeUsuarioId()));
                condicoes.add(cb.exists(favorito));
            }

            // ---- Nota mínima: a média (a mesma que aparece na tela, com 1 casa decimal) precisa ser >= notaMin ----
            // Média arredondada >= t  <=>  média >= t - 0,05  <=>  20 x soma >= (20 x t - 1) x total.
            // A conta usa só números inteiros: sem erro de arredondamento de decimal e igual ao que o usuário vê.
            // Quem não tem avaliações (total 0) fica de fora.
            if (f.notaMin() != null) {
                long limite = f.notaMin().multiply(BigDecimal.valueOf(20)).longValueExact() - 1;
                Subquery<Long> total = totalDeAvaliacoes(query, cb, root);
                Subquery<Long> soma = somaDasNotas(query, cb, root);
                condicoes.add(cb.and(
                        cb.greaterThan(total, 0L),
                        cb.greaterThanOrEqualTo(cb.prod(soma, 20L), cb.prod(total, limite))));
            }

            // ---- Faixa de preço: a empresa entra se a faixa dela SE SOBREPÕE à faixa pedida ----
            // (ex.: pedi R$ 100–300; empresa de R$ 250–900 serve, pois R$ 250–300 está na minha faixa)
            if (f.precoMin() != null) {
                condicoes.add(cb.greaterThanOrEqualTo(root.get("precoMax"), f.precoMin()));
            }
            if (f.precoMax() != null) {
                condicoes.add(cb.lessThanOrEqualTo(root.get("precoMin"), f.precoMax()));
            }

            return cb.and(condicoes.toArray(new Predicate[0]));
        };
    }

    /**
     * Ordena por "mais bem avaliadas" (ver RankingNotas): pontuação ponderada pela quantidade de avaliações.
     * Para cada empresa o banco calcula a soma das notas e o total de avaliações (subconsultas) e aplica a fórmula.
     *
     * Ordem final:
     *  1. empresas COM avaliações primeiro; as sem nenhuma avaliação vão para o fim;
     *  2. maior pontuação;
     *  3. empate: mais avaliações primeiro;
     *  4. empate: cadastrada mais recentemente (e, por fim, o id, para a paginação nunca repetir nem pular empresa).
     *
     * Só define a ordenação (não filtra nada), por isso combina com comFiltros(...) usando .and(...).
     * Use com um Pageable SEM ordenação, senão o Spring sobrescreve esta.
     */
    public static Specification<Empresa> ordenarPorNota(double mediaGeral) {
        return ordenarPorNota(mediaGeral, false);
    }

    /**
     * Mesmo ranking; com patrocinadasPrimeiro = true, as empresas do plano Patrocinado vêm antes de todas
     * (e entre elas vale o ranking). Usado nos destaques da home. A fórmula da nota não muda.
     */
    public static Specification<Empresa> ordenarPorNota(double mediaGeral, boolean patrocinadasPrimeiro) {
        return (root, query, cb) -> {
            Class<?> tipoResultado = query.getResultType();
            if (tipoResultado == Long.class || tipoResultado == long.class) {
                return null; // consulta de contagem não precisa de ordenação
            }

            Subquery<Long> total = totalDeAvaliacoes(query, cb, root);
            Subquery<Long> soma = somaDasNotas(query, cb, root);

            // (soma + PESO x média geral) / (total + PESO), em ponto flutuante
            Expression<Double> numerador = cb.sum(cb.toDouble(soma), cb.literal(RankingNotas.PESO_PRIOR * mediaGeral));
            Expression<Double> denominador = cb.toDouble(cb.sum(total, cb.literal((long) RankingNotas.PESO_PRIOR)));
            Expression<Number> pontuacao = cb.quot(numerador, denominador);

            Expression<Integer> semAvaliacao = cb.<Integer>selectCase().when(cb.equal(total, 0L), 1).otherwise(0);

            List<Order> ordem = new ArrayList<>();
            if (patrocinadasPrimeiro) ordem.add(cb.desc(root.get("patrocinada")));
            ordem.add(cb.asc(semAvaliacao));
            ordem.add(cb.desc(pontuacao));
            ordem.add(cb.desc(total));
            ordem.add(cb.desc(root.get("criadoEm")));
            ordem.add(cb.desc(root.get("id")));
            query.orderBy(ordem);
            return null;
        };
    }

    // ---------- auxiliares ----------

    /** Empresa com ALGUMA das categorias dadas, seja a principal ou uma das adicionais. */
    private static Predicate comAlgumaCategoria(Root<Empresa> root, CriteriaBuilder cb, Collection<Categoria> categorias) {
        List<Predicate> ou = new ArrayList<>();
        ou.add(root.get("categoria").in(categorias));
        for (Categoria categoria : categorias) {
            ou.add(cb.isMember(categoria, root.<Set<Categoria>>get("categoriasAdicionais")));
        }
        return cb.or(ou.toArray(new Predicate[0]));
    }

    /** Subconsulta: quantas avaliações (não ocultas) a empresa (root) tem. */
    private static Subquery<Long> totalDeAvaliacoes(CriteriaQuery<?> query, CriteriaBuilder cb, Root<Empresa> root) {
        Subquery<Long> total = query.subquery(Long.class);
        Root<Avaliacao> a = total.from(Avaliacao.class);
        total.select(cb.count(a)).where(cb.equal(a.get("empresa"), root), cb.isFalse(a.get("oculta")));
        return total;
    }

    /** Subconsulta: soma das notas (não ocultas) da empresa (root); 0 se não tiver avaliações. */
    private static Subquery<Long> somaDasNotas(CriteriaQuery<?> query, CriteriaBuilder cb, Root<Empresa> root) {
        Subquery<Long> soma = query.subquery(Long.class);
        Root<Avaliacao> a = soma.from(Avaliacao.class);
        soma.select(cb.coalesce(cb.sumAsLong(a.<Integer>get("nota")), 0L)).where(cb.equal(a.get("empresa"), root), cb.isFalse(a.get("oculta")));
        return soma;
    }

    static List<String> separarTermos(String q) {
        if (q == null || q.isBlank()) return List.of();
        return Arrays.stream(q.trim().toLowerCase(Locale.ROOT).split("\\s+"))
                .filter(t -> !t.isEmpty())
                .limit(MAX_TERMOS)
                .toList();
    }

    /** Protege %, _ e \ digitados pelo usuário, para não virarem curingas do LIKE. */
    static String escaparLike(String texto) {
        return texto.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    // "marketing" acha a categoria Marketing; "educacao" acha Educação (sem acento). Termos curtos são ignorados.
    static List<Categoria> categoriasQueContem(String termo) {
        if (termo.length() < 3) return List.of();
        String t = semAcento(termo);
        return Arrays.stream(Categoria.values())
                .filter(c -> semAcento(c.getRotulo()).contains(t))
                .toList();
    }

    static List<TipoEmpresa> tiposQueContem(String termo) {
        if (termo.length() < 3) return List.of();
        String t = semAcento(termo);
        return Arrays.stream(TipoEmpresa.values())
                .filter(c -> semAcento(c.getRotulo()).contains(t))
                .toList();
    }

    // Letras acentuadas e a versão sem acento, na mesma posição (maiúsculas e minúsculas).
    static final String COM_ACENTO = "ÁÀÂÃÄÅÉÈÊËÍÌÎÏÓÒÔÕÖÚÙÛÜÇÑÝáàâãäåéèêëíìîïóòôõöúùûüçñýÿ";
    static final String SEM_ACENTO = "AAAAAAEEEEIIIIOOOOOUUUUCNYaaaaaaeeeeiiiiooooouuuucnyy";

    /**
     * A mesma coisa que semAcento(String), mas feita pelo banco: translate() troca cada letra acentuada
     * pela sem acento e lower() deixa tudo minúsculo. translate() já vem no PostgreSQL (não precisa de extensão).
     */
    static Expression<String> semAcento(CriteriaBuilder cb, Expression<String> coluna) {
        return cb.lower(cb.function("translate", String.class, coluna, cb.literal(COM_ACENTO), cb.literal(SEM_ACENTO)));
    }

    static String semAcento(String texto) {
        return Normalizer.normalize(texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT);
    }
}
