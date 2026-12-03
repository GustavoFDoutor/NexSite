package com.nexsite.backend.model;

import jakarta.persistence.*;

import java.time.Instant;

/** Uma empresa que um usuário marcou como favorita. Cada usuário favorita cada empresa uma única vez. */
@Entity
@Table(name = "favoritos",
        uniqueConstraints = @UniqueConstraint(name = "uk_favorito_usuario_empresa", columnNames = {"usuario_id", "empresa_id"}))
public class Favorito {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id")
    private Usuario usuario;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "empresa_id")
    private Empresa empresa;

    @Column(nullable = false, updatable = false)
    private Instant criadoEm = Instant.now();

    public Favorito() {}

    public Favorito(Usuario usuario, Empresa empresa) {
        this.usuario = usuario;
        this.empresa = empresa;
    }

    public Long getId() { return id; }
    public Usuario getUsuario() { return usuario; }
    public Empresa getEmpresa() { return empresa; }
    public Instant getCriadoEm() { return criadoEm; }
}
