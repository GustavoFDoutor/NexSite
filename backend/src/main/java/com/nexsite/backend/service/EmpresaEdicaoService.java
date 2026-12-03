package com.nexsite.backend.service;

import com.nexsite.backend.dto.EmpresaEdicaoDTO;
import com.nexsite.backend.dto.MinhaEmpresaDTO;
import com.nexsite.backend.exception.AcessoNegadoException;
import com.nexsite.backend.exception.NaoEncontradoException;
import com.nexsite.backend.exception.RegraNegocioException;
import com.nexsite.backend.model.Empresa;
import com.nexsite.backend.model.Plano;
import com.nexsite.backend.model.TipoPerfil;
import com.nexsite.backend.model.Usuario;
import com.nexsite.backend.repository.EmpresaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

/**
 * Edição da empresa pelo próprio dono (dados do anúncio e plano).
 *
 * SEGURANÇA: a empresa é descoberta pelo USUÁRIO LOGADO (token), nunca por um id vindo do pedido.
 * Por isso uma conta jamais consegue editar a empresa de outra.
 */
@Service
public class EmpresaEdicaoService {

    private final EmpresaRepository empresaRepository;
    private final Clock clock;

    public EmpresaEdicaoService(EmpresaRepository empresaRepository, Clock clock) {
        this.empresaRepository = empresaRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public MinhaEmpresaDTO minha(Usuario usuario) {
        return MinhaEmpresaDTO.de(empresaDoUsuario(usuario), clock.instant());
    }

    @Transactional
    public MinhaEmpresaDTO atualizar(Usuario usuario, EmpresaEdicaoDTO pedido) {
        Empresa empresa = empresaDoUsuario(usuario);

        // Valida TUDO antes de mexer em qualquer campo da empresa
        EmpresaDados dados = EmpresaDados.validar(
                pedido.getCategorias(), pedido.getTipoEmpresa(), pedido.getEstado(), pedido.getCidade(),
                pedido.getPrecoMin(), pedido.getPrecoMax(), pedido.getDescricao(), pedido.getSite(), pedido.getTelefone());

        dados.aplicarEm(empresa);
        empresa.getResponsavel().setNome(pedido.getNome().trim()); // o nome da empresa é o nome da conta
        return MinhaEmpresaDTO.de(empresaRepository.save(empresa), clock.instant());
    }

    /**
     * Troca o plano (Normal ou Patrocinado). Por enquanto sem pagamento: a própria empresa escolhe.
     * O gratuito só existe no começo; não dá para voltar para ele.
     */
    @Transactional
    public MinhaEmpresaDTO trocarPlano(Usuario usuario, Plano plano) {
        if (plano == Plano.GRATUITO) {
            throw new RegraNegocioException("O plano gratuito só vale no começo. Escolha Normal ou Patrocinado.");
        }
        Empresa empresa = empresaDoUsuario(usuario);
        empresa.setPlano(plano);
        empresa.setGratisAte(null);
        return MinhaEmpresaDTO.de(empresaRepository.save(empresa), clock.instant());
    }

    private Empresa empresaDoUsuario(Usuario usuario) {
        if (usuario.getTipoPerfil() != TipoPerfil.EMPRESA) {
            throw new AcessoNegadoException("Apenas contas de empresa podem editar uma empresa.");
        }
        return empresaRepository.buscarDoResponsavel(usuario.getId())
                .orElseThrow(() -> new NaoEncontradoException("Empresa não encontrada."));
    }
}
