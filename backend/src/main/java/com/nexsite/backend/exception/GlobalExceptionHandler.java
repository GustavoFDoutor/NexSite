package com.nexsite.backend.exception;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import tools.jackson.databind.DatabindException;

import java.sql.SQLException;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Todo erro da API sai neste mesmo formato: {"erro": "mensagem"}.
 * É o campo que o front-end (js/nucleo.js) lê para mostrar o aviso ao usuário.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    // Ordem dos campos no formulário: assim a mensagem mostrada é sempre a do primeiro campo com problema
    private static final List<String> ORDEM_CAMPOS = List.of("nome", "email", "senha", "tipoPerfil", "cnpj", "nota", "comentario", "senhaAtual", "novoEmail", "novaSenha", "motivo", "detalhe", "plano", "diasGratis");

    /** Falha no @Valid (senha curta, e-mail inválido, formato de CNPJ etc.) */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleValidacao(MethodArgumentNotValidException ex) {
        Map<String, String> campos = new LinkedHashMap<>();

        ex.getBindingResult().getFieldErrors().stream()
                .sorted(Comparator
                        .comparingInt((FieldError e) -> posicao(e.getField()))
                        // "obrigatório" vem antes de "tamanho inválido" no mesmo campo
                        .thenComparing(e -> isObrigatorio(e) ? 0 : 1))
                .forEach(e -> campos.putIfAbsent(e.getField(), e.getDefaultMessage()));

        String erro = campos.values().stream().findFirst().orElse("Dados inválidos.");

        Map<String, Object> corpo = new LinkedHashMap<>();
        corpo.put("erro", erro);
        corpo.put("campos", campos); // mensagem de cada campo, caso o front queira destacar um por um
        return ResponseEntity.badRequest().body(corpo);
    }

    /** JSON quebrado ou valor impossível (ex.: tipoPerfil = "QUALQUER_COISA") */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, String>> handleJsonInvalido(HttpMessageNotReadableException ex) {
        // Nota quebrada (ex.: 4.5) ou em texto: mensagem própria, em vez de virar 4 sem aviso
        if (ex.getCause() instanceof DatabindException campo
                && campo.getPath().stream().anyMatch(ref -> "nota".equals(ref.getPropertyName()))) {
            return erro(HttpStatus.BAD_REQUEST, "A nota deve ser um número inteiro de 1 a 5.");
        }
        return erro(HttpStatus.BAD_REQUEST, "Requisição inválida. Verifique os dados enviados.");
    }

    /** Parâmetro de URL com valor impossível (ex.: ?estado=XX, ?precoMin=abc ou /empresas/abc). */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Map<String, String>> handleParametroInvalido(MethodArgumentTypeMismatchException ex) {
        return erro(HttpStatus.BAD_REQUEST, "Valor inválido para o parâmetro '" + ex.getName() + "'.");
    }

    /** Arquivo acima do limite (spring.servlet.multipart.max-file-size = 2 MB). */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<Map<String, String>> handleArquivoGrande(MaxUploadSizeExceededException ex) {
        return erro(HttpStatus.PAYLOAD_TOO_LARGE, "A imagem pode ter no máximo 2 MB.");
    }

    /** Envio de foto sem o campo "arquivo", ou com o corpo multipart quebrado. */
    @ExceptionHandler({MissingServletRequestPartException.class, MultipartException.class})
    public ResponseEntity<Map<String, String>> handleSemArquivo(Exception ex) {
        return erro(HttpStatus.BAD_REQUEST, "Escolha uma imagem.");
    }

    /** Pedido que exige login, sem token ou com token inválido/expirado. */
    @ExceptionHandler(NaoAutenticadoException.class)
    public ResponseEntity<Map<String, String>> handleNaoAutenticado(NaoAutenticadoException ex) {
        return erro(HttpStatus.UNAUTHORIZED, ex.getMessage());
    }

    /** Logado, mas sem permissão para a ação. */
    @ExceptionHandler(AcessoNegadoException.class)
    public ResponseEntity<Map<String, String>> handleAcessoNegado(AcessoNegadoException ex) {
        return erro(HttpStatus.FORBIDDEN, ex.getMessage());
    }

    /** Recurso inexistente (ex.: perfil de empresa com id que não existe). */
    @ExceptionHandler(NaoEncontradoException.class)
    public ResponseEntity<Map<String, String>> handleNaoEncontrado(NaoEncontradoException ex) {
        return erro(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    /** Regras de negócio: e-mail em uso, CNPJ inválido ou repetido... */
    @ExceptionHandler(RegraNegocioException.class)
    public ResponseEntity<Map<String, String>> handleRegraNegocio(RegraNegocioException ex) {
        return erro(HttpStatus.BAD_REQUEST, ex.getMessage());
    }

    /** Login com e-mail ou senha errados */
    @ExceptionHandler(CredenciaisInvalidasException.class)
    public ResponseEntity<Map<String, String>> handleCredenciais(CredenciaisInvalidasException ex) {
        return erro(HttpStatus.UNAUTHORIZED, ex.getMessage());
    }

    /** Login bloqueado por excesso de tentativas. Retry-After diz, em segundos, quando tentar de novo. */
    @ExceptionHandler(MuitasTentativasException.class)
    public ResponseEntity<Map<String, String>> handleMuitasTentativas(MuitasTentativasException ex) {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(ex.getSegundos()))
                .body(Map.of("erro", ex.getMessage()));
    }

    /**
     * O banco recusou a gravação. O caso que interessa é o de duas requisições simultâneas
     * com o mesmo e-mail/CNPJ: as duas passam no existsBy..., mas a constraint UNIQUE barra a segunda.
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, String>> handleIntegridade(DataIntegrityViolationException ex) {
        Throwable causa = NestedExceptionUtils.getMostSpecificCause(ex);
        String detalhe = causa.getMessage() == null ? "" : causa.getMessage().toLowerCase();

        if (valorRepetido(ex, detalhe)) {
            // O PostgreSQL informa a coluna na mensagem, igual em qualquer idioma:
            // "Key (email)=(...) already exists." / "Chave (email)=(...) já existe."
            if (detalhe.contains("(email)")) {
                return erro(HttpStatus.CONFLICT, "Este e-mail já está em uso.");
            }
            if (detalhe.contains("(cnpj)")) {
                return erro(HttpStatus.CONFLICT, "Este CNPJ já está cadastrado.");
            }
            // dois "favoritar" simultâneos da mesma empresa: o resultado desejado (ser favorita) já foi alcançado
            if (detalhe.contains("(usuario_id, empresa_id)")) {
                return ResponseEntity.noContent().build();
            }
            // dois envios simultâneos da mesma avaliação: a regra "uma por usuário" no banco barra o segundo
            if (detalhe.contains("(empresa_id, autor_id)")) {
                return erro(HttpStatus.CONFLICT, "Você já avaliou esta empresa. Atualize a página e edite a sua avaliação.");
            }
            // dois envios simultâneos da mesma denúncia: "uma por conta em cada avaliação"
            if (detalhe.contains("(avaliacao_id, autor_id)")) {
                return erro(HttpStatus.CONFLICT, "Você já denunciou esta avaliação.");
            }
            return erro(HttpStatus.CONFLICT, "Já existe um cadastro com estes dados.");
        }

        // Qualquer outra violação (coluna obrigatória vazia etc.) é problema nosso, não do usuário
        log.error("Violação de integridade não esperada", ex);
        return erro(HttpStatus.INTERNAL_SERVER_ERROR, "Erro ao salvar os dados. Tente novamente.");
    }

    /** Código do PostgreSQL (e do padrão SQL) para "valor repetido numa coluna única". */
    static final String SQLSTATE_VALOR_REPETIDO = "23505";

    /**
     * O banco recusou por valor repetido? O código 23505 vale em qualquer idioma (o PostgreSQL instalado em
     * português escreve "duplicar valor da chave viola a restrição de unicidade", sem "duplicate key").
     * O texto em inglês fica como reserva, para o caso de o código não vir.
     */
    static boolean valorRepetido(Throwable ex, String detalhe) {
        for (Throwable t = ex; t != null; t = t.getCause()) {
            if (t instanceof SQLException sql && SQLSTATE_VALOR_REPETIDO.equals(sql.getSQLState())) return true;
            if (t.getCause() == t) break;
        }
        return detalhe.contains("duplicate key") || detalhe.contains("unique");
    }

    /**
     * Qualquer outro erro. Os do próprio Spring (rota inexistente, método errado, parâmetro obrigatório
     * faltando...) já sabem o seu código HTTP e o mantêm; o resto é falha nossa e vira 500.
     * Em nenhum caso o detalhe técnico vai para quem chamou: ele fica só no log.
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, String>> handleInesperado(Exception ex) {
        if (ex instanceof ErrorResponse resposta) {
            HttpStatusCode status = resposta.getStatusCode();
            if (status.is5xxServerError()) {
                log.error("Erro na requisição", ex);
            }
            return ResponseEntity.status(status)
                    .headers(resposta.getHeaders())   // ex.: "Allow" no 405
                    .body(Map.of("erro", mensagemPadrao(status)));
        }
        log.error("Erro inesperado", ex);
        return erro(HttpStatus.INTERNAL_SERVER_ERROR, "Erro interno. Tente novamente.");
    }

    // ---------- auxiliares ----------

    private static String mensagemPadrao(HttpStatusCode status) {
        return switch (status.value()) {
            case 400 -> "Requisição inválida. Verifique os dados enviados.";
            case 404 -> "Endereço não encontrado.";
            case 405 -> "Método não permitido neste endereço.";
            case 406, 415 -> "Formato de dados não suportado.";
            default -> status.is5xxServerError() ? "Erro interno. Tente novamente." : "Não foi possível atender à requisição.";
        };
    }

    private static ResponseEntity<Map<String, String>> erro(HttpStatus status, String mensagem) {
        return ResponseEntity.status(status).body(Map.of("erro", mensagem));
    }

    private static int posicao(String campo) {
        int i = ORDEM_CAMPOS.indexOf(campo);
        return i < 0 ? Integer.MAX_VALUE : i;
    }

    private static boolean isObrigatorio(FieldError e) {
        return "NotBlank".equals(e.getCode()) || "NotNull".equals(e.getCode());
    }
}
