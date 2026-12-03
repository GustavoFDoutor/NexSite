// =====================================================================
// NexSite: área do administrador (admin.html).
// Carregado depois de js/config.js e js/nucleo.js, que trazem as funções comuns (criar, getJson, sessão...).
// Tudo que vem da API entra na tela com textContent, nunca com innerHTML.
// =====================================================================

// =====================================================================
// ÁREA DO ADMINISTRADOR (admin.html): números, empresas e planos, contas, avaliações e denúncias
// Tudo que vem da API entra com textContent (via criar). Nada aqui apaga dados.
// =====================================================================

const SITUACOES_CONTA = {
    ATIVA: ['Conta ativa', 'ok'],
    INATIVA: ['Inativada pelo dono', 'aviso'],
    SUSPENSA: ['Suspensa', 'ruim']
};

function iniciarAdmin() {
    const conteudo = document.getElementById('adminConteudo');
    if (!conteudo) return;
    const area = document.getElementById('adminEstado');

    function pedirLogin(texto) {
        conteudo.hidden = true;
        const entrar = criar('a', null, 'Entrar');
        entrar.href = 'login.html?retorno=admin.html';
        mostrarMensagem(area, 'Entre como administrador', texto || 'Faça login com a conta de administrador para abrir o painel.', false, entrar);
    }
    function semAcesso() {
        conteudo.hidden = true;
        const inicio = criar('a', null, 'Voltar ao início');
        inicio.href = 'index.html';
        mostrarMensagem(area, 'Acesso restrito', 'Esta área é só para o administrador do NexSite.', true, inicio);
    }

    const usuario = obterUsuarioLogado();
    if (!usuario || !usuario.token) { pedirLogin(); return; }
    if (usuario.tipoPerfil !== 'ADMIN') { semAcesso(); return; }
    area.replaceChildren();
    conteudo.hidden = false;

    // Chamada do painel: sessão vencida pede login de novo; sem permissão mostra "Acesso restrito"
    async function api(caminho, opcoes) {
        try {
            return await chamarApiAutenticada('/admin' + caminho, opcoes);
        } catch (erro) {
            if (erro instanceof ErroApi && erro.status === 401) pedirLogin('Sua sessão expirou. Entre novamente.');
            else if (erro instanceof ErroApi && erro.status === 403 && erro.message === 'Acesso restrito ao administrador.') semAcesso();
            throw erro;
        }
    }

    function botao(texto, classe, aoClicar) {
        const b = criar('button', 'adm-btn' + (classe ? ' ' + classe : ''), texto);
        b.type = 'button';
        if (aoClicar) b.addEventListener('click', aoClicar);
        return b;
    }

    function selo(texto, tom) {
        return criar('span', 'adm-selo' + (tom ? ' ' + tom : ''), texto);
    }

    function seloSituacao(situacao) {
        const [texto, tom] = SITUACOES_CONTA[situacao] || [situacao, ''];
        return selo(texto, tom);
    }

    function statusDe(item) {
        const status = criar('p', 'adm-status');
        status.setAttribute('role', 'status');
        status.setAttribute('aria-live', 'polite');
        item.append(status);
        return (texto, erro) => {
            status.textContent = texto || '';
            status.classList.toggle('erro', Boolean(erro));
        };
    }

    // ---------- abas ----------
    const abas = [...conteudo.querySelectorAll('.adm-abas [data-aba]')];
    const carregadas = new Set();
    const carregadores = {
        resumo: () => carregarResumo(),
        denuncias: () => { denunciasEmpresas.ir(0); denuncias.ir(0); },
        empresas: () => empresas.ir(0),
        pessoas: () => pessoas.ir(0),
        avaliacoes: () => avaliacoes.ir(0),
        conta: () => mostrarSegurancaConta(() => pedirLogin('Sua sessão expirou. Entre novamente.'))
    };

    // novaEntrada = true quando a pessoa clica numa aba: o endereço ganha uma entrada no histórico,
    // para Voltar e Avançar do navegador trocarem de aba (CR-05)
    function abrir(nome, novaEntrada) {
        if (!carregadores[nome]) nome = 'resumo';
        abas.forEach((b) => {
            const ativa = b.dataset.aba === nome;
            b.setAttribute('aria-selected', String(ativa));
            b.tabIndex = ativa ? 0 : -1;
            document.getElementById('aba-' + b.dataset.aba).hidden = !ativa;
        });
        if (!carregadas.has(nome)) {
            carregadas.add(nome);
            carregadores[nome]();
        }
        if (window.location.hash !== '#' + nome) {
            if (novaEntrada) history.pushState(null, '', '#' + nome);
            else history.replaceState(null, '', '#' + nome);
        }
    }
    abas.forEach((b) => b.addEventListener('click', () => abrir(b.dataset.aba, true)));
    // Voltar/Avançar: abre a aba do endereço. O que não é aba (ex.: #conteudo, do link
    // "Pular para o conteúdo") é ignorado, para não trocar de aba sem a pessoa pedir.
    window.addEventListener('popstate', () => {
        const nome = window.location.hash.slice(1);
        if (carregadores[nome]) abrir(nome);
    });

    // Depois de uma mudança: o resumo é refeito e as outras abas recarregam quando forem abertas de novo
    function algoMudou(abaAtual) {
        carregarResumo();
        ['denuncias', 'empresas', 'pessoas', 'avaliacoes'].forEach((a) => { if (a !== abaAtual) carregadas.delete(a); });
    }

    // ---------- lista com páginas (empresas, pessoas, avaliações, denúncias) ----------
    function listaPaginada(idLista, idPaginas, rota, desenhar, textoVazio) {
        const lista = document.getElementById(idLista);
        const paginas = document.getElementById(idPaginas);
        let atual = 0;

        async function ir(n) {
            atual = n;
            lista.replaceChildren(criar('p', 'adm-vazio', 'Carregando…'));
            paginas.replaceChildren();
            try {
                const dados = await api(rota(n));
                if (!dados.conteudo.length && n > 0) { ir(n - 1); return; } // a última página esvaziou
                lista.replaceChildren(...(dados.conteudo.length ? dados.conteudo.map((x) => desenhar(x)) : [criar('p', 'adm-vazio', textoVazio())]));
                if (dados.totalPaginas > 1) {
                    const anterior = botao('← Anterior', null, () => ir(n - 1));
                    anterior.disabled = n === 0;
                    const proxima = botao('Próxima →', null, () => ir(n + 1));
                    proxima.disabled = n + 1 >= dados.totalPaginas;
                    paginas.append(anterior, criar('span', null, `Página ${n + 1} de ${dados.totalPaginas} · ${dados.totalElementos.toLocaleString('pt-BR')} no total`), proxima);
                }
            } catch (erro) {
                lista.replaceChildren(criar('p', 'adm-erro', mensagemDoErro(erro)));
            }
        }
        return { ir, recarregar: () => ir(atual) };
    }

    // ---------- resumo ----------
    const numeros = document.getElementById('admNumeros');
    const contagemDenuncias = document.getElementById('contagemDenuncias');

    function numero(valor, rotulo, detalhe, tom, aba) {
        const caixa = criar(aba ? 'button' : 'div', 'adm-numero' + (tom ? ' ' + tom : ''));
        if (aba) {
            caixa.type = 'button';
            caixa.addEventListener('click', () => abrir(aba));
        }
        caixa.append(criar('span', 'valor', Number(valor || 0).toLocaleString('pt-BR')), criar('span', 'rotulo', rotulo));
        if (detalhe) caixa.append(criar('span', 'detalhe', detalhe));
        return caixa;
    }

    async function carregarResumo() {
        try {
            const r = await api('/resumo');
            const p = r.empresasPorPlano;
            const cadastradas = (p.GRATUITO || 0) + (p.NORMAL || 0) + (p.PATROCINADO || 0);
            const pendentes = (r.denunciasPendentes || 0) + (r.denunciasEmpresasPendentes || 0);
            const detalhePendentes = pendentes
                ? `${pluralizar(r.denunciasEmpresasPendentes || 0, 'empresa', 'empresas')} e ${pluralizar(r.denunciasPendentes || 0, 'avaliação', 'avaliações')}`
                : 'Nada pendente';
            numeros.replaceChildren(
                numero(pendentes, 'Denúncias para analisar', detalhePendentes, pendentes ? 'perigo' : '', 'denuncias'),
                numero(r.empresasNoSite, 'Empresas no site', `de ${cadastradas.toLocaleString('pt-BR')} cadastradas`, '', 'empresas'),
                numero(r.gratisAcabandoEm7Dias, 'Grátis acabando', 'nos próximos 7 dias', r.gratisAcabandoEm7Dias ? 'alerta' : ''),
                numero(r.gratisVencidos, 'Grátis vencido', 'fora do site até escolher um plano', r.gratisVencidos ? 'alerta' : ''),
                numero(p.GRATUITO, 'Plano Gratuito', 'empresas'),
                numero(p.NORMAL, 'Plano Normal', 'empresas'),
                numero(p.PATROCINADO, 'Plano Patrocinado', 'empresas'),
                numero(r.contasSuspensas, 'Contas suspensas', 'pessoas e empresas'),
                numero(r.pessoas, 'Pessoas', `${r.pessoasInativas.toLocaleString('pt-BR')} inativas ou suspensas`, '', 'pessoas'),
                numero(r.avaliacoes, 'Avaliações', `${r.avaliacoesOcultas.toLocaleString('pt-BR')} ocultas pela moderação`, '', 'avaliacoes')
            );
            contagemDenuncias.textContent = String(pendentes);
            contagemDenuncias.hidden = !pendentes;
        } catch (erro) {
            numeros.replaceChildren(criar('p', 'adm-erro', mensagemDoErro(erro)));
        }
    }

    // ---------- suspender / reativar uma conta (pessoa ou empresa) ----------
    function botaoSuspensao(usuarioId, situacao, nome, mostrar, aba, aoMudar) {
        const suspensa = situacao === 'SUSPENSA';
        const b = botao(suspensa ? 'Reativar conta' : 'Suspender conta', suspensa ? 'primario' : 'perigo', async () => {
            if (!suspensa && !await confirmar({
                titulo: 'Suspender a conta?',
                texto: `A conta de "${nome}" sai do site e não consegue entrar até você reativar.`,
                acao: 'Suspender'
            })) return;
            b.disabled = true;
            mostrar('Salvando…');
            try {
                await api(`/contas/${usuarioId}/suspensa`, { method: 'PUT', corpo: { suspensa: !suspensa } });
                algoMudou(aba);
                aoMudar();
            } catch (erro) {
                mostrar(mensagemDoErro(erro), true);
                b.disabled = false;
            }
        });
        return b;
    }

    // ---------- empresas ----------
    const campoEmpresas = document.getElementById('qEmpresas');
    const empresas = listaPaginada('admEmpresas', 'paginasEmpresas',
        (n) => `/empresas?q=${encodeURIComponent(campoEmpresas.value.trim())}&pagina=${n}`,
        desenharEmpresa,
        () => campoEmpresas.value.trim() ? 'Nenhuma empresa encontrada para essa busca.' : 'Nenhuma empresa cadastrada ainda.');
    document.getElementById('buscaEmpresas').addEventListener('submit', (evento) => {
        evento.preventDefault();
        empresas.ir(0);
    });

    function desenharEmpresa(e, mensagem) {
        const item = criar('article', 'adm-item');
        const linha = criar('div', 'adm-linha');
        let nome;
        if (e.noSite) {
            nome = criar('a', 'adm-nome', e.nome);
            nome.href = linkPerfil(e);
        } else {
            nome = criar('span', 'adm-nome', e.nome); // fora do site: o perfil público não abre
        }
        const selos = criar('div', 'adm-selos');
        selos.append(
            selo(e.planoRotulo, e.plano === 'PATROCINADO' ? 'escuro' : ''),
            e.noSite ? selo('No site', 'ok') : selo('Fora do site', 'ruim'),
            seloSituacao(e.situacao));
        linha.append(nome, selos);

        const meta = criar('div', 'adm-meta');
        meta.append(criar('span', null, e.email), criar('span', null, 'CNPJ ' + e.cnpj), criar('span', null, `${e.cidade} - ${e.estado}`),
            criar('span', null, 'Cadastrada em ' + formatarData(e.criadoEm)));
        if (e.gratisAte) meta.append(criar('span', null, (e.gratisVencido ? 'Grátis venceu em ' : 'Grátis até ') + formatarData(e.gratisAte)));

        const acoes = criar('div', 'adm-acoes');
        const fotos = criar('div');
        item.append(linha, meta, fotos, acoes);
        const mostrar = statusDe(item);
        if (mensagem) mostrar(mensagem);
        fotos.replaceWith(fotosDaEmpresa(e, mostrar, (texto) => {
            item.replaceWith(desenharEmpresa(e, texto));
            algoMudou('empresas');
        }));
        acoes.append(formPlano(e, item, mostrar));
        if (e.plano === 'GRATUITO' && !e.gratisVencido) acoes.append(botaoEncerrarGratis(e, item, mostrar));
        acoes.append(botaoSuspensao(e.usuarioId, e.situacao, e.nome, mostrar, 'empresas', () => empresas.recarregar()));
        return item;
    }

    // Encerra o grátis na hora (o prazo vira "agora"): o anúncio sai do site até a empresa escolher um plano
    function botaoEncerrarGratis(e, item, mostrar) {
        const b = botao('Encerrar grátis agora', 'perigo', async () => {
            if (!await confirmar({
                titulo: 'Encerrar o período grátis?',
                texto: `O anúncio de "${e.nome}" sai do site na hora, até a empresa escolher um plano.`,
                acao: 'Encerrar grátis'
            })) return;
            b.disabled = true;
            mostrar('Encerrando…');
            try {
                const atualizada = await api(`/empresas/${encodeURIComponent(e.id)}/encerrar-gratis`, { method: 'PUT' });
                item.replaceWith(desenharEmpresa(atualizada, 'Período grátis encerrado. O anúncio saiu do site.'));
                algoMudou('empresas');
            } catch (erro) {
                mostrar(mensagemDoErro(erro), true);
                b.disabled = false;
            }
        });
        return b;
    }

    // Logo e fotos da empresa, cada um com "Remover" (a imagem é apagada de vez). Depois de remover, "e" é
    // atualizado e "aoRemover" redesenha o item
    function fotosDaEmpresa(e, mostrar, aoRemover) {
        const caixa = criar('div', 'adm-fotos');
        const imagens = [];
        if (e.logoId) imagens.push({ id: e.logoId, rotulo: 'Logo', logo: true });
        (e.fotos || []).forEach((id, i) => imagens.push({ id, rotulo: `Foto ${i + 1}`, logo: false }));
        if (!imagens.length) {
            caixa.append(criar('span', 'adm-sem-fotos', 'Sem logo e sem fotos.'));
            return caixa;
        }
        imagens.forEach((imagem) => {
            const figura = criar('figure', 'adm-foto' + (imagem.logo ? ' logo' : ''));
            const link = criar('a');
            link.href = urlFoto(imagem.id);
            link.target = '_blank';
            link.rel = 'noopener';
            link.title = 'Abrir em tamanho maior';
            const img = criar('img');
            img.alt = `${imagem.rotulo} de ${e.nome}`;
            img.loading = 'lazy';
            img.src = urlFoto(imagem.id);
            link.append(img);
            const remover = botao('Remover', 'perigo', async () => {
                if (!await confirmar({
                    titulo: imagem.logo ? 'Remover o logo?' : 'Remover esta foto?',
                    texto: imagem.logo
                        ? `O logo de "${e.nome}" é apagado e não dá para desfazer.`
                        : `A foto de "${e.nome}" é apagada e não dá para desfazer.`,
                    acao: imagem.logo ? 'Remover logo' : 'Remover foto'
                })) return;
                remover.disabled = true;
                mostrar('Removendo…');
                try {
                    await api(`/fotos/${encodeURIComponent(imagem.id)}`, { method: 'DELETE' });
                    if (imagem.logo) e.logoId = null;
                    else e.fotos = e.fotos.filter((id) => id !== imagem.id);
                    aoRemover(imagem.logo ? 'Logo removido.' : 'Foto removida.');
                } catch (erro) {
                    mostrar(mensagemDoErro(erro), true);
                    remover.disabled = false;
                }
            });
            figura.append(link, criar('figcaption', 'rotulo', imagem.rotulo), remover);
            caixa.append(figura);
        });
        return caixa;
    }

    // Troca de plano. No gratuito, os dias somam ao que ainda resta (ou contam a partir de hoje)
    function formPlano(e, item, mostrar) {
        const form = criar('form', 'adm-plano');
        form.noValidate = true;
        const idPlano = 'plano-' + e.id;
        const rotulo = criar('label', null, 'Plano');
        rotulo.htmlFor = idPlano;
        const plano = criar('select');
        plano.id = idPlano;
        [['GRATUITO', 'Gratuito'], ['NORMAL', 'Normal'], ['PATROCINADO', 'Patrocinado']].forEach(([valor, texto]) => {
            const opcao = criar('option', null, texto);
            opcao.value = valor;
            opcao.selected = valor === e.plano;
            plano.append(opcao);
        });
        const idDias = 'dias-' + e.id;
        const rotuloDias = criar('label', null, e.plano === 'GRATUITO' && !e.gratisVencido ? '+ dias grátis' : 'dias grátis');
        rotuloDias.htmlFor = idDias;
        const dias = criar('input');
        dias.id = idDias;
        dias.type = 'number';
        dias.min = '1';
        dias.max = '365';
        dias.value = '30';
        const salvar = criar('button', 'adm-btn', 'Salvar plano');
        salvar.type = 'submit';
        form.append(rotulo, plano, rotuloDias, dias, salvar);

        function mostrarDias() {
            const gratis = plano.value === 'GRATUITO';
            rotuloDias.hidden = !gratis;
            dias.hidden = !gratis;
        }
        plano.addEventListener('change', mostrarDias);
        mostrarDias();

        form.addEventListener('submit', async (evento) => {
            evento.preventDefault();
            const corpo = { plano: plano.value };
            if (plano.value === 'GRATUITO') {
                const n = Number(dias.value);
                if (!Number.isInteger(n) || n < 1 || n > 365) { mostrar('Informe de 1 a 365 dias grátis.', true); return; }
                corpo.diasGratis = n;
            }
            salvar.disabled = true;
            mostrar('Salvando…');
            try {
                const atualizada = await api(`/empresas/${e.id}/plano`, { method: 'PUT', corpo });
                item.replaceWith(desenharEmpresa(atualizada, 'Plano atualizado.'));
                algoMudou('empresas');
            } catch (erro) {
                mostrar(mensagemDoErro(erro), true);
                salvar.disabled = false;
            }
        });
        return form;
    }

    // ---------- pessoas ----------
    const campoPessoas = document.getElementById('qPessoas');
    const pessoas = listaPaginada('admPessoas', 'paginasPessoas',
        (n) => `/pessoas?q=${encodeURIComponent(campoPessoas.value.trim())}&pagina=${n}`,
        desenharPessoa,
        () => campoPessoas.value.trim() ? 'Nenhuma pessoa encontrada para essa busca.' : 'Nenhuma pessoa cadastrada ainda.');
    document.getElementById('buscaPessoas').addEventListener('submit', (evento) => {
        evento.preventDefault();
        pessoas.ir(0);
    });

    function desenharPessoa(p) {
        const item = criar('article', 'adm-item');
        const linha = criar('div', 'adm-linha');
        linha.append(criar('span', 'adm-nome', p.nome), seloSituacao(p.situacao));
        const meta = criar('div', 'adm-meta');
        meta.append(criar('span', null, p.email));
        const acoes = criar('div', 'adm-acoes');
        item.append(linha, meta, acoes);
        const mostrar = statusDe(item);
        acoes.append(botaoSuspensao(p.id, p.situacao, p.nome, mostrar, 'pessoas', () => pessoas.recarregar()));
        return item;
    }

    // ---------- avaliações ----------
    // Parte comum (avaliações e denúncias): empresa, selos, quem escreveu, nota e texto
    function blocoAvaliacao(item, a) {
        item.classList.toggle('oculta', a.oculta);
        const linha = criar('div', 'adm-linha');
        const empresa = criar('a', 'adm-nome', a.empresaNome);
        empresa.href = linkPerfil({ id: a.empresaId }) + '#avaliacoes';
        const selos = criar('div', 'adm-selos');
        if (a.oculta) selos.append(selo('Oculta', 'ruim'));
        if (a.denunciasPendentes) selos.append(selo(pluralizar(a.denunciasPendentes, 'denúncia', 'denúncias'), 'aviso'));
        linha.append(empresa, selos);

        const meta = criar('div', 'adm-meta');
        meta.append(criarEstrelas(a.nota, `Nota ${a.nota} de 5`), criar('span', null, `${a.autorNome} (${a.autorEmail})`),
            criar('span', null, formatarData(a.criadoEm) + (a.editada ? ' · editada' : '')));
        item.append(linha, meta, a.comentario ? criar('p', 'adm-texto', a.comentario) : criar('p', 'adm-texto vazio', 'Sem comentário, só a nota.'));
    }

    const soOcultas = document.getElementById('soOcultas');
    const avaliacoes = listaPaginada('admAvaliacoes', 'paginasAvaliacoes',
        (n) => `/avaliacoes?ocultas=${soOcultas.checked}&pagina=${n}`,
        desenharAvaliacao,
        () => soOcultas.checked ? 'Nenhuma avaliação oculta.' : 'Nenhuma avaliação ainda.');
    soOcultas.addEventListener('change', () => avaliacoes.ir(0));

    function desenharAvaliacao(a, mensagem) {
        const item = criar('article', 'adm-item');
        blocoAvaliacao(item, a);
        const acoes = criar('div', 'adm-acoes');
        item.append(acoes);
        const mostrar = statusDe(item);
        if (mensagem) mostrar(mensagem);
        const b = botao(a.oculta ? 'Mostrar de novo' : 'Ocultar', a.oculta ? 'primario' : 'perigo', async () => {
            b.disabled = true;
            mostrar('Salvando…');
            try {
                const atualizada = await api(`/avaliacoes/${a.id}/oculta`, { method: 'PUT', corpo: { oculta: !a.oculta } });
                item.replaceWith(desenharAvaliacao(atualizada, atualizada.oculta ? 'Avaliação ocultada.' : 'A avaliação voltou a aparecer no perfil.'));
                algoMudou('avaliacoes');
            } catch (erro) {
                mostrar(mensagemDoErro(erro), true);
                b.disabled = false;
            }
        });
        acoes.append(b);
        return item;
    }

    // ---------- denúncias ----------
    const denuncias = listaPaginada('admDenuncias', 'paginasDenuncias',
        (n) => `/denuncias?pagina=${n}`,
        desenharDenunciada,
        () => 'Nenhuma denúncia esperando análise.');

    function desenharDenunciada(grupo) {
        const item = criar('article', 'adm-item');
        blocoAvaliacao(item, grupo.avaliacao);

        const lista = criar('ul', 'adm-denuncias');
        grupo.denuncias.forEach((d) => {
            const li = criar('li');
            li.append(criar('span', 'motivo', d.motivoRotulo));
            if (d.detalhe) li.append(criar('span', 'adm-texto', d.detalhe));
            const quem = d.autorTipo === 'EMPRESA' ? 'empresa' : 'pessoa';
            li.append(criar('span', 'quem', `Por ${d.autorNome} (${quem}) em ${formatarData(d.criadaEm)}`));
            lista.append(li);
        });
        const acoes = criar('div', 'adm-acoes');
        item.append(lista, acoes);
        const mostrar = statusDe(item);

        async function decidir(oculta, botaoClicado) {
            acoes.querySelectorAll('button').forEach((b) => { b.disabled = true; });
            mostrar('Salvando…');
            try {
                await api(`/avaliacoes/${grupo.avaliacao.id}/oculta`, { method: 'PUT', corpo: { oculta } });
                const feito = criar('article', 'adm-item');
                feito.append(criar('p', 'adm-status', oculta
                    ? `Avaliação sobre "${grupo.avaliacao.empresaNome}" ocultada. As denúncias foram encerradas.`
                    : `Avaliação sobre "${grupo.avaliacao.empresaNome}" mantida. As denúncias foram encerradas.`));
                item.replaceWith(feito);
                algoMudou('denuncias');
            } catch (erro) {
                mostrar(mensagemDoErro(erro), true);
                acoes.querySelectorAll('button').forEach((b) => { b.disabled = false; });
                botaoClicado.focus();
            }
        }
        const ocultar = botao('Ocultar avaliação', 'perigo', () => decidir(true, ocultar));
        const manter = botao('Manter avaliação', null, () => decidir(false, manter));
        acoes.append(ocultar, manter);
        return item;
    }

    // ---------- empresas denunciadas ----------
    // O admin não edita nome nem categoria: remove foto/logo, suspende a conta ou encerra as denúncias
    const denunciasEmpresas = listaPaginada('admDenunciasEmpresas', 'paginasDenunciasEmpresas',
        (n) => `/denuncias-empresas?pagina=${n}`,
        desenharEmpresaDenunciada,
        () => 'Nenhuma empresa denunciada esperando análise.');

    function desenharEmpresaDenunciada(grupo, mensagem) {
        const e = grupo.empresa;
        const item = criar('article', 'adm-item');
        const linha = criar('div', 'adm-linha');
        let nome;
        if (e.noSite) {
            nome = criar('a', 'adm-nome', e.nome);
            nome.href = linkPerfil(e);
        } else {
            nome = criar('span', 'adm-nome', e.nome);
        }
        const selos = criar('div', 'adm-selos');
        selos.append(selo(pluralizar(grupo.denuncias.length, 'denúncia', 'denúncias'), 'aviso'),
            e.noSite ? selo('No site', 'ok') : selo('Fora do site', 'ruim'), seloSituacao(e.situacao));
        linha.append(nome, selos);

        const meta = criar('div', 'adm-meta');
        meta.append(criar('span', null, e.email), criar('span', null, 'CNPJ ' + e.cnpj), criar('span', null, `${e.cidade} - ${e.estado}`));

        const lista = criar('ul', 'adm-denuncias');
        grupo.denuncias.forEach((d) => {
            const li = criar('li');
            li.append(criar('span', 'motivo', d.motivoRotulo));
            if (d.detalhe) li.append(criar('span', 'adm-texto', d.detalhe));
            const quem = d.autorTipo === 'EMPRESA' ? 'empresa' : 'pessoa';
            li.append(criar('span', 'quem', `Por ${d.autorNome} (${quem}) em ${formatarData(d.criadaEm)}`));
            lista.append(li);
        });

        const fotos = criar('div');
        const acoes = criar('div', 'adm-acoes');
        item.append(linha, meta, lista, fotos, acoes);
        const mostrar = statusDe(item);
        if (mensagem) mostrar(mensagem);
        fotos.replaceWith(fotosDaEmpresa(e, mostrar, (texto) => {
            item.replaceWith(desenharEmpresaDenunciada(grupo, texto + ' As denúncias continuam abertas até você encerrar.'));
            algoMudou('denuncias');
        }));

        const encerrar = botao('Encerrar denúncias', null, async () => {
            acoes.querySelectorAll('button').forEach((b) => { b.disabled = true; });
            mostrar('Salvando…');
            try {
                await api(`/empresas/${e.id}/denuncias/encerrar`, { method: 'PUT' });
                const feito = criar('article', 'adm-item');
                feito.append(criar('p', 'adm-status', `Denúncias sobre "${e.nome}" encerradas.`));
                item.replaceWith(feito);
                algoMudou('denuncias');
            } catch (erro) {
                mostrar(mensagemDoErro(erro), true);
                acoes.querySelectorAll('button').forEach((b) => { b.disabled = false; });
                encerrar.focus();
            }
        });
        // Suspender encerra as denúncias da empresa (no servidor); reativar não, por isso só aparece "Suspender" aqui
        if (e.situacao !== 'SUSPENSA') {
            acoes.append(botaoSuspensao(e.usuarioId, e.situacao, e.nome, mostrar, 'denuncias', () => denunciasEmpresas.recarregar()));
        }
        acoes.append(encerrar);
        return item;
    }

    // ---------- começo ----------
    carregadas.add('resumo');
    carregarResumo(); // também acende o número de denúncias na aba
    abrir(window.location.hash.slice(1));
}
