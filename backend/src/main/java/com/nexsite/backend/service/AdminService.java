package com.nexsite.backend.service;

import com.nexsite.backend.dto.AdminDTO;
import com.nexsite.backend.dto.PaginaDTO;
import com.nexsite.backend.exception.AcessoNegadoException;
import com.nexsite.backend.exception.NaoEncontradoException;
import com.nexsite.backend.exception.RegraNegocioException;
import com.nexsite.backend.model.*;
import com.nexsite.backend.model.DenunciaEmpresa;
import com.nexsite.backend.repository.AvaliacaoRepository;
import com.nexsite.backend.repository.DenunciaEmpresaRepository;
import com.nexsite.backend.repository.DenunciaRepository;
import com.nexsite.backend.repository.FotoEmpresaRepository;
import com.nexsite.backend.repository.EmpresaRepository;
import com.nexsite.backend.repository.UsuarioRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Área do administrador: números do site, planos das empresas, suspender contas e moderar avaliações.
 * Todo método exige uma conta ADMIN (senão 403). Cada mudança fica registrada no log com o e-mail do admin.
 * Moderar nunca apaga nada: avaliação oculta pode voltar, conta suspensa pode ser reativada.
 */
@Service
public class AdminService {

    private static final Logger log = LoggerFactory.getLogger(AdminService.class);

    static final int TAMANHO_PAGINA = 20;
    static final int MAX_DIAS_GRATIS = 365;
    static final Duration AVISO_GRATIS = Duration.ofDays(7);

    private final UsuarioRepository usuarioRepository;
    private final EmpresaRepository empresaRepository;
    private final AvaliacaoRepository avaliacaoRepository;
    private final DenunciaRepository denunciaRepository;
    private final DenunciaEmpresaRepository denunciaEmpresaRepository;
    private final FotoEmpresaRepository fotoRepository;
    private final SessaoService sessaoService;
    private final Clock clock;

    public AdminService(UsuarioRepository usuarioRepository, EmpresaRepository empresaRepository,
                        AvaliacaoRepository avaliacaoRepository, DenunciaRepository denunciaRepository,
                        DenunciaEmpresaRepository denunciaEmpresaRepository, FotoEmpresaRepository fotoRepository,
                        SessaoService sessaoService, Clock clock) {
        this.usuarioRepository = usuarioRepository;
        this.empresaRepository = empresaRepository;
        this.avaliacaoRepository = avaliacaoRepository;
        this.denunciaRepository = denunciaRepository;
        this.denunciaEmpresaRepository = denunciaEmpresaRepository;
        this.fotoRepository = fotoRepository;
        this.sessaoService = sessaoService;
        this.clock = clock;
    }

    public static void exigirAdmin(Usuario usuario) {
        if (usuario.getTipoPerfil() != TipoPerfil.ADMIN) {
            throw new AcessoNegadoException("Acesso restrito ao administrador.");
        }
    }

    // ---------- números ----------

    @Transactional(readOnly = true)
    public AdminDTO.Resumo resumo(Usuario admin) {
        exigirAdmin(admin);
        Instant agora = clock.instant();
        Map<String, Long> porPlano = new LinkedHashMap<>();
        for (Plano p : Plano.values()) porPlano.put(p.name(), 0L);
        empresaRepository.contarPorPlano().forEach(c -> porPlano.put(c.getPlano().name(), c.getTotal()));

        return new AdminDTO.Resumo(
                porPlano,
                empresaRepository.contarVisiveis(),
                empresaRepository.contarGratisAcabando(Plano.GRATUITO, agora, agora.plus(AVISO_GRATIS)),
                empresaRepository.contarGratisVencidos(Plano.GRATUITO, agora),
                usuarioRepository.countByTipoPerfil(TipoPerfil.USUARIO),
                usuarioRepository.countByTipoPerfilAndAtivoFalse(TipoPerfil.USUARIO),
                usuarioRepository.countByTipoPerfilAndSuspensaTrue(TipoPerfil.USUARIO)
                        + usuarioRepository.countByTipoPerfilAndSuspensaTrue(TipoPerfil.EMPRESA),
                avaliacaoRepository.count(),
                avaliacaoRepository.countByOcultaTrue(),
                denunciaRepository.contarAvaliacoesPendentes(),
                denunciaEmpresaRepository.contarEmpresasPendentes());
    }

    // ---------- empresas ----------

    @Transactional(readOnly = true)
    public PaginaDTO<AdminDTO.EmpresaAdmin> empresas(Usuario admin, String busca, int pagina) {
        exigirAdmin(admin);
        Instant agora = clock.instant();
        Page<Empresa> resultado = empresaRepository.buscarParaAdmin(padrao(busca), paginaPedida(pagina));
        Map<Long, List<Long>> galerias = galerias(resultado.getContent().stream().map(Empresa::getId).toList());
        return pagina(resultado, e -> AdminDTO.EmpresaAdmin.de(e, agora, galerias.getOrDefault(e.getId(), List.of())));
    }

    /**
     * Troca o plano de uma empresa. No GRATUITO, diasGratis (1 a 365) soma ao prazo que ainda resta
     * (ou conta a partir de agora, se já venceu ou se a empresa estava em outro plano).
     */
    @Transactional
    public AdminDTO.EmpresaAdmin trocarPlano(Usuario admin, Long empresaId, Plano plano, Integer diasGratis) {
        exigirAdmin(admin);
        Empresa empresa = empresaRepository.findById(empresaId)
                .orElseThrow(() -> new NaoEncontradoException("Empresa não encontrada."));
        Instant agora = clock.instant();

        if (plano == Plano.GRATUITO) {
            if (diasGratis == null || diasGratis < 1 || diasGratis > MAX_DIAS_GRATIS) {
                throw new RegraNegocioException("Informe de 1 a " + MAX_DIAS_GRATIS + " dias grátis.");
            }
            boolean aindaNoGratis = empresa.getPlano() == Plano.GRATUITO && !empresa.gratisVencido(agora);
            Instant base = aindaNoGratis ? empresa.getGratisAte() : agora;
            empresa.setGratisAte(base.plus(Duration.ofDays(diasGratis)));
        } else {
            empresa.setGratisAte(null);
        }
        empresa.setPlano(plano);
        empresaRepository.save(empresa);

        log.info("[admin {}] empresa {} ({}) agora no plano {}{}", admin.getEmail(), empresa.getId(),
                empresa.getResponsavel().getEmail(), plano,
                plano == Plano.GRATUITO ? " até " + empresa.getGratisAte() : "");
        return AdminDTO.EmpresaAdmin.de(empresa, agora, fotoRepository.idsDaGaleria(empresa.getId()));
    }

    /**
     * Encerra agora o período grátis: o prazo passa a ser este momento e o anúncio sai do site
     * até a empresa escolher Normal ou Patrocinado (como quando o prazo acaba sozinho).
     */
    @Transactional
    public AdminDTO.EmpresaAdmin encerrarGratis(Usuario admin, Long empresaId) {
        exigirAdmin(admin);
        Empresa empresa = empresaRepository.findById(empresaId)
                .orElseThrow(() -> new NaoEncontradoException("Empresa não encontrada."));
        Instant agora = clock.instant();
        if (empresa.getPlano() != Plano.GRATUITO || empresa.gratisVencido(agora)) {
            throw new RegraNegocioException("Esta empresa não está no período grátis.");
        }
        empresa.setGratisAte(agora);
        empresaRepository.save(empresa);

        log.info("[admin {}] empresa {} ({}) teve o período grátis encerrado", admin.getEmail(), empresa.getId(),
                empresa.getResponsavel().getEmail());
        return AdminDTO.EmpresaAdmin.de(empresa, agora, fotoRepository.idsDaGaleria(empresa.getId()));
    }

    // ---------- pessoas e contas ----------

    @Transactional(readOnly = true)
    public PaginaDTO<AdminDTO.PessoaAdmin> pessoas(Usuario admin, String busca, int pagina) {
        exigirAdmin(admin);
        Page<Usuario> resultado = usuarioRepository.buscarParaAdmin(TipoPerfil.USUARIO, padrao(busca), paginaPedida(pagina));
        return pagina(resultado, AdminDTO.PessoaAdmin::de);
    }

    /**
     * Suspende (some do site, sessões encerradas, o login é recusado) ou reativa uma conta de pessoa ou empresa.
     * A conta de administrador não pode ser suspensa. Devolve a nova situação (ATIVA ou SUSPENSA).
     */
    @Transactional
    public String suspender(Usuario admin, Long usuarioId, boolean suspensa) {
        exigirAdmin(admin);
        Usuario conta = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new NaoEncontradoException("Conta não encontrada."));
        if (conta.getTipoPerfil() == TipoPerfil.ADMIN) {
            throw new RegraNegocioException("A conta de administrador não pode ser suspensa.");
        }
        conta.setSuspensa(suspensa);
        conta.setAtivo(!suspensa); // reativar também desfaz uma inativação feita pelo próprio dono
        usuarioRepository.save(conta);
        if (suspensa) {
            sessaoService.encerrarTodas(conta);
            // suspender a empresa é uma decisão sobre as denúncias dela: ficam resolvidas
            if (conta.getTipoPerfil() == TipoPerfil.EMPRESA) {
                empresaRepository.buscarDoResponsavel(conta.getId())
                        .ifPresent(e -> denunciaEmpresaRepository.resolverDaEmpresa(e.getId()));
            }
        }

        log.info("[admin {}] conta {} ({}) {}", admin.getEmail(), conta.getId(), conta.getEmail(),
                suspensa ? "suspensa" : "reativada");
        return AdminDTO.situacao(conta);
    }

    // ---------- avaliações e denúncias ----------

    @Transactional(readOnly = true)
    public PaginaDTO<AdminDTO.AvaliacaoAdmin> avaliacoes(Usuario admin, boolean somenteOcultas, int pagina) {
        exigirAdmin(admin);
        Page<Avaliacao> resultado = avaliacaoRepository.listarParaAdmin(somenteOcultas, paginaPedida(pagina));
        Map<Long, Long> pendentes = pendentesPorAvaliacao(resultado.getContent().stream().map(Avaliacao::getId).toList());
        return pagina(resultado, a -> AdminDTO.AvaliacaoAdmin.de(a, pendentes.getOrDefault(a.getId(), 0L)));
    }

    /** Avaliações com denúncia pendente (a da denúncia mais recente primeiro), cada uma com as suas denúncias. */
    @Transactional(readOnly = true)
    public PaginaDTO<AdminDTO.AvaliacaoDenunciada> denuncias(Usuario admin, int pagina) {
        exigirAdmin(admin);
        Page<Long> ids = denunciaRepository.avaliacoesComPendentes(paginaPedida(pagina));
        if (ids.isEmpty()) return pagina(ids, id -> null);

        Map<Long, Avaliacao> avaliacoes = avaliacaoRepository.buscarComDetalhes(ids.getContent()).stream()
                .collect(Collectors.toMap(Avaliacao::getId, Function.identity()));
        Map<Long, List<AdminDTO.DenunciaAdmin>> porAvaliacao = new HashMap<>();
        for (Denuncia d : denunciaRepository.pendentesDas(ids.getContent())) {
            porAvaliacao.computeIfAbsent(d.getAvaliacao().getId(), k -> new ArrayList<>()).add(AdminDTO.DenunciaAdmin.de(d));
        }
        return pagina(ids, id -> {
            List<AdminDTO.DenunciaAdmin> lista = porAvaliacao.getOrDefault(id, List.of());
            return new AdminDTO.AvaliacaoDenunciada(AdminDTO.AvaliacaoAdmin.de(avaliacoes.get(id), lista.size()), lista);
        });
    }

    /**
     * Oculta (true) ou mostra de novo (false) uma avaliação. As duas decisões resolvem as denúncias pendentes dela:
     * ocultar = a denúncia procede; mostrar/manter = a avaliação fica.
     */
    @Transactional
    public AdminDTO.AvaliacaoAdmin ocultar(Usuario admin, Long avaliacaoId, boolean oculta) {
        exigirAdmin(admin);
        Avaliacao avaliacao = avaliacaoRepository.findById(avaliacaoId)
                .orElseThrow(() -> new NaoEncontradoException("Avaliação não encontrada."));
        avaliacao.setOculta(oculta);
        avaliacaoRepository.save(avaliacao);
        int resolvidas = denunciaRepository.resolverDaAvaliacao(avaliacaoId);

        log.info("[admin {}] avaliação {} da empresa {} {} ({} denúncia(s) resolvida(s))", admin.getEmail(), avaliacaoId,
                avaliacao.getEmpresa().getId(), oculta ? "ocultada" : "mantida visível", resolvidas);
        Avaliacao atualizada = avaliacaoRepository.buscarComDetalhes(List.of(avaliacaoId)).get(0);
        return AdminDTO.AvaliacaoAdmin.de(atualizada, 0);
    }

    // ---------- denúncias de empresas ----------

    /** Empresas com denúncia pendente (a da denúncia mais recente primeiro), com logo, fotos e as denúncias. */
    @Transactional(readOnly = true)
    public PaginaDTO<AdminDTO.EmpresaDenunciada> denunciasEmpresas(Usuario admin, int pagina) {
        exigirAdmin(admin);
        Instant agora = clock.instant();
        Page<Long> ids = denunciaEmpresaRepository.empresasComPendentes(paginaPedida(pagina));
        if (ids.isEmpty()) return pagina(ids, id -> null);

        Map<Long, Empresa> porId = empresaRepository.buscarComDonos(ids.getContent()).stream()
                .collect(Collectors.toMap(Empresa::getId, Function.identity()));
        Map<Long, List<Long>> galerias = galerias(ids.getContent());
        Map<Long, List<AdminDTO.DenunciaEmpresaAdmin>> denuncias = new HashMap<>();
        for (DenunciaEmpresa d : denunciaEmpresaRepository.pendentesDas(ids.getContent())) {
            denuncias.computeIfAbsent(d.getEmpresa().getId(), k -> new ArrayList<>()).add(AdminDTO.DenunciaEmpresaAdmin.de(d));
        }
        return pagina(ids, id -> new AdminDTO.EmpresaDenunciada(
                AdminDTO.EmpresaAdmin.de(porId.get(id), agora, galerias.getOrDefault(id, List.of())),
                denuncias.getOrDefault(id, List.of())));
    }

    /**
     * Encerra as denúncias pendentes de uma empresa sem mudar nada nela (estava tudo certo,
     * ou o admin já removeu a foto imprópria). Devolve quantas foram encerradas.
     */
    @Transactional
    public int encerrarDenunciasEmpresa(Usuario admin, Long empresaId) {
        exigirAdmin(admin);
        if (!empresaRepository.existsById(empresaId)) throw new NaoEncontradoException("Empresa não encontrada.");
        int encerradas = denunciaEmpresaRepository.resolverDaEmpresa(empresaId);
        log.info("[admin {}] {} denúncia(s) da empresa {} encerrada(s)", admin.getEmail(), encerradas, empresaId);
        return encerradas;
    }

    // ---------- auxiliares ----------

    /** Ids das fotos da galeria de cada empresa (sem carregar as imagens). */
    private Map<Long, List<Long>> galerias(List<Long> empresaIds) {
        if (empresaIds.isEmpty()) return Map.of();
        Map<Long, List<Long>> mapa = new HashMap<>();
        fotoRepository.galeriasDe(empresaIds)
                .forEach(f -> mapa.computeIfAbsent(f.getEmpresaId(), k -> new ArrayList<>()).add(f.getFotoId()));
        return mapa;
    }

    private Map<Long, Long> pendentesPorAvaliacao(List<Long> ids) {
        if (ids.isEmpty()) return Map.of();
        return denunciaRepository.contarPendentes(ids).stream()
                .collect(Collectors.toMap(DenunciaRepository.PendentesPorAvaliacao::getAvaliacaoId,
                        DenunciaRepository.PendentesPorAvaliacao::getTotal));
    }

    /** "%texto%" em minúsculas. Os curingas do LIKE (%, _ e \) digitados são descartados. */
    static String padrao(String busca) {
        String texto = busca == null ? "" : busca.trim().toLowerCase(Locale.ROOT).replaceAll("[%_\\\\]", "");
        if (texto.length() > 100) texto = texto.substring(0, 100);
        return "%" + texto + "%";
    }

    private static PageRequest paginaPedida(int pagina) {
        if (pagina < 0) throw new RegraNegocioException("Página inválida.");
        Paginas.exigirDeslocamentoValido(pagina, TAMANHO_PAGINA);
        return PageRequest.of(pagina, TAMANHO_PAGINA);
    }

    private static <E, D> PaginaDTO<D> pagina(Page<E> resultado, Function<E, D> converter) {
        return new PaginaDTO<>(resultado.getContent().stream().map(converter).toList(),
                resultado.getNumber(), resultado.getSize(), resultado.getTotalElements(), resultado.getTotalPages());
    }
}
