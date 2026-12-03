package com.nexsite.backend.service;

import com.nexsite.backend.model.Empresa;
import com.nexsite.backend.model.Estado;
import com.nexsite.backend.model.TipoEmpresa;
import com.nexsite.backend.model.TipoPerfil;
import com.nexsite.backend.model.Usuario;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.List;

import static com.nexsite.backend.model.Categoria.TECNOLOGIA;

/** Objetos prontos para os testes unitários (sem banco: o id é colocado "na mão"). */
final class Contas {

    private Contas() {}

    static Usuario pessoa(long id) {
        Usuario u = new Usuario("Maria da Silva", "maria" + id + "@exemplo.com", "hash", TipoPerfil.USUARIO);
        ReflectionTestUtils.setField(u, "id", id);
        return u;
    }

    static Usuario contaEmpresa(long id) {
        Usuario u = new Usuario("Loja Exemplo", "loja" + id + "@exemplo.com", "hash", TipoPerfil.EMPRESA);
        ReflectionTestUtils.setField(u, "id", id);
        return u;
    }

    static Empresa empresaDe(Usuario dono, long id) {
        Empresa e = new Empresa("11.222.333/0001-81", dono);
        ReflectionTestUtils.setField(e, "id", id);
        e.setCategorias(List.of(TECNOLOGIA));
        e.setTipo(TipoEmpresa.LOJA);
        e.setEstado(Estado.GO);
        e.setCidade("Goiânia");
        e.setPrecoMin(new BigDecimal("10.00"));
        e.setPrecoMax(new BigDecimal("20.00"));
        return e;
    }
}
