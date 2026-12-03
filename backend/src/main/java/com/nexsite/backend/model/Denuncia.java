package com.nexsite.backend.model;

import jakarta.persistence.*;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.Instant;

/**
 * Denúncia de uma avaliação, feita por uma pessoa ou empresa logada. Cada conta denuncia cada avaliação uma vez só.
 * A avaliação continua no site até o admin decidir (ocultar ou manter); as duas decisões marcam a denúncia como resolvida.
 */
@Entity
@Table(name = "denuncias",
        uniqueConstraints = @UniqueConstraint(name = "uk_denuncia_avaliacao_autor", columnNames = {"avaliacao_id", "autor_id"}))
public class Denuncia {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Se o autor apagar a avaliação, as denúncias dela vão junto (ON DELETE CASCADE no banco)
    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "avaliacao_id")
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Avaliacao avaliacao;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "autor_id")
    private Usuario autor;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MotivoDenuncia motivo;

    @Column(length = 300)
    private String detalhe;

    @Column(nullable = false, updatable = false)
    private Instant criadaEm;

    @Column(nullable = false, columnDefinition = "boolean default false")
    private boolean resolvida = false;

    public Denuncia() {}

    public Denuncia(Avaliacao avaliacao, Usuario autor, MotivoDenuncia motivo, String detalhe, Instant criadaEm) {
        this.avaliacao = avaliacao;
        this.autor = autor;
        this.motivo = motivo;
        this.detalhe = detalhe;
        this.criadaEm = criadaEm;
    }

    public Long getId() { return id; }
    public Avaliacao getAvaliacao() { return avaliacao; }
    public Usuario getAutor() { return autor; }
    public MotivoDenuncia getMotivo() { return motivo; }
    public String getDetalhe() { return detalhe; }
    public Instant getCriadaEm() { return criadaEm; }
    public boolean isResolvida() { return resolvida; }
}
