package com.nexsite.backend.service;

import com.nexsite.backend.exception.RegraNegocioException;
import com.nexsite.backend.model.Categoria;
import com.nexsite.backend.model.Empresa;
import com.nexsite.backend.model.Estado;
import com.nexsite.backend.model.TipoEmpresa;
import com.nexsite.backend.util.ContatoUtil;
import com.nexsite.backend.util.Municipios;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;

/**
 * Os dados do anúncio de uma empresa (categorias, tipo, local, preço, descrição e contatos), já validados e padronizados.
 * É a regra ÚNICA usada tanto no cadastro quanto na edição: assim as duas telas nunca divergem.
 *
 * Uso: EmpresaDados dados = EmpresaDados.validar(...);   // lança RegraNegocioException se algo estiver errado
 *      dados.aplicarEm(empresa);                         // só mexe na empresa depois de tudo validado
 */
public final class EmpresaDados {

    public static final int MAX_CATEGORIAS = 3;

    private final List<Categoria> categorias;
    private final TipoEmpresa tipo;
    private final Estado estado;
    private final String cidade;
    private final BigDecimal precoMin;
    private final BigDecimal precoMax;
    private final String descricao;
    private final String site;
    private final String telefone;

    private EmpresaDados(List<Categoria> categorias, TipoEmpresa tipo, Estado estado, String cidade,
                         BigDecimal precoMin, BigDecimal precoMax, String descricao, String site, String telefone) {
        this.categorias = categorias;
        this.tipo = tipo;
        this.estado = estado;
        this.cidade = cidade;
        this.precoMin = precoMin;
        this.precoMax = precoMax;
        this.descricao = descricao;
        this.site = site;
        this.telefone = telefone;
    }

    public static EmpresaDados validar(List<Categoria> categorias, TipoEmpresa tipo, Estado estado, String cidade,
                                       BigDecimal precoMin, BigDecimal precoMax, String descricao, String site, String telefone) {

        if (categorias == null || categorias.isEmpty()) {
            throw new RegraNegocioException("Escolha pelo menos uma categoria para a empresa.");
        }
        if (categorias.stream().anyMatch(Objects::isNull)) { // (contains(null) estoura em listas imutáveis)
            throw new RegraNegocioException("Categoria inválida.");
        }
        if (categorias.size() > MAX_CATEGORIAS) {
            throw new RegraNegocioException("Escolha no máximo " + MAX_CATEGORIAS + " categorias.");
        }
        if (new HashSet<>(categorias).size() != categorias.size()) {
            throw new RegraNegocioException("Escolha categorias diferentes entre si.");
        }
        if (tipo == null) {
            throw new RegraNegocioException("Informe se a empresa é prestadora de serviços, loja ou site.");
        }
        if (estado == null || cidade == null || cidade.isBlank()) {
            throw new RegraNegocioException("Informe o estado e a cidade da empresa.");
        }
        // A cidade precisa existir no estado (lista do IBGE); grava o nome oficial, com acentos
        String cidadeOficial = Municipios.nomeOficial(estado, cidade)
                .orElseThrow(() -> new RegraNegocioException("Cidade não encontrada no estado " + estado + ". Confira o nome."));
        if (precoMin == null || precoMax == null) {
            throw new RegraNegocioException("Informe a faixa de preço (mínimo e máximo).");
        }
        if (precoMax.compareTo(precoMin) < 0) {
            throw new RegraNegocioException("O preço máximo não pode ser menor que o mínimo.");
        }

        String descricaoLimpa = descricao == null ? "" : descricao.trim();
        return new EmpresaDados(
                List.copyOf(categorias),
                tipo,
                estado,
                cidadeOficial,
                precoMin,
                precoMax,
                descricaoLimpa.isEmpty() ? null : descricaoLimpa,
                ContatoUtil.normalizarSite(site),          // null se vazio; erro se inválido
                ContatoUtil.normalizarTelefone(telefone)); // só dígitos; null se vazio
    }

    /** Grava os dados na empresa. A primeira categoria vira a principal e as demais, adicionais. */
    public void aplicarEm(Empresa empresa) {
        empresa.setCategorias(categorias);
        empresa.setTipo(tipo);
        empresa.setEstado(estado);
        empresa.setCidade(cidade);
        empresa.setPrecoMin(precoMin);
        empresa.setPrecoMax(precoMax);
        empresa.setDescricao(descricao);
        empresa.setSite(site);
        empresa.setTelefone(telefone);
    }
}
