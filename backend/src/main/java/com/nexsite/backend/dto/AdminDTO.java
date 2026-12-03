package com.nexsite.backend.dto;

import com.nexsite.backend.model.Avaliacao;
import com.nexsite.backend.model.Denuncia;
import com.nexsite.backend.model.DenunciaEmpresa;
import com.nexsite.backend.model.Empresa;
import com.nexsite.backend.model.Plano;
import com.nexsite.backend.model.Usuario;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Respostas da área do administrador (/api/admin). Ficam juntas porque só o painel admin.html as usa.
 * Aqui o admin vê dados que o público não vê (e-mail, nome completo), por isso nunca são usadas fora de /api/admin.
 */
public final class AdminDTO {

    private AdminDTO() {}

    /** Situação de uma conta: ATIVA, INATIVA (o próprio dono inativou; volta ao entrar) ou SUSPENSA (pelo admin). */
    public static String situacao(Usuario u) {
        if (u.isSuspensa()) return "SUSPENSA";
        return u.isAtivo() ? "ATIVA" : "INATIVA";
    }

    /** Números do topo do painel. */
    public record Resumo(
            Map<String, Long> empresasPorPlano, // {"GRATUITO": 3, "NORMAL": 10, "PATROCINADO": 2}
            long empresasNoSite,
            long gratisAcabandoEm7Dias,
            long gratisVencidos,
            long pessoas,
            long pessoasInativas,
            long contasSuspensas,
            long avaliacoes,
            long avaliacoesOcultas,
            long denunciasPendentes,         // avaliações esperando decisão
            long denunciasEmpresasPendentes  // empresas esperando decisão
    ) {}

    public record EmpresaAdmin(
            Long id,
            Long usuarioId,
            String nome,
            String email,
            String cnpj,
            String cidade,
            String estado,
            String plano,
            String planoRotulo,
            String gratisAte,       // só no gratuito
            boolean gratisVencido,
            String situacao,        // da conta: ATIVA, INATIVA ou SUSPENSA
            boolean noSite,
            String criadoEm,
            Long logoId,            // imagens em GET /api/fotos/{id}; o admin pode remover (DELETE /api/admin/fotos/{id})
            List<Long> fotos        // galeria
    ) {
        public static EmpresaAdmin de(Empresa e, Instant agora, List<Long> fotos) {
            Usuario dono = e.getResponsavel();
            boolean vencido = e.gratisVencido(agora);
            return new EmpresaAdmin(e.getId(), dono.getId(), dono.getNome(), dono.getEmail(), e.getCnpj(),
                    e.getCidade(), e.getEstado().name(), e.getPlano().name(), e.getPlano().getRotulo(),
                    e.getPlano() == Plano.GRATUITO && e.getGratisAte() != null ? e.getGratisAte().toString() : null,
                    vencido, AdminDTO.situacao(dono), dono.isAtivo() && !vencido, e.getCriadoEm().toString(),
                    e.getLogoId(), fotos);
        }
    }

    public record PessoaAdmin(Long id, String nome, String email, String situacao) {
        public static PessoaAdmin de(Usuario u) {
            return new PessoaAdmin(u.getId(), u.getNome(), u.getEmail(), AdminDTO.situacao(u));
        }
    }

    public record AvaliacaoAdmin(
            Long id,
            Long empresaId,
            String empresaNome,
            Long autorId,
            String autorNome,
            String autorEmail,
            int nota,
            String comentario,
            String criadoEm,
            boolean editada,
            boolean oculta,
            long denunciasPendentes
    ) {
        public static AvaliacaoAdmin de(Avaliacao a, long denunciasPendentes) {
            return new AvaliacaoAdmin(a.getId(), a.getEmpresa().getId(), a.getEmpresa().getResponsavel().getNome(),
                    a.getAutor().getId(), a.getAutor().getNome(), a.getAutor().getEmail(),
                    a.getNota(), a.getComentario(), a.getCriadoEm().toString(),
                    !a.getAtualizadoEm().equals(a.getCriadoEm()), a.isOculta(), denunciasPendentes);
        }
    }

    public record DenunciaAdmin(Long id, String autorNome, String autorTipo, String motivo, String motivoRotulo,
                                String detalhe, String criadaEm) {
        public static DenunciaAdmin de(Denuncia d) {
            return new DenunciaAdmin(d.getId(), d.getAutor().getNome(), d.getAutor().getTipoPerfil().name(),
                    d.getMotivo().name(), d.getMotivo().getRotulo(), d.getDetalhe(), d.getCriadaEm().toString());
        }
    }

    public record DenunciaEmpresaAdmin(Long id, String autorNome, String autorTipo, String motivo, String motivoRotulo,
                                       String detalhe, String criadaEm) {
        public static DenunciaEmpresaAdmin de(DenunciaEmpresa d) {
            return new DenunciaEmpresaAdmin(d.getId(), d.getAutor().getNome(), d.getAutor().getTipoPerfil().name(),
                    d.getMotivo().name(), d.getMotivo().getRotulo(), d.getDetalhe(), d.getCriadaEm().toString());
        }
    }

    /** Uma empresa denunciada (com logo e fotos, para o admin conferir), com as denúncias pendentes dela. */
    public record EmpresaDenunciada(EmpresaAdmin empresa, List<DenunciaEmpresaAdmin> denuncias) {}

    /** Uma avaliação denunciada, com as denúncias pendentes dela (mais recentes primeiro). */
    public record AvaliacaoDenunciada(AvaliacaoAdmin avaliacao, List<DenunciaAdmin> denuncias) {}
}
