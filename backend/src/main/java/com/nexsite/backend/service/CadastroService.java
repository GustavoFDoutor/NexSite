package com.nexsite.backend.service;

import com.nexsite.backend.dto.CadastroDTO;
import com.nexsite.backend.exception.RegraNegocioException;
import com.nexsite.backend.model.Empresa;
import com.nexsite.backend.model.Plano;
import com.nexsite.backend.model.TipoPerfil;
import com.nexsite.backend.model.Usuario;
import com.nexsite.backend.repository.EmpresaRepository;
import com.nexsite.backend.repository.UsuarioRepository;
import com.nexsite.backend.util.CnpjValidator;
import com.nexsite.backend.util.NomeUtil;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;

@Service
public class CadastroService {

    private final UsuarioRepository usuarioRepository;
    private final EmpresaRepository empresaRepository;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;
    // Quanto dura o plano gratuito de uma empresa nova (PLANO_GRATIS_DIAS; padrão 30 dias)
    private final Duration periodoGratis;

    // O Spring injeta automaticamente as dependências aqui
    public CadastroService(UsuarioRepository usuarioRepository,
                           EmpresaRepository empresaRepository,
                           PasswordEncoder passwordEncoder,
                           Clock clock,
                           @Value("${nexsite.plano.gratis-dias:30}") int diasGratis) {
        this.usuarioRepository = usuarioRepository;
        this.empresaRepository = empresaRepository;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
        this.periodoGratis = Duration.ofDays(diasGratis);
    }

    // Se duas requisições simultâneas passarem pelas checagens abaixo com o mesmo e-mail/CNPJ,
    // o banco barra a segunda (UNIQUE) e o GlobalExceptionHandler devolve a mensagem de "já em uso".
    @Transactional
    public Usuario registrarConta(CadastroDTO dto) {

        // E-mail sempre minúsculo e sem espaços, para o login encontrar a mesma conta
        String email = dto.getEmail().trim().toLowerCase();
        // Administrador não se cadastra pelo site (a conta vem do .env: ADMIN_EMAIL / ADMIN_SENHA)
        if (dto.getTipoPerfil() == TipoPerfil.ADMIN) {
            throw new RegraNegocioException("Tipo de perfil inválido.");
        }
        boolean isEmpresa = dto.getTipoPerfil() == TipoPerfil.EMPRESA;

        // Pessoa: nome e sobrenome, só com letras. Nome de empresa é livre (pode ter números, &, etc.)
        String nome = NomeUtil.limpar(dto.getNome());
        if (!isEmpresa) {
            if (!NomeUtil.temSoLetras(nome)) {
                throw new RegraNegocioException("O nome deve ter apenas letras.");
            }
            if (!NomeUtil.ehNomeCompleto(nome)) {
                throw new RegraNegocioException("Informe o nome completo (nome e sobrenome).");
            }
            nome = NomeUtil.capitalizar(nome); // "carla mendes" -> "Carla Mendes" (com alguma maiúscula, fica como veio)
        }

        // Para empresa o CNPJ é obrigatório e precisa ter dígitos verificadores corretos;
        // para usuário comum ele é ignorado (fica null)
        String cnpj = null;
        EmpresaDados dados = null;
        if (isEmpresa) {
            cnpj = dto.getCnpj() == null ? "" : dto.getCnpj().trim();
            if (cnpj.isEmpty()) {
                throw new RegraNegocioException("O CNPJ é obrigatório para perfil empresarial.");
            }
            if (!CnpjValidator.isValido(cnpj)) {
                throw new RegraNegocioException("CNPJ inválido. Confira os números digitados.");
            }
            // categorias, tipo, local, preço, descrição e contatos: mesma regra da edição (EmpresaDados)
            dados = EmpresaDados.validar(dto.getCategorias(), dto.getTipoEmpresa(), dto.getEstado(), dto.getCidade(),
                    dto.getPrecoMin(), dto.getPrecoMax(), dto.getDescricao(), dto.getSite(), dto.getTelefone());
        }

        // 1. Verificação no PostgreSQL se o e-mail existe
        if (usuarioRepository.existsByEmail(email)) {
            throw new RegraNegocioException("Este e-mail já está em uso.");
        }

        // 2. Verificação no PostgreSQL se o CNPJ existe
        if (isEmpresa && empresaRepository.existsByCnpj(cnpj)) {
            throw new RegraNegocioException("Este CNPJ já está cadastrado.");
        }

        // 3. Hash BCrypt da senha (a senha original nunca é salva)
        String senhaHash = passwordEncoder.encode(dto.getSenha());

        // 4. Salva o usuário
        Usuario novoUsuario = new Usuario(nome, email, senhaHash, dto.getTipoPerfil());
        Usuario usuarioSalvo = usuarioRepository.save(novoUsuario);

        // 5. Salva a empresa atrelada ao usuário recém-criado
        if (isEmpresa) {
            Empresa empresa = new Empresa(cnpj, usuarioSalvo);
            dados.aplicarEm(empresa);
            // Toda empresa nova começa no plano gratuito, que vale por um período (depois o anúncio sai do site)
            empresa.setPlano(Plano.GRATUITO);
            empresa.setGratisAte(clock.instant().plus(periodoGratis));
            empresaRepository.save(empresa);
        }

        return usuarioSalvo;
    }
}
