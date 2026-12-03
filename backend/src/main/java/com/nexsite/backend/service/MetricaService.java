package com.nexsite.backend.service;

import com.nexsite.backend.dto.DesempenhoDTO;
import com.nexsite.backend.exception.AcessoNegadoException;
import com.nexsite.backend.exception.NaoEncontradoException;
import com.nexsite.backend.exception.RegraNegocioException;
import com.nexsite.backend.model.Empresa;
import com.nexsite.backend.model.MetricaEmpresa;
import com.nexsite.backend.model.TipoEvento;
import com.nexsite.backend.model.TipoPerfil;
import com.nexsite.backend.model.Usuario;
import com.nexsite.backend.repository.EmpresaRepository;
import com.nexsite.backend.repository.MetricaEmpresaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Painel de desempenho: conta visitas ao perfil e cliques em Site, WhatsApp e Ligar.
 *
 * Para o número ser justo:
 *  - a própria empresa e o administrador não contam;
 *  - cada IP conta uma vez por dia em cada item (recarregar a página não infla o número).
 *    Essa lista de IPs fica só na memória e é apagada quando o dia vira (nunca vai para o banco).
 *    Ela zera se o servidor reiniciar: no pior caso, alguém conta duas vezes no mesmo dia.
 */
@Service
public class MetricaService {

    /** O "dia" é o de Brasília, para a virada não acontecer às 21h. */
    public static final ZoneId ZONA = ZoneId.of("America/Sao_Paulo");
    public static final Set<Integer> PERIODOS = Set.of(7, 30);

    // Proteção contra memória sem fim (muitos IPs num dia só): passou disso, a lista recomeça
    private static final int LIMITE_DA_LISTA = 200_000;

    private final MetricaEmpresaRepository metricas;
    private final EmpresaRepository empresas;
    private final Clock clock;

    private final Set<String> jaContados = ConcurrentHashMap.newKeySet();
    private volatile LocalDate diaDaLista;

    public MetricaService(MetricaEmpresaRepository metricas, EmpresaRepository empresas, Clock clock) {
        this.metricas = metricas;
        this.empresas = empresas;
        this.clock = clock;
    }

    /**
     * Registra uma visita ou um clique. Devolve true se contou (false = repetido no dia, ou é a própria empresa/admin).
     * Empresa fora do site (ou que não existe) dá 404.
     */
    @Transactional
    public boolean registrar(Long empresaId, TipoEvento tipo, Usuario logado, String ip) {
        if (tipo == null) throw new RegraNegocioException("Informe o tipo: VISITA, SITE, WHATSAPP ou LIGAR.");
        Empresa empresa = empresas.buscarVisivel(empresaId)
                .orElseThrow(() -> new NaoEncontradoException("Empresa não encontrada."));

        if (logado != null && (logado.getTipoPerfil() == TipoPerfil.ADMIN
                || logado.getId().equals(empresa.getResponsavel().getId()))) {
            return false;
        }

        LocalDate hoje = LocalDate.now(clock.withZone(ZONA));
        if (!primeiraVezHoje(hoje, (ip == null ? "?" : ip) + "|" + empresaId + "|" + tipo)) return false;

        metricas.somar(empresaId, hoje,
                tipo == TipoEvento.VISITA ? 1 : 0,
                tipo == TipoEvento.SITE ? 1 : 0,
                tipo == TipoEvento.WHATSAPP ? 1 : 0,
                tipo == TipoEvento.LIGAR ? 1 : 0);
        return true;
    }

    private synchronized boolean primeiraVezHoje(LocalDate hoje, String chave) {
        if (!hoje.equals(diaDaLista) || jaContados.size() >= LIMITE_DA_LISTA) {
            jaContados.clear();
            diaDaLista = hoje;
        }
        return jaContados.add(chave);
    }

    /** Desempenho da empresa logada nos últimos "dias" (7 ou 30), terminando hoje, e o período anterior. */
    @Transactional(readOnly = true)
    public DesempenhoDTO desempenho(Usuario usuario, int dias) {
        if (usuario.getTipoPerfil() != TipoPerfil.EMPRESA) {
            throw new AcessoNegadoException("Apenas contas de empresa têm painel de desempenho.");
        }
        if (!PERIODOS.contains(dias)) throw new RegraNegocioException("Escolha um período de 7 ou 30 dias.");
        Empresa empresa = empresas.buscarDoResponsavel(usuario.getId())
                .orElseThrow(() -> new NaoEncontradoException("Empresa não encontrada."));

        LocalDate ate = LocalDate.now(clock.withZone(ZONA));
        LocalDate de = ate.minusDays(dias - 1L);
        LocalDate deAnterior = de.minusDays(dias);

        Map<LocalDate, MetricaEmpresa> porDia = metricas.doPeriodo(empresa.getId(), deAnterior, ate).stream()
                .collect(Collectors.toMap(MetricaEmpresa::getDia, Function.identity()));

        List<DesempenhoDTO.Dia> dias30 = new ArrayList<>();
        for (LocalDate d = de; !d.isAfter(ate); d = d.plusDays(1)) {
            MetricaEmpresa m = porDia.get(d);
            dias30.add(m == null ? new DesempenhoDTO.Dia(d, 0, 0)
                    : new DesempenhoDTO.Dia(d, m.getVisitas(), m.getCliquesSite() + m.getCliquesWhatsapp() + m.getCliquesLigar()));
        }
        return new DesempenhoDTO(dias, de, ate,
                somar(porDia, de, ate), somar(porDia, deAnterior, de.minusDays(1)), dias30);
    }

    private static DesempenhoDTO.Totais somar(Map<LocalDate, MetricaEmpresa> porDia, LocalDate de, LocalDate ate) {
        int visitas = 0, site = 0, whatsapp = 0, ligar = 0;
        for (MetricaEmpresa m : porDia.values()) {
            if (m.getDia().isBefore(de) || m.getDia().isAfter(ate)) continue;
            visitas += m.getVisitas();
            site += m.getCliquesSite();
            whatsapp += m.getCliquesWhatsapp();
            ligar += m.getCliquesLigar();
        }
        return new DesempenhoDTO.Totais(visitas, site, whatsapp, ligar);
    }
}
