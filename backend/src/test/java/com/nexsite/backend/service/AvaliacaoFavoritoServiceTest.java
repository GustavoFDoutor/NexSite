package com.nexsite.backend.service;

import com.nexsite.backend.dto.AvaliacaoDTO;
import com.nexsite.backend.dto.AvaliacaoRequestDTO;
import com.nexsite.backend.exception.AcessoNegadoException;
import com.nexsite.backend.exception.NaoEncontradoException;
import com.nexsite.backend.model.Avaliacao;
import com.nexsite.backend.model.Empresa;
import com.nexsite.backend.model.Favorito;
import com.nexsite.backend.model.Usuario;
import com.nexsite.backend.repository.AvaliacaoRepository;
import com.nexsite.backend.repository.EmpresaRepository;
import com.nexsite.backend.repository.FavoritoRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Testes unitários das regras de avaliação e de favoritos (repositórios simulados). */
@DisplayName("Unitário: AvaliacaoService e FavoritoService")
class AvaliacaoFavoritoServiceTest {

    private final Usuario maria = Contas.pessoa(1);
    private final Usuario dono = Contas.contaEmpresa(2);
    private final Empresa empresa = Contas.empresaDe(dono, 10);

    private static AvaliacaoRequestDTO pedido(int nota, String comentario) {
        AvaliacaoRequestDTO p = new AvaliacaoRequestDTO();
        p.setNota(nota);
        p.setComentario(comentario);
        return p;
    }

    @Nested
    @DisplayName("avaliações")
    @ExtendWith(MockitoExtension.class)
    class Avaliacoes {

        @Mock AvaliacaoRepository avaliacoes;
        @Mock EmpresaRepository empresas;
        @InjectMocks AvaliacaoService servico;

        @Test
        @DisplayName("primeira avaliação: cria, com comentário sem espaços e autor abreviado")
        void criaAvaliacao() {
            when(empresas.buscarVisivel(10L)).thenReturn(Optional.of(empresa));
            when(avaliacoes.buscarDoAutor(10L, 1L)).thenReturn(Optional.empty());
            when(avaliacoes.save(any(Avaliacao.class))).thenAnswer(i -> i.getArgument(0));

            AvaliacaoDTO dto = servico.salvar(10L, maria, pedido(5, "  Ótimo atendimento  "));

            assertThat(dto.nota()).isEqualTo(5);
            assertThat(dto.comentario()).isEqualTo("Ótimo atendimento");
            assertThat(dto.autor()).isEqualTo("Maria S.");
            assertThat(dto.editada()).isFalse();
        }

        @Test
        @DisplayName("comentário só com espaços vira nulo")
        void comentarioVazio() {
            when(empresas.buscarVisivel(10L)).thenReturn(Optional.of(empresa));
            when(avaliacoes.buscarDoAutor(10L, 1L)).thenReturn(Optional.empty());
            when(avaliacoes.save(any(Avaliacao.class))).thenAnswer(i -> i.getArgument(0));

            assertThat(servico.salvar(10L, maria, pedido(3, "   ")).comentario()).isNull();
        }

        @Test
        @DisplayName("segunda avaliação da mesma pessoa: atualiza a existente (uma por pessoa)")
        void atualizaExistente() throws InterruptedException {
            Avaliacao existente = new Avaliacao(empresa, maria, 2, "ruim");
            when(empresas.buscarVisivel(10L)).thenReturn(Optional.of(empresa));
            when(avaliacoes.buscarDoAutor(10L, 1L)).thenReturn(Optional.of(existente));
            when(avaliacoes.save(any(Avaliacao.class))).thenAnswer(i -> i.getArgument(0));
            Thread.sleep(2); // garante horário de edição diferente do de criação

            servico.salvar(10L, maria, pedido(4, "melhorou"));

            ArgumentCaptor<Avaliacao> salva = ArgumentCaptor.forClass(Avaliacao.class);
            verify(avaliacoes).save(salva.capture());
            assertThat(salva.getValue()).isSameAs(existente);
            assertThat(existente.getNota()).isEqualTo(4);
            assertThat(AvaliacaoDTO.de(existente).editada()).isTrue();
        }

        @Test
        @DisplayName("conta de empresa não pode avaliar (403)")
        void empresaNaoAvalia() {
            assertThatThrownBy(() -> servico.salvar(10L, dono, pedido(5, null)))
                    .isInstanceOf(AcessoNegadoException.class);
            verifyNoInteractions(avaliacoes);
        }

        @Test
        @DisplayName("avaliar empresa inexistente dá 404")
        void empresaInexistente() {
            when(empresas.buscarVisivel(99L)).thenReturn(Optional.empty());
            assertThatThrownBy(() -> servico.salvar(99L, maria, pedido(5, null)))
                    .isInstanceOf(NaoEncontradoException.class);
        }

        @Test
        @DisplayName("excluir quando não há avaliação não é erro")
        void excluirSemAvaliacao() {
            when(empresas.existeVisivel(10L)).thenReturn(true);
            when(avaliacoes.buscarDoAutor(10L, 1L)).thenReturn(Optional.empty());
            servico.excluir(10L, maria);
            verify(avaliacoes, never()).delete(any());
        }
    }

    @Nested
    @DisplayName("favoritos")
    @ExtendWith(MockitoExtension.class)
    class Favoritos {

        @Mock FavoritoRepository favoritos;
        @Mock EmpresaRepository empresas;
        @InjectMocks FavoritoService servico;

        @Test
        void favorita() {
            when(empresas.existeVisivel(10L)).thenReturn(true);
            when(favoritos.jaFavoritou(1L, 10L)).thenReturn(false);
            when(empresas.getReferenceById(10L)).thenReturn(empresa);

            servico.adicionar(maria, 10L);
            verify(favoritos).save(any(Favorito.class));
        }

        @Test
        @DisplayName("favoritar de novo não duplica (e não é erro)")
        void favoritarDeNovo() {
            when(empresas.existeVisivel(10L)).thenReturn(true);
            when(favoritos.jaFavoritou(1L, 10L)).thenReturn(true);

            servico.adicionar(maria, 10L);
            verify(favoritos, never()).save(any());
        }

        @Test
        @DisplayName("conta de empresa não favorita (403) e sua lista é vazia")
        void empresaNaoFavorita() {
            assertThatThrownBy(() -> servico.adicionar(dono, 10L)).isInstanceOf(AcessoNegadoException.class);
            assertThat(servico.ids(dono)).isEmpty();
            verifyNoInteractions(favoritos);
        }

        @Test
        void favoritarEmpresaInexistente() {
            when(empresas.existeVisivel(99L)).thenReturn(false);
            assertThatThrownBy(() -> servico.adicionar(maria, 99L)).isInstanceOf(NaoEncontradoException.class);
        }

        @Test
        void listaIds() {
            when(favoritos.idsDasEmpresas(1L)).thenReturn(List.of(10L, 11L));
            assertThat(servico.ids(maria)).containsExactly(10L, 11L);
        }
    }
}
