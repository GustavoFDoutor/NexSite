package com.nexsite.backend.model;

import jakarta.persistence.*;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.Instant;

/**
 * Denúncia de uma empresa (foto, nome, categoria...), feita por uma pessoa ou outra empresa logada.
 * Cada conta tem no máximo UMA denúncia pendente por empresa; depois que o admin decide, pode denunciar de novo
 * (a empresa pode ter trocado a foto ou o nome). A empresa continua no site até o admin decidir.
 */
@Entity
@Table(name = "denuncias_empresa", indexes = @Index(name = "ix_denuncia_empresa_pendente", columnList = "empresa_id, resolvida"))
public class DenunciaEmpresa {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "empresa_id")
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Empresa empresa;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "autor_id")
    private Usuario autor;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MotivoDenunciaEmpresa motivo;

    @Column(length = 300)
    private String detalhe;

    @Column(nullable = false, updatable = false)
    private Instant criadaEm;

    @Column(nullable = false, columnDefinition = "boolean default false")
    private boolean resolvida = false;

    public DenunciaEmpresa() {}

    public DenunciaEmpresa(Empresa empresa, Usuario autor, MotivoDenunciaEmpresa motivo, String detalhe, Instant criadaEm) {
        this.empresa = empresa;
        this.autor = autor;
        this.motivo = motivo;
        this.detalhe = detalhe;
        this.criadaEm = criadaEm;
    }

    public Long getId() { return id; }
    public Empresa getEmpresa() { return empresa; }
    public Usuario getAutor() { return autor; }
    public MotivoDenunciaEmpresa getMotivo() { return motivo; }
    public String getDetalhe() { return detalhe; }
    public Instant getCriadaEm() { return criadaEm; }
    public boolean isResolvida() { return resolvida; }
}
