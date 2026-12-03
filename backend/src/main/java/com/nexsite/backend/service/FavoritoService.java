package com.nexsite.backend.service;

import com.nexsite.backend.exception.AcessoNegadoException;
import com.nexsite.backend.exception.NaoEncontradoException;
import com.nexsite.backend.model.Favorito;
import com.nexsite.backend.model.TipoPerfil;
import com.nexsite.backend.model.Usuario;
import com.nexsite.backend.repository.EmpresaRepository;
import com.nexsite.backend.repository.FavoritoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class FavoritoService {

    private final FavoritoRepository favoritoRepository;
    private final EmpresaRepository empresaRepository;

    public FavoritoService(FavoritoRepository favoritoRepository, EmpresaRepository empresaRepository) {
        this.favoritoRepository = favoritoRepository;
        this.empresaRepository = empresaRepository;
    }

    /** Ids das favoritas do usuário. Conta de empresa não favorita nada: devolve lista vazia (sem erro). */
    @Transactional(readOnly = true)
    public List<Long> ids(Usuario usuario) {
        if (usuario.getTipoPerfil() != TipoPerfil.USUARIO) return List.of();
        return favoritoRepository.idsDasEmpresas(usuario.getId());
    }

    /** Favorita a empresa. Pode repetir à vontade: se já era favorita, continua sendo (sem erro). */
    @Transactional
    public void adicionar(Usuario usuario, Long empresaId) {
        exigirContaDeUsuario(usuario);
        // empresa fora do site (conta inativa ou grátis vencido) não pode ser favoritada
        if (!empresaRepository.existeVisivel(empresaId)) {
            throw new NaoEncontradoException("Empresa não encontrada.");
        }
        if (!favoritoRepository.jaFavoritou(usuario.getId(), empresaId)) {
            favoritoRepository.save(new Favorito(usuario, empresaRepository.getReferenceById(empresaId)));
        }
    }

    /** Desfavorita. Se não era favorita, não há o que fazer (e não é erro). Vale até para empresa fora do site. */
    @Transactional
    public void remover(Usuario usuario, Long empresaId) {
        exigirContaDeUsuario(usuario);
        exigirEmpresa(empresaId);
        favoritoRepository.remover(usuario.getId(), empresaId);
    }

    private static void exigirContaDeUsuario(Usuario usuario) {
        if (usuario.getTipoPerfil() != TipoPerfil.USUARIO) {
            throw new AcessoNegadoException("Apenas contas de usuário podem favoritar empresas.");
        }
    }

    private void exigirEmpresa(Long empresaId) {
        if (!empresaRepository.existsById(empresaId)) {
            throw new NaoEncontradoException("Empresa não encontrada.");
        }
    }
}
