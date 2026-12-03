package com.nexsite.backend.model;

import jakarta.persistence.*;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.Instant;

/**
 * Logo ou foto da galeria de uma empresa, guardada no próprio banco (já regravada pelo ImagemUtil).
 * Cada empresa tem no máximo um logo e 6 fotos. A imagem é servida em GET /api/fotos/{id}.
 */
@Entity
@Table(name = "fotos_empresa", indexes = @Index(name = "ix_foto_empresa", columnList = "empresa_id"))
public class FotoEmpresa {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "empresa_id")
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Empresa empresa;

    // true = logo (aparece nos cartões e no topo do perfil); false = foto da galeria
    @Column(nullable = false)
    private boolean logo;

    @Column(nullable = false, length = 20)
    private String contentType;

    @Column(nullable = false, columnDefinition = "bytea")
    private byte[] conteudo;

    @Column(nullable = false)
    private int largura;

    @Column(nullable = false)
    private int altura;

    @Column(nullable = false, updatable = false)
    private Instant criadaEm;

    public FotoEmpresa() {}

    public FotoEmpresa(Empresa empresa, boolean logo, String contentType, byte[] conteudo, int largura, int altura, Instant criadaEm) {
        this.empresa = empresa;
        this.logo = logo;
        this.contentType = contentType;
        this.conteudo = conteudo;
        this.largura = largura;
        this.altura = altura;
        this.criadaEm = criadaEm;
    }

    public Long getId() { return id; }
    public Empresa getEmpresa() { return empresa; }
    public boolean isLogo() { return logo; }
    public String getContentType() { return contentType; }
    public byte[] getConteudo() { return conteudo; }
    public int getLargura() { return largura; }
    public int getAltura() { return altura; }
    public Instant getCriadaEm() { return criadaEm; }
}
