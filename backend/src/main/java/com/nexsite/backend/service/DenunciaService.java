package com.nexsite.backend.service;

import com.nexsite.backend.dto.DenunciaEmpresaRequestDTO;
import com.nexsite.backend.dto.DenunciaRequestDTO;
import com.nexsite.backend.exception.AcessoNegadoException;
import com.nexsite.backend.exception.NaoEncontradoException;
import com.nexsite.backend.exception.RegraNegocioException;
import com.nexsite.backend.model.Avaliacao;
import com.nexsite.backend.model.Denuncia;
import com.nexsite.backend.model.DenunciaEmpresa;
import com.nexsite.backend.model.Empresa;
import com.nexsite.backend.model.TipoPerfil;
import com.nexsite.backend.model.Usuario;
import com.nexsite.backend.repository.AvaliacaoRepository;
import com.nexsite.backend.repository.DenunciaEmpresaRepository;
import com.nexsite.backend.repository.DenunciaRepository;
import com.nexsite.backend.repository.EmpresaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;

/**
 * Denunciar uma avaliação ou uma empresa. Avaliação: pode qualquer pessoa ou empresa logada (inclusive a empresa avaliada),
 * menos o próprio autor. Uma denúncia por conta em cada avaliação. Quem decide é o admin (AdminService).
 */
@Service
public class DenunciaService {

    public static final String JA_DENUNCIOU = "Você já denunciou esta avaliação.";

    public static final String JA_DENUNCIOU_EMPRESA = "Você já denunciou esta empresa.";

    private final DenunciaRepository denunciaRepository;
    private final DenunciaEmpresaRepository denunciaEmpresaRepository;
    private final AvaliacaoRepository avaliacaoRepository;
    private final EmpresaRepository empresaRepository;
    private final Clock clock;

    public DenunciaService(DenunciaRepository denunciaRepository, DenunciaEmpresaRepository denunciaEmpresaRepository,
                           AvaliacaoRepository avaliacaoRepository, EmpresaRepository empresaRepository, Clock clock) {
        this.denunciaRepository = denunciaRepository;
        this.denunciaEmpresaRepository = denunciaEmpresaRepository;
        this.avaliacaoRepository = avaliacaoRepository;
        this.empresaRepository = empresaRepository;
        this.clock = clock;
    }

    @Transactional
    public void denunciar(Long avaliacaoId, Usuario quem, DenunciaRequestDTO pedido) {
        if (quem.getTipoPerfil() == TipoPerfil.ADMIN) {
            throw new AcessoNegadoException("O administrador modera pela área de administração.");
        }
        // Avaliação já oculta, ou de empresa fora do site, conta como inexistente (ninguém a vê para denunciar)
        Avaliacao avaliacao = avaliacaoRepository.findById(avaliacaoId)
                .filter(a -> !a.isOculta())
                .filter(a -> empresaRepository.existeVisivel(a.getEmpresa().getId()))
                .orElseThrow(() -> new NaoEncontradoException("Avaliação não encontrada."));

        if (avaliacao.getAutor().getId().equals(quem.getId())) {
            throw new RegraNegocioException("Você não pode denunciar a sua própria avaliação.");
        }
        if (denunciaRepository.jaDenunciou(avaliacaoId, quem.getId())) {
            throw new RegraNegocioException(JA_DENUNCIOU);
        }
        // flush: dois envios ao mesmo tempo esbarram na UNIQUE aqui, e o GlobalExceptionHandler responde JA_DENUNCIOU
        denunciaRepository.saveAndFlush(new Denuncia(avaliacao, quem, pedido.getMotivo(), limpar(pedido.getDetalhe()), clock.instant()));
    }

    /**
     * CR-19: quais avaliações desta empresa a conta logada já denunciou, para o perfil mostrar "Denunciada"
     * no lugar do botão depois de recarregar. O admin não denuncia, então a lista dele é sempre vazia.
     */
    @Transactional(readOnly = true)
    public List<Long> avaliacoesDenunciadasPor(Long empresaId, Usuario quem) {
        if (quem.getTipoPerfil() == TipoPerfil.ADMIN) return List.of();
        return denunciaRepository.avaliacoesDenunciadasPor(empresaId, quem.getId());
    }

    /**
     * Denunciar uma empresa (foto, nome, categoria...). Pode qualquer pessoa ou empresa logada, menos a própria.
     * Uma denúncia pendente por conta em cada empresa: depois que o admin decide, dá para denunciar de novo.
     */
    @Transactional
    public void denunciarEmpresa(Long empresaId, Usuario quem, DenunciaEmpresaRequestDTO pedido) {
        if (quem.getTipoPerfil() == TipoPerfil.ADMIN) {
            throw new AcessoNegadoException("O administrador modera pela área de administração.");
        }
        Empresa empresa = empresaRepository.buscarVisivel(empresaId)
                .orElseThrow(() -> new NaoEncontradoException("Empresa não encontrada."));
        if (empresa.getResponsavel().getId().equals(quem.getId())) {
            throw new RegraNegocioException("Você não pode denunciar a sua própria empresa.");
        }
        // trava a linha da empresa: dois envios ao mesmo tempo não criam duas denúncias pendentes da mesma conta
        empresaRepository.travar(empresaId);
        if (denunciaEmpresaRepository.temPendente(empresaId, quem.getId())) {
            throw new RegraNegocioException(JA_DENUNCIOU_EMPRESA);
        }
        denunciaEmpresaRepository.save(new DenunciaEmpresa(empresa, quem, pedido.getMotivo(), limpar(pedido.getDetalhe()), clock.instant()));
    }

    private static String limpar(String detalhe) {
        String texto = detalhe == null ? "" : detalhe.trim();
        return texto.isEmpty() ? null : texto;
    }
}
