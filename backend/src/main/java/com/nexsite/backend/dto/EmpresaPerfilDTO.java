package com.nexsite.backend.dto;

import com.nexsite.backend.model.Empresa;
import com.nexsite.backend.model.Plano;

import java.math.BigDecimal;
import java.util.List;

/**
 * Tudo o que a página de perfil mostra. Não expõe e-mail, senha nem CNPJ:
 * o CNPJ é informado pela própria pessoa e ainda não é verificado, então não é exibido como se fosse um fato.
 */
public record EmpresaPerfilDTO(
        Long id,
        String nome,
        String categoria,
        String categoriaRotulo,
        List<OpcaoDTO> categorias, // todas as categorias (a principal primeiro)
        String tipo,
        String tipoRotulo,
        String cidade,
        String estado,
        BigDecimal precoMin,
        BigDecimal precoMax,
        String descricao,
        String site,
        String telefone,
        String criadoEm,
        Double notaMedia,
        long totalAvaliacoes,
        boolean patrocinada, // plano Patrocinado: o site mostra o selo "Patrocinado"
        Long logoId,         // imagem em GET /api/fotos/{logoId}; null = sem logo (o site mostra a inicial)
        List<Long> fotos     // galeria: ids das fotos, na ordem em que foram enviadas (imagens em GET /api/fotos/{id})
) {
    public static EmpresaPerfilDTO de(Empresa e, NotaResumo nota, List<Long> fotos) {
        return new EmpresaPerfilDTO(
                e.getId(),
                e.getResponsavel().getNome(),
                e.getCategoria().name(),
                e.getCategoria().getRotulo(),
                e.getCategorias().stream().map(c -> new OpcaoDTO(c.name(), c.getRotulo())).toList(),
                e.getTipo().name(),
                e.getTipo().getRotulo(),
                e.getCidade(),
                e.getEstado().name(),
                e.getPrecoMin(),
                e.getPrecoMax(),
                e.getDescricao(),
                e.getSite(),
                e.getTelefone(),
                e.getCriadoEm().toString(),
                nota.media(),
                nota.total(),
                e.getPlano() == Plano.PATROCINADO,
                e.getLogoId(),
                fotos
        );
    }
}
