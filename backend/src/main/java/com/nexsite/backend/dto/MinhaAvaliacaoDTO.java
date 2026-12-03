package com.nexsite.backend.dto;

import com.nexsite.backend.model.Avaliacao;

/** Uma avaliação na página "Minha conta": a pessoa vê qual empresa avaliou, a nota e o comentário. */
public record MinhaAvaliacaoDTO(
        Long id,
        Long empresaId,
        String empresaNome,
        int nota,
        String comentario,
        String criadoEm,
        boolean editada,
        boolean oculta   // escondida pela moderação (só o próprio autor chega a ver uma assim)
) {
    public static MinhaAvaliacaoDTO de(Avaliacao a) {
        return new MinhaAvaliacaoDTO(
                a.getId(),
                a.getEmpresa().getId(),
                a.getEmpresa().getResponsavel().getNome(),
                a.getNota(),
                a.getComentario(),
                a.getCriadoEm().toString(),
                !a.getAtualizadoEm().equals(a.getCriadoEm()),
                a.isOculta()
        );
    }
}
