package com.nexsite.backend.dto;

import com.nexsite.backend.model.Empresa;
import com.nexsite.backend.model.Plano;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * A empresa vista pelo próprio dono, para preencher o formulário de edição.
 * Traz o CNPJ (só para exibir: não é editável). É devolvida SÓ ao dono da empresa, nunca ao público.
 * Traz também o plano: qual é, até quando vai o gratuito e se o anúncio está aparecendo no site.
 */
public record MinhaEmpresaDTO(
        Long id,
        String nome,
        String cnpj,
        List<OpcaoDTO> categorias,
        String tipo,
        String estado,
        String cidade,
        BigDecimal precoMin,
        BigDecimal precoMax,
        String descricao,
        String site,
        String telefone,
        String plano,          // GRATUITO, NORMAL ou PATROCINADO
        String planoRotulo,    // "Gratuito", "Normal", "Patrocinado"
        String gratisAte,      // data ISO-8601 em que o gratuito acaba (null fora do gratuito)
        boolean gratisVencido, // o período grátis acabou: o anúncio saiu do site até escolher outro plano
        boolean noSite         // o anúncio está aparecendo no site agora
) {
    public static MinhaEmpresaDTO de(Empresa e, Instant agora) {
        boolean vencido = e.gratisVencido(agora);
        return new MinhaEmpresaDTO(
                e.getId(),
                e.getResponsavel().getNome(),
                e.getCnpj(),
                e.getCategorias().stream().map(c -> new OpcaoDTO(c.name(), c.getRotulo())).toList(),
                e.getTipo().name(),
                e.getEstado().name(),
                e.getCidade(),
                e.getPrecoMin(),
                e.getPrecoMax(),
                e.getDescricao(),
                e.getSite(),
                e.getTelefone(),
                e.getPlano().name(),
                e.getPlano().getRotulo(),
                e.getPlano() == Plano.GRATUITO && e.getGratisAte() != null ? e.getGratisAte().toString() : null,
                vencido,
                e.getResponsavel().isAtivo() && !vencido
        );
    }
}
