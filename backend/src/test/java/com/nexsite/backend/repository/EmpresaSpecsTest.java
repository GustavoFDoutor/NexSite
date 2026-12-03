package com.nexsite.backend.repository;

import com.nexsite.backend.model.Categoria;
import com.nexsite.backend.model.TipoEmpresa;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Teste unitário dos auxiliares da busca por texto (sem banco). */
@DisplayName("Unitário: EmpresaSpecs (auxiliares da busca)")
class EmpresaSpecsTest {

    @Test
    @DisplayName("separa as palavras, em minúsculas, no máximo 5")
    void separarTermos() {
        assertThat(EmpresaSpecs.separarTermos("  Padaria   CENTRO ")).containsExactly("padaria", "centro");
        assertThat(EmpresaSpecs.separarTermos("a b c d e f g")).containsExactly("a", "b", "c", "d", "e");
        assertThat(EmpresaSpecs.separarTermos(null)).isEmpty();
        assertThat(EmpresaSpecs.separarTermos("   ")).isEmpty();
    }

    @Test
    @DisplayName("%, _ e \\ digitados não viram curingas do LIKE")
    void escaparLike() {
        assertThat(EmpresaSpecs.escaparLike("100%")).isEqualTo("100\\%");
        assertThat(EmpresaSpecs.escaparLike("a_b")).isEqualTo("a\\_b");
        assertThat(EmpresaSpecs.escaparLike("c:\\x")).isEqualTo("c:\\\\x");
        assertThat(EmpresaSpecs.escaparLike("normal")).isEqualTo("normal");
    }

    @Test
    @DisplayName("acha categoria por parte do nome, com ou sem acento")
    void categoriasQueContem() {
        assertThat(EmpresaSpecs.categoriasQueContem("educacao")).containsExactly(Categoria.EDUCACAO);
        assertThat(EmpresaSpecs.categoriasQueContem("saúde")).containsExactly(Categoria.SAUDE);
        assertThat(EmpresaSpecs.categoriasQueContem("market")).containsExactly(Categoria.MARKETING);
        assertThat(EmpresaSpecs.categoriasQueContem("xyz")).isEmpty();
    }

    @Test
    @DisplayName("termos com menos de 3 letras não procuram categoria nem tipo")
    void termosCurtosSaoIgnorados() {
        assertThat(EmpresaSpecs.categoriasQueContem("de")).isEmpty();
        assertThat(EmpresaSpecs.tiposQueContem("lo")).isEmpty();
    }

    @Test
    void tiposQueContem() {
        assertThat(EmpresaSpecs.tiposQueContem("loja")).containsExactly(TipoEmpresa.LOJA);
        assertThat(EmpresaSpecs.tiposQueContem("servicos")).containsExactly(TipoEmpresa.PRESTADORA_SERVICOS);
    }

    @Test
    void semAcento() {
        assertThat(EmpresaSpecs.semAcento("Alimentação")).isEqualTo("alimentacao");
    }

    @Test
    @DisplayName("a tabela de acentos do SQL (translate) tira o acento igual à versão Java")
    void tabelaDoSqlIgualAoJava() {
        assertThat(EmpresaSpecs.COM_ACENTO).hasSameSizeAs(EmpresaSpecs.SEM_ACENTO);
        for (int i = 0; i < EmpresaSpecs.COM_ACENTO.length(); i++) {
            String letra = String.valueOf(EmpresaSpecs.COM_ACENTO.charAt(i));
            String esperado = String.valueOf(EmpresaSpecs.SEM_ACENTO.charAt(i)).toLowerCase(java.util.Locale.ROOT);
            assertThat(EmpresaSpecs.semAcento(letra)).as("letra %s", letra).isEqualTo(esperado);
        }
    }
}
