package com.nexsite.backend.dto;

import com.nexsite.backend.model.Categoria;
import com.nexsite.backend.model.Estado;
import com.nexsite.backend.model.TipoEmpresa;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

/**
 * O que a empresa envia ao editar o próprio anúncio. É uma substituição completa dos campos editáveis.
 * O CNPJ, o e-mail e a senha NÃO fazem parte: não podem ser alterados por aqui.
 */
public class EmpresaEdicaoDTO {

    @NotBlank(message = "O nome da empresa é obrigatório")
    @Size(max = 150, message = "O nome deve ter no máximo 150 caracteres")
    private String nome;

    // De 1 a 3; a primeira é a principal (as regras detalhadas ficam em EmpresaDados)
    private List<Categoria> categorias;
    private TipoEmpresa tipoEmpresa;
    private Estado estado;

    @Size(max = 100, message = "O nome da cidade deve ter no máximo 100 caracteres")
    private String cidade;

    @DecimalMin(value = "0.00", message = "O preço mínimo não pode ser negativo")
    @Digits(integer = 8, fraction = 2, message = "Preço mínimo inválido")
    private BigDecimal precoMin;

    @DecimalMin(value = "0.00", message = "O preço máximo não pode ser negativo")
    @Digits(integer = 8, fraction = 2, message = "Preço máximo inválido")
    private BigDecimal precoMax;

    @Size(max = 300, message = "A descrição deve ter no máximo 300 caracteres")
    private String descricao;

    @Size(max = 200, message = "O site deve ter no máximo 200 caracteres")
    private String site;

    @Size(max = 30, message = "Telefone inválido")
    private String telefone;

    public String getNome() { return nome; }
    public void setNome(String nome) { this.nome = nome; }

    public List<Categoria> getCategorias() { return categorias; }
    public void setCategorias(List<Categoria> categorias) { this.categorias = categorias; }

    public TipoEmpresa getTipoEmpresa() { return tipoEmpresa; }
    public void setTipoEmpresa(TipoEmpresa tipoEmpresa) { this.tipoEmpresa = tipoEmpresa; }

    public Estado getEstado() { return estado; }
    public void setEstado(Estado estado) { this.estado = estado; }

    public String getCidade() { return cidade; }
    public void setCidade(String cidade) { this.cidade = cidade; }

    public BigDecimal getPrecoMin() { return precoMin; }
    public void setPrecoMin(BigDecimal precoMin) { this.precoMin = precoMin; }

    public BigDecimal getPrecoMax() { return precoMax; }
    public void setPrecoMax(BigDecimal precoMax) { this.precoMax = precoMax; }

    public String getDescricao() { return descricao; }
    public void setDescricao(String descricao) { this.descricao = descricao; }

    public String getSite() { return site; }
    public void setSite(String site) { this.site = site; }

    public String getTelefone() { return telefone; }
    public void setTelefone(String telefone) { this.telefone = telefone; }
}
