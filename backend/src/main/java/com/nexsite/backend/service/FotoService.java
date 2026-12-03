package com.nexsite.backend.service;

import com.nexsite.backend.dto.MinhasFotosDTO;
import com.nexsite.backend.exception.AcessoNegadoException;
import com.nexsite.backend.exception.NaoEncontradoException;
import com.nexsite.backend.exception.RegraNegocioException;
import com.nexsite.backend.model.Empresa;
import com.nexsite.backend.model.FotoEmpresa;
import com.nexsite.backend.model.TipoPerfil;
import com.nexsite.backend.model.Usuario;
import com.nexsite.backend.repository.EmpresaRepository;
import com.nexsite.backend.repository.FotoEmpresaRepository;
import com.nexsite.backend.util.ImagemUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.Clock;
import java.util.Optional;

/**
 * Logo e galeria (até 6 fotos) da empresa logada. Toda imagem passa pelo ImagemUtil (confere e regrava)
 * antes de ir para o banco. As imagens são públicas só enquanto a empresa aparece no site.
 */
@Service
public class FotoService {

    private static final Logger log = LoggerFactory.getLogger(FotoService.class);

    public static final int MAX_FOTOS = 6;
    static final int LADO_LOGO = 400;
    static final int LADO_FOTO = 1600;

    private final FotoEmpresaRepository fotoRepository;
    private final EmpresaRepository empresaRepository;
    private final Clock clock;

    public FotoService(FotoEmpresaRepository fotoRepository, EmpresaRepository empresaRepository, Clock clock) {
        this.fotoRepository = fotoRepository;
        this.empresaRepository = empresaRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public MinhasFotosDTO minhas(Usuario usuario) {
        return montar(empresaDoUsuario(usuario).getId());
    }

    /** Envia ou troca o logo (o anterior é apagado). */
    @Transactional
    public MinhasFotosDTO enviarLogo(Usuario usuario, MultipartFile arquivo) {
        Empresa empresa = empresaDoUsuario(usuario);
        ImagemUtil.Imagem imagem = ImagemUtil.processar(bytes(arquivo), LADO_LOGO);
        empresaRepository.travar(empresa.getId()); // dois envios ao mesmo tempo não deixam dois logos
        fotoRepository.apagarLogo(empresa.getId());
        salvar(empresa, true, imagem);
        return montar(empresa.getId());
    }

    @Transactional
    public MinhasFotosDTO removerLogo(Usuario usuario) {
        Empresa empresa = empresaDoUsuario(usuario);
        fotoRepository.apagarLogo(empresa.getId());
        return montar(empresa.getId());
    }

    @Transactional
    public MinhasFotosDTO adicionarFoto(Usuario usuario, MultipartFile arquivo) {
        Empresa empresa = empresaDoUsuario(usuario);
        // trava a linha da empresa: dois envios ao mesmo tempo não passam juntos do limite de 6
        empresaRepository.travar(empresa.getId());
        if (fotoRepository.contarGaleria(empresa.getId()) >= MAX_FOTOS) {
            throw new RegraNegocioException("Você já tem " + MAX_FOTOS + " fotos. Remova uma para adicionar outra.");
        }
        salvar(empresa, false, ImagemUtil.processar(bytes(arquivo), LADO_FOTO));
        return montar(empresa.getId());
    }

    /** Remove uma foto da galeria da própria empresa. Foto de outra empresa (ou o logo) conta como inexistente. */
    @Transactional
    public MinhasFotosDTO removerFoto(Usuario usuario, Long fotoId) {
        Empresa empresa = empresaDoUsuario(usuario);
        var dono = fotoRepository.donoDa(fotoId)
                .filter(d -> d.getEmpresaId().equals(empresa.getId()) && !d.getLogo())
                .orElseThrow(() -> new NaoEncontradoException("Foto não encontrada."));
        fotoRepository.deleteById(dono.getFotoId());
        return montar(empresa.getId());
    }

    /** A imagem pública (GET /api/fotos/{id}). Empresa fora do site: 404. */
    @Transactional(readOnly = true)
    public Optional<FotoEmpresa> publica(Long fotoId) {
        return fotoRepository.buscarPublica(fotoId);
    }

    /** O admin remove uma imagem imprópria (logo ou foto) de qualquer empresa. */
    @Transactional
    public void removerPeloAdmin(Usuario admin, Long fotoId) {
        AdminService.exigirAdmin(admin);
        var dono = fotoRepository.donoDa(fotoId).orElseThrow(() -> new NaoEncontradoException("Foto não encontrada."));
        fotoRepository.deleteById(fotoId);
        log.info("[admin {}] {} {} da empresa {} removido(a)", admin.getEmail(), dono.getLogo() ? "logo" : "foto", fotoId, dono.getEmpresaId());
    }

    // ---------- auxiliares ----------

    private void salvar(Empresa empresa, boolean logo, ImagemUtil.Imagem imagem) {
        fotoRepository.save(new FotoEmpresa(empresa, logo, imagem.contentType(), imagem.bytes(),
                imagem.largura(), imagem.altura(), clock.instant()));
    }

    private MinhasFotosDTO montar(Long empresaId) {
        fotoRepository.flush();
        return new MinhasFotosDTO(fotoRepository.idDoLogo(empresaId).orElse(null), fotoRepository.idsDaGaleria(empresaId), MAX_FOTOS);
    }

    private static byte[] bytes(MultipartFile arquivo) {
        if (arquivo == null || arquivo.isEmpty()) throw new RegraNegocioException("Escolha uma imagem.");
        if (arquivo.getSize() > ImagemUtil.TAMANHO_MAXIMO) throw new RegraNegocioException("A imagem pode ter no máximo 2 MB.");
        try {
            return arquivo.getBytes();
        } catch (IOException e) {
            throw new RegraNegocioException("Não foi possível receber a imagem. Tente de novo.");
        }
    }

    private Empresa empresaDoUsuario(Usuario usuario) {
        if (usuario.getTipoPerfil() != TipoPerfil.EMPRESA) {
            throw new AcessoNegadoException("Apenas contas de empresa têm fotos.");
        }
        return empresaRepository.buscarDoResponsavel(usuario.getId())
                .orElseThrow(() -> new NaoEncontradoException("Empresa não encontrada."));
    }
}
