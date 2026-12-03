package com.nexsite.backend.model;

import jakarta.persistence.*;

import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.Formula;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Entity
@Table(name = "empresas")
public class Empresa {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true)
    private String cnpj;

    // Relacionamento 1 para 1 com a tabela usuarios (Chave Estrangeira).
    // O nome da empresa é o nome do usuário responsável (Usuario.nome).
    @OneToOne
    @JoinColumn(name = "usuario_id", referencedColumnName = "id")
    private Usuario responsavel;

    // Categoria PRINCIPAL (a primeira que a empresa escolheu). Aparece em destaque e define as "empresas semelhantes".
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Categoria categoria;

    // Até 2 categorias ADICIONAIS (a empresa escolhe de 1 a 3 no total). Tabela própria, criada sozinha pelo Hibernate.
    // @BatchSize: ao listar várias empresas, carrega as adicionais de até 50 empresas por consulta (e não uma consulta por empresa).
    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "empresa_categorias_adicionais", joinColumns = @JoinColumn(name = "empresa_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "categoria", length = 30, nullable = false) // obrigatória: assim o banco cria a chave primária (empresa_id, categoria) e não deixa repetir
    @BatchSize(size = 50)
    private Set<Categoria> categoriasAdicionais = new LinkedHashSet<>();

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TipoEmpresa tipo;

    @Column(nullable = false, length = 100)
    private String cidade;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 2)
    private Estado estado;

    // Faixa de preço dos produtos/serviços (em reais)
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal precoMin;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal precoMax;

    @Column(length = 300)
    private String descricao;

    // Contatos opcionais. O site já fica com http(s):// e o telefone só com dígitos (DDD + número).
    @Column(length = 200)
    private String site;

    @Column(length = 11)
    private String telefone;

    @Column(nullable = false, updatable = false)
    private Instant criadoEm = Instant.now();

    // Plano do anúncio (ver Plano). O "default 'NORMAL'" do banco vale para as empresas que já existiam
    // antes dos planos: nenhuma some de repente. O cadastro coloca as novas no GRATUITO.
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, columnDefinition = "varchar(20) default 'NORMAL'")
    private Plano plano = Plano.NORMAL;

    // Até quando vale o plano gratuito (só usado no GRATUITO)
    private Instant gratisAte;

    /*
     * A empresa aparece no site? Uma regra só, calculada pelo banco e usada em todas as consultas
     * (busca, home, perfil, avaliar, favoritar, ranking): a conta dona está ativa E o plano não é
     * um gratuito vencido. Só leitura.
     */
    @Formula("((select u.ativo from usuarios u where u.id = usuario_id) and (plano <> 'GRATUITO' or gratis_ate > now()))")
    private Boolean visivel;

    // Patrocinada? Usado para colocar no topo da busca (só leitura)
    @Formula("(plano = 'PATROCINADO')")
    private Boolean patrocinada;

    // Id do logo (null se a empresa não enviou um). Calculado pelo banco, só leitura; a imagem fica em fotos_empresa
    @Formula("(select max(f.id) from fotos_empresa f where f.empresa_id = id and f.logo = true)")
    private Long logoId;

    public Empresa() {}

    public Empresa(String cnpj, Usuario responsavel) {
        this.cnpj = cnpj;
        this.responsavel = responsavel;
    }

    // Getters e Setters
    public Long getId() { return id; }

    public String getCnpj() { return cnpj; }
    public void setCnpj(String cnpj) { this.cnpj = cnpj; }

    public Usuario getResponsavel() { return responsavel; }
    public void setResponsavel(Usuario responsavel) { this.responsavel = responsavel; }

    /** Categoria principal. */
    public Categoria getCategoria() { return categoria; }
    public void setCategoria(Categoria categoria) { this.categoria = categoria; }

    /** Todas as categorias: a principal primeiro e depois as adicionais (sempre na mesma ordem). */
    public List<Categoria> getCategorias() {
        List<Categoria> todas = new ArrayList<>();
        if (categoria != null) todas.add(categoria);
        categoriasAdicionais.stream().sorted(Comparator.comparing(Enum::ordinal)).forEach(todas::add);
        return todas;
    }

    /** Define as categorias: a primeira da lista é a principal e as demais são adicionais. */
    public void setCategorias(List<Categoria> categorias) {
        this.categoria = categorias.get(0);
        // Muda o conjunto que já existe (em vez de trocar por outro): o Hibernate então grava só o que mudou
        this.categoriasAdicionais.clear();
        this.categoriasAdicionais.addAll(categorias.subList(1, categorias.size()));
    }

    public TipoEmpresa getTipo() { return tipo; }
    public void setTipo(TipoEmpresa tipo) { this.tipo = tipo; }

    public String getCidade() { return cidade; }
    public void setCidade(String cidade) { this.cidade = cidade; }

    public Estado getEstado() { return estado; }
    public void setEstado(Estado estado) { this.estado = estado; }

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

    public Instant getCriadoEm() { return criadoEm; }

    public Plano getPlano() { return plano; }
    public void setPlano(Plano plano) { this.plano = plano; }

    public Instant getGratisAte() { return gratisAte; }
    public void setGratisAte(Instant gratisAte) { this.gratisAte = gratisAte; }

    public Long getLogoId() { return logoId; }

    /** O período grátis acabou (o anúncio está fora do site até escolher outro plano)? */
    public boolean gratisVencido(Instant agora) {
        return plano == Plano.GRATUITO && (gratisAte == null || !agora.isBefore(gratisAte));
    }
}
