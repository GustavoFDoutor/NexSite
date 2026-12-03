package com.nexsite.backend.model;

import jakarta.persistence.*;

import java.time.LocalDate;

/**
 * Desempenho de uma empresa num dia: visitas ao perfil e cliques em Site, WhatsApp e Ligar.
 * Uma linha por empresa por dia (dia no horário de Brasília). Só números: nada sobre quem visitou.
 * A soma é feita direto no banco (MetricaEmpresaRepository.somar), sem ler a linha antes.
 */
@Entity
@Table(name = "metricas_empresa",
        uniqueConstraints = @UniqueConstraint(name = "uk_metrica_empresa_dia", columnNames = {"empresa_id", "dia"}))
public class MetricaEmpresa {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "empresa_id")
    private Empresa empresa;

    @Column(nullable = false)
    private LocalDate dia;

    @Column(nullable = false)
    private int visitas;

    @Column(name = "cliques_site", nullable = false)
    private int cliquesSite;

    @Column(name = "cliques_whatsapp", nullable = false)
    private int cliquesWhatsapp;

    @Column(name = "cliques_ligar", nullable = false)
    private int cliquesLigar;

    public MetricaEmpresa() {}

    public Long getId() { return id; }
    public LocalDate getDia() { return dia; }
    public int getVisitas() { return visitas; }
    public int getCliquesSite() { return cliquesSite; }
    public int getCliquesWhatsapp() { return cliquesWhatsapp; }
    public int getCliquesLigar() { return cliquesLigar; }
}
