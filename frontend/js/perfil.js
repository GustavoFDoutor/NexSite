// =====================================================================
// NexSite: perfil da empresa (perfil.html?id=7), avaliações e denúncias.
// Carregado depois de js/config.js e js/nucleo.js, que trazem as funções comuns (criar, getJson, sessão...).
// Tudo que vem da API entra na tela com textContent, nunca com innerHTML.
// =====================================================================

// =====================================================================
// PÁGINA DE PERFIL DA EMPRESA (perfil.html?id=7)
// =====================================================================

function montarPerfil(e) {
    const pagina = document.createDocumentFragment();

    // ---- topo: logo, nome, categoria, tipo e local ----
    const topo = criar('div', 'hero-card');
    topo.append(criarLogo(e, 'p-logo'));
    const cabecalho = criar('div', 'p-head');
    const tags = criar('div', 'p-tags');
    if (e.patrocinada) tags.append(seloPatrocinado());
    // uma etiqueta para cada categoria (a principal primeiro) e a do tipo
    const categorias = e.categorias && e.categorias.length ? e.categorias : [{ valor: e.categoria, rotulo: e.categoriaRotulo }];
    categorias.forEach((c) => tags.append(criar('span', 'tag', c.rotulo)));
    tags.append(criar('span', 'tag tipo', e.tipoRotulo));
    cabecalho.append(criar('h1', 'p-nome', e.nome), tags, criar('p', 'p-local', `📍 ${e.cidade}, ${e.estado}`), criar('div', 'p-nota'));
    if (mostrarBotaoFavoritar()) { // CR-16: empresa e admin não veem o botão
        const favoritar = criar('button', 'p-fav');
        favoritar.type = 'button';
        favoritar.dataset.nome = e.nome; // CR-17
        pintarCoracao(favoritar, false);
        cabecalho.append(favoritar);
    }
    topo.append(cabecalho);

    // ---- coluna da esquerda: sobre + informações ----
    const esquerda = criar('div', 'p-col');

    const sobre = criar('section', 'card');
    sobre.append(
        criar('h2', null, 'Sobre a empresa'),
        e.descricao ? criar('p', 'sobre-texto', e.descricao) : criar('p', 'vazio', 'Esta empresa ainda não adicionou uma descrição.')
    );

    const informacoes = criar('section', 'card');
    const lista = criar('dl', 'info-lista');
    [
        [categorias.length > 1 ? 'Categorias' : 'Categoria', categorias.map((c) => c.rotulo).join(', ')],
        ['Tipo de empresa', e.tipoRotulo],
        ['Localização', `${e.cidade}, ${e.estado}`],
        ['No NexSite desde', formatarMesAno(e.criadoEm)]
    ].forEach(([rotulo, valor]) => {
        if (!valor) return;
        const item = criar('div', 'info');
        item.append(criar('dt', null, rotulo), criar('dd', null, valor));
        lista.append(item);
    });
    informacoes.append(criar('h2', null, 'Informações'), lista);
    esquerda.append(sobre);
    if (e.fotos && e.fotos.length) esquerda.append(montarGaleria(e));
    esquerda.append(informacoes);

    // ---- coluna da direita: preço e contato ----
    const contato = criar('aside', 'card contato');
    contato.append(criar('h2', null, 'Faixa de preço'), criar('div', 'preco-valor', formatarFaixaPreco(e.precoMin, e.precoMax)));

    // Contatos: viram os botões da coluna (computador) e os da barra fixa do pé da tela (celular)
    const contatos = [];
    const site = e.site ? urlSegura(e.site) : null;
    if (site) {
        const dominio = site.hostname.replace(/^www\./, '');
        contatos.push({ classe: 'site', texto: 'Visitar ' + dominio, curto: 'Site', rotulo: 'Visitar o site ' + dominio,
            href: site.href, rel: 'noopener noreferrer nofollow', title: site.href });
    }
    if (/^\d{10,11}$/.test(e.telefone || '')) {
        const celular = e.telefone.length === 11 && e.telefone[2] === '9';
        if (celular) {
            contatos.push({ classe: 'whats', texto: 'Chamar no WhatsApp', curto: 'WhatsApp', rotulo: 'Chamar no WhatsApp',
                href: `https://wa.me/55${e.telefone}?text=${encodeURIComponent('Olá! Encontrei a sua empresa no NexSite.')}`, rel: 'noopener noreferrer' });
        }
        contatos.push({ classe: 'ligar', texto: 'Ligar · ' + formatarTelefone(e.telefone), curto: 'Ligar',
            rotulo: 'Ligar para ' + formatarTelefone(e.telefone), href: `tel:+55${e.telefone}` });
    }
    const criarContato = (c, classe, texto) => {
        const link = criar('a', `${classe} ${c.classe}`, texto);
        link.href = c.href;
        if (c.rel) {
            link.target = '_blank';
            link.rel = c.rel;
        }
        if (c.title) link.title = c.title;
        return link;
    };
    const acoes = criar('div', 'acoes');
    contatos.forEach((c) => acoes.append(criarContato(c, 'acao', c.texto)));

    // Barra fixa do celular: contatos com nome curto e o favorito (escondida no computador pelo CSS)
    const barra = criar('div', 'p-barra');
    barra.setAttribute('role', 'group');
    barra.setAttribute('aria-label', 'Contato rápido');
    contatos.forEach((c) => {
        const link = criarContato(c, 'pb-acao', c.curto);
        link.setAttribute('aria-label', c.rotulo);
        barra.append(link);
    });
    if (mostrarBotaoFavoritar()) { // CR-16
        const favoritarBarra = criar('button', 'pb-fav');
        favoritarBarra.type = 'button';
        favoritarBarra.dataset.nome = e.nome; // CR-17
        pintarCoracao(favoritarBarra, false);
        barra.append(favoritarBarra);
    }

    if (acoes.children.length) {
        contato.append(acoes);
    } else {
        const vazio = criar('p', 'vazio', 'Esta empresa ainda não informou site nem telefone.');
        vazio.style.marginTop = '18px';
        contato.append(vazio);
    }
    contato.append(criar('p', 'contato-nota', 'Preço e contatos foram informados pela própria empresa. Confirme os detalhes antes de fechar negócio.'));

    // Denunciar a empresa (foto, nome, categoria...). Não aparece para o admin nem para a própria empresa
    const logado = obterUsuarioLogado();
    const ehDona = logado && logado.tipoPerfil === 'EMPRESA' && logado.empresaId === e.id;
    if (!(logado && logado.tipoPerfil === 'ADMIN') && !ehDona) {
        const areaDenuncia = criar('div', 'p-denuncia');
        const botao = criar('button', 'av-denunciar', 'Denunciar empresa');
        botao.dataset.denunciarEmpresa = String(e.id);
        areaDenuncia.append(botao);
        ligarBotaoDenuncia(botao, areaDenuncia, {
            id: 'empresa-' + e.id,
            pergunta: 'O que há de errado com esta empresa?',
            motivos: MOTIVOS_DENUNCIA_EMPRESA,
            rota: `/empresas/${e.id}/denuncias`,
            jaDenunciou: 'Você já denunciou esta empresa.',
            pedirLogin: 'Entre na sua conta para denunciar uma empresa.',
            retorno: 'perfil.html?id=' + e.id
        });
        contato.append(areaDenuncia);
    }

    const grade = criar('div', 'p-grid');
    grade.append(esquerda, contato);
    pagina.append(topo, grade);
    if (contatos.length) pagina.append(barra); // sem site nem telefone: sem barra (o "Favoritar" do topo continua)
    return pagina;
}

// Galeria do perfil: miniaturas; clicar abre a foto grande (com "anterior" e "próxima" e Esc para fechar)
// <meta name="description"> do perfil: o começo da descrição da empresa (até ~155 caracteres, cortando numa palavra)
// ou, sem descrição, "Nome — categorias em Cidade/UF". Entra com setAttribute, nunca como HTML
const TAMANHO_DESCRICAO_PAGINA = 155;

function descricaoDoPerfil(e) {
    const texto = (e.descricao || '').replace(/\s+/g, ' ').trim();
    if (!texto) return `${e.nome} — ${rotuloCategorias(e)} em ${e.cidade}/${e.estado}. Veja preço, contato e avaliações no NexSite.`;
    if (texto.length <= TAMANHO_DESCRICAO_PAGINA) return texto;
    const corte = texto.slice(0, TAMANHO_DESCRICAO_PAGINA - 1);
    const espaco = corte.lastIndexOf(' ');
    return (espaco > 80 ? corte.slice(0, espaco) : corte).replace(/[\s.,;:!?-]+$/, '') + '…';
}

function definirDescricaoDaPagina(texto) {
    let meta = document.querySelector('meta[name="description"]');
    if (!meta) {
        meta = document.createElement('meta');
        meta.setAttribute('name', 'description');
        document.head.append(meta);
    }
    meta.setAttribute('content', texto);
}

function montarGaleria(e) {
    const secao = criar('section', 'card galeria');
    secao.append(criar('h2', null, 'Fotos'));
    const grade = criar('div', 'galeria-grade faixa-lateral');
    e.fotos.forEach((id, i) => {
        const botao = criar('button', 'galeria-item');
        botao.type = 'button';
        botao.setAttribute('aria-label', `Ver foto ${i + 1} de ${e.fotos.length}`);
        const img = criar('img');
        img.alt = `Foto ${i + 1} de ${e.nome}`;
        img.loading = 'lazy';
        img.decoding = 'async';
        img.src = urlFoto(id);
        botao.append(img);
        botao.addEventListener('click', () => abrirFoto(e, i, botao));
        grade.append(botao);
    });
    secao.append(grade);
    return secao;
}

function abrirFoto(e, inicio, origem) {
    let atual = inicio;
    const janela = criar('dialog', 'foto-grande');
    janela.setAttribute('aria-label', 'Foto de ' + e.nome);
    const img = criar('img');
    const legenda = criar('p', 'foto-legenda');
    const fechar = criar('button', 'foto-fechar', '×');
    fechar.type = 'button';
    fechar.setAttribute('aria-label', 'Fechar');
    const anterior = criar('button', 'foto-nav anterior', '‹');
    anterior.type = 'button';
    anterior.setAttribute('aria-label', 'Foto anterior');
    const proxima = criar('button', 'foto-nav proxima', '›');
    proxima.type = 'button';
    proxima.setAttribute('aria-label', 'Próxima foto');
    const varias = e.fotos.length > 1;
    anterior.hidden = !varias;
    proxima.hidden = !varias;

    function mostrar(i) {
        atual = (i + e.fotos.length) % e.fotos.length;
        img.src = urlFoto(e.fotos[atual]);
        img.alt = `Foto ${atual + 1} de ${e.nome}`;
        legenda.textContent = `${atual + 1} de ${e.fotos.length}`;
    }
    anterior.addEventListener('click', () => mostrar(atual - 1));
    proxima.addEventListener('click', () => mostrar(atual + 1));
    fechar.addEventListener('click', () => janela.close());
    janela.addEventListener('keydown', (ev) => {
        if (ev.key === 'ArrowLeft' && varias) mostrar(atual - 1);
        if (ev.key === 'ArrowRight' && varias) mostrar(atual + 1);
    });
    janela.addEventListener('click', (ev) => { if (ev.target === janela) janela.close(); }); // clicar fora fecha
    janela.addEventListener('close', () => {
        janela.remove();
        origem.focus();
    });

    janela.append(fechar, anterior, img, proxima, legenda);
    document.body.append(janela);
    mostrar(inicio);
    janela.showModal();
}

// Linha com a nota no topo do perfil: "★★★★☆ 4,3 · 12 avaliações" (leva para a seção de avaliações)
function atualizarNotaDoTopo(media, total) {
    const area = document.querySelector('.p-nota');
    if (!area) return;
    if (!total) {
        area.replaceChildren(criar('span', 'sem', 'Ainda sem avaliações'));
        return;
    }
    const link = criar('a', 'p-nota-link');
    link.href = '#avaliacoes';
    link.append(
        criarEstrelas(media, `Nota média ${formatarNota(media)} de 5`),
        criar('b', null, formatarNota(media)),
        document.createTextNode(' · ' + pluralizar(total, 'avaliação', 'avaliações'))
    );
    area.replaceChildren(link);
}

const ROTULOS_NOTA = { 1: 'Ruim', 2: 'Regular', 3: 'Bom', 4: 'Muito bom', 5: 'Excelente' };

// =====================================================================
// DENÚNCIAS (de avaliação e de empresa): o mesmo link discreto e a mesma caixa
// =====================================================================

const MOTIVOS_DENUNCIA_AVALIACAO = [['OFENSIVA', 'Ofensiva'], ['SPAM', 'Spam ou propaganda'], ['FALSA', 'Falsa ou enganosa'], ['OUTRO', 'Outro']];
const MOTIVOS_DENUNCIA_EMPRESA = [
    ['FOTO', 'Foto ou logo impróprio'], ['NOME', 'Nome impróprio'], ['CATEGORIA', 'Categoria ou tipo errado'],
    ['INFORMACOES', 'Informações falsas ou enganosas'], ['GOLPE', 'Golpe ou fraude'], ['OUTRO', 'Outro']
];

/**
 * Liga um botão "Denunciar" a uma caixa que abre dentro de "container".
 * opcoes: id, pergunta, motivos, rota (POST na API), jaDenunciou (mensagem do servidor), pedirLogin, retorno (página do login).
 */
function ligarBotaoDenuncia(botao, container, opcoes) {
    botao.type = 'button';
    botao.setAttribute('aria-expanded', 'false');
    let form = null;
    botao.addEventListener('click', () => {
        const logado = obterUsuarioLogado();
        if (!logado || !logado.token) {
            mostrarAviso(opcoes.pedirLogin, { texto: 'Entrar', href: 'login.html?retorno=' + encodeURIComponent(opcoes.retorno) });
            return;
        }
        if (form) { // segundo clique fecha
            form.remove();
            form = null;
            botao.setAttribute('aria-expanded', 'false');
            return;
        }
        form = criarFormDenuncia(botao, opcoes, () => { form = null; });
        container.append(form);
        botao.setAttribute('aria-expanded', 'true');
        form.querySelector('select').focus();
    });
}

function criarFormDenuncia(botao, opcoes, aoFechar) {
    const form = criar('form', 'av-denuncia');
    form.noValidate = true;
    const idCampo = 'motivo-' + opcoes.id;
    const rotulo = criar('label', null, opcoes.pergunta);
    rotulo.htmlFor = idCampo;
    const motivo = criar('select');
    motivo.id = idCampo;
    [['', 'Escolha o motivo'], ...opcoes.motivos].forEach(([valor, texto]) => {
        const opcao = criar('option', null, texto);
        opcao.value = valor;
        motivo.append(opcao);
    });
    const detalhe = criar('textarea');
    detalhe.maxLength = 300;
    detalhe.rows = 2;
    detalhe.placeholder = 'Detalhe (opcional)';
    detalhe.setAttribute('aria-label', 'Detalhe da denúncia (opcional)');
    const contador = criar('div', 'av-contador', '0/300');
    detalhe.addEventListener('input', () => { contador.textContent = `${detalhe.value.length}/300`; });

    const enviar = criar('button', 'av-btn primario', 'Enviar denúncia');
    enviar.type = 'submit';
    const cancelar = criar('button', 'av-btn', 'Cancelar');
    cancelar.type = 'button';
    const acoes = criar('div', 'av-acoes');
    acoes.append(enviar, cancelar);
    const status = criar('p', 'av-status');
    status.setAttribute('role', 'status');
    status.setAttribute('aria-live', 'polite');
    form.append(rotulo, motivo, detalhe, contador, acoes, status);

    function fechar() {
        form.remove();
        botao.setAttribute('aria-expanded', 'false');
        aoFechar();
    }
    cancelar.addEventListener('click', fechar);

    // Denúncia registrada (ou já feita antes): o botão fica travado e a caixa vira só a mensagem
    function concluir(texto) {
        botao.disabled = true;
        botao.textContent = 'Denunciada';
        botao.setAttribute('aria-expanded', 'false');
        form.replaceChildren(criar('p', 'av-status', texto));
    }

    form.addEventListener('submit', async (evento) => {
        evento.preventDefault();
        status.classList.remove('erro');
        if (!motivo.value) {
            status.textContent = 'Escolha o motivo da denúncia.';
            status.classList.add('erro');
            return;
        }
        enviar.disabled = true;
        status.textContent = 'Enviando…';
        try {
            await chamarApiAutenticada(opcoes.rota, { method: 'POST', corpo: { motivo: motivo.value, detalhe: detalhe.value.trim() || null } });
            concluir('Denúncia enviada. Obrigado! A moderação vai analisar.');
        } catch (erro) {
            if (erro instanceof ErroApi && erro.status === 401) {
                fechar();
                mostrarAviso('Sua sessão expirou. Entre novamente para denunciar.', { texto: 'Entrar', href: 'login.html?retorno=' + encodeURIComponent(opcoes.retorno) });
                return;
            }
            if (erro instanceof ErroApi && erro.message === opcoes.jaDenunciou) {
                concluir(erro.message);
                return;
            }
            status.textContent = mensagemDoErro(erro);
            status.classList.add('erro');
            enviar.disabled = false;
        }
    });
    return form;
}

/**
 * Seção "Avaliações" do perfil:
 *  - média e total (públicos);
 *  - formulário para quem está logado como usuário (nota 1 a 5 + análise opcional; dá para editar e excluir);
 *  - lista de 5 em 5, com o botão "Mostrar mais avaliações".
 */
function iniciarAvaliacoes(empresa) {
    const secao = document.getElementById('avaliacoes');
    if (!secao) return;

    const TAMANHO = 5;
    const base = `/empresas/${empresa.id}/avaliacoes`;
    const estado = { proxima: 0, vistos: new Set(), carregando: false, minha: null };

    const titulo = criar('h2', null, 'Avaliações');
    const resumo = criar('div', 'av-resumo');
    const areaForm = criar('div', 'av-form');
    const lista = criar('div', 'av-lista');
    const aviso = criar('p', 'av-aviso');
    aviso.hidden = true;
    const botaoMais = criar('button', 'av-mais', 'Mostrar mais avaliações');
    botaoMais.type = 'button';
    botaoMais.hidden = true;
    secao.replaceChildren(titulo, resumo, areaForm, lista, aviso, botaoMais);
    secao.hidden = false;
    // Veio de "Editar no perfil" (perfil.html?id=..#avaliacoes): a seção só aparece agora, então rola até ela
    if (window.location.hash === '#avaliacoes') secao.scrollIntoView();

    // ---------- média ----------
    function desenharResumo(media, total) {
        if (!total) {
            resumo.replaceChildren(criar('p', 'vazio', 'Ainda não há avaliações para esta empresa.'));
            return;
        }
        const bloco = criar('div', 'av-media-bloco');
        bloco.append(criar('div', 'av-media', formatarNota(media)));
        const direita = criar('div', 'av-media-info');
        direita.append(criarEstrelas(media, `Nota média ${formatarNota(media)} de 5`), criar('div', 'av-total', pluralizar(total, 'avaliação', 'avaliações')));
        bloco.append(direita);
        resumo.replaceChildren(bloco);
    }

    // ---------- lista paginada ----------
    async function carregar(recomecar) {
        if (estado.carregando) return;
        estado.carregando = true;
        if (recomecar) {
            estado.proxima = 0;
            estado.vistos.clear();
        }
        botaoMais.disabled = true;
        aviso.hidden = true;
        try {
            const dados = await getJson(`${API_URL}${base}?pagina=${estado.proxima}&tamanho=${TAMANHO}`);
            if (recomecar) lista.replaceChildren();

            desenharResumo(dados.notaMedia, dados.total);
            atualizarNotaDoTopo(dados.notaMedia, dados.total);

            dados.conteudo.forEach((av) => {
                if (estado.vistos.has(av.id)) return; // alguém avaliou no meio do caminho e deslocou a página
                estado.vistos.add(av.id);
                lista.append(comDenuncia(criarItemAvaliacao(av), av));
            });
            estado.proxima = dados.pagina + 1;

            const faltam = Math.max(0, dados.total - estado.vistos.size);
            botaoMais.hidden = estado.proxima >= dados.totalPaginas;
            botaoMais.textContent = faltam > 0 ? `Mostrar mais avaliações (${faltam})` : 'Mostrar mais avaliações';
        } catch (erro) {
            aviso.textContent = mensagemDoErro(erro);
            aviso.hidden = false;
            botaoMais.hidden = lista.children.length === 0 ? true : botaoMais.hidden;
        } finally {
            estado.carregando = false;
            botaoMais.disabled = false;
        }
    }
    botaoMais.addEventListener('click', () => carregar(false));

    // ---------- denunciar uma avaliação ----------
    // Qualquer pessoa ou empresa logada pode denunciar (menos a própria avaliação). O admin modera pelo painel.

    // CR-19: ids das avaliações desta empresa que a conta logada já denunciou (pedido uma vez só por página).
    // Sem login, admin ou erro: conjunto vazio, e os botões ficam como estão (o servidor continua recusando a repetida).
    async function buscarDenunciadas() {
        const usuario = obterUsuarioLogado();
        if (!usuario || !usuario.token || usuario.tipoPerfil === 'ADMIN') return new Set();
        try {
            return new Set(await chamarApiAutenticada(`${base}/denunciadas-por-mim`));
        } catch (_) {
            return new Set();
        }
    }
    const denunciadas = buscarDenunciadas();

    function comDenuncia(item, av) {
        const usuario = obterUsuarioLogado();
        if (usuario && usuario.tipoPerfil === 'ADMIN') return item;
        if (estado.minha && estado.minha.id === av.id) return item;

        const botao = criar('button', 'av-denunciar', 'Denunciar');
        botao.dataset.denunciar = String(av.id);
        item.append(botao);
        // CR-19: já denunciada por esta conta (em outra visita): mostra "Denunciada" no lugar do botão
        denunciadas.then((ids) => {
            if (!ids.has(av.id)) return;
            botao.disabled = true;
            botao.textContent = 'Denunciada';
        });
        ligarBotaoDenuncia(botao, item, {
            id: 'av-' + av.id,
            pergunta: 'Por que esta avaliação deve ser revista?',
            motivos: MOTIVOS_DENUNCIA_AVALIACAO,
            rota: `/avaliacoes/${av.id}/denuncias`,
            jaDenunciou: 'Você já denunciou esta avaliação.',
            pedirLogin: 'Entre na sua conta para denunciar uma avaliação.',
            retorno: 'perfil.html?id=' + empresa.id
        });
        return item;
    }

    // ---------- formulário ----------
    function desenharFormularioDeslogado(mensagem) {
        const caixa = criar('div', 'av-convite');
        caixa.append(criar('p', null, mensagem || 'Entre na sua conta para avaliar esta empresa.'));
        const acoes = criar('div', 'av-convite-acoes');
        const entrar = criar('a', 'av-btn primario', 'Entrar para avaliar');
        entrar.href = 'login.html?retorno=' + encodeURIComponent('perfil.html?id=' + empresa.id);
        const cadastrar = criar('a', 'av-btn', 'Criar conta');
        cadastrar.href = 'cadastro.html';
        acoes.append(entrar, cadastrar);
        caixa.append(acoes);
        areaForm.replaceChildren(caixa);
    }

    function desenharFormulario(mensagem, mensagemErro) {
        const minha = estado.minha;
        let nota = minha ? minha.nota : 0;

        const caixa = criar('form', 'av-caixa');
        caixa.noValidate = true;
        caixa.append(criar('h3', null, minha ? 'Sua avaliação' : 'Avalie esta empresa'));
        if (minha && minha.oculta) {
            caixa.append(criar('p', 'av-oculta', 'Sua avaliação foi ocultada pela moderação e não aparece para as outras pessoas.'));
        }

        // estrelas clicáveis (radiogroup acessível)
        const grupo = criar('div', 'nota-input');
        grupo.setAttribute('role', 'radiogroup');
        grupo.setAttribute('aria-label', 'Sua nota de 1 a 5');
        const legenda = criar('span', 'nota-legenda');
        const botoes = [1, 2, 3, 4, 5].map((n) => {
            const b = criar('button', 'nota-btn', '★');
            b.type = 'button';
            b.setAttribute('role', 'radio');
            b.setAttribute('aria-label', `${n} ${n === 1 ? 'estrela' : 'estrelas'}: ${ROTULOS_NOTA[n]}`);
            b.addEventListener('click', () => { nota = n; pintar(); });
            b.addEventListener('mouseenter', () => pintar(n));
            return b;
        });
        function pintar(previa) {
            const ate = previa || nota;
            botoes.forEach((b, i) => {
                b.classList.toggle('ativa', i < ate);
                b.setAttribute('aria-checked', String(i + 1 === nota));
            });
            legenda.textContent = ate ? `${ate} de 5 · ${ROTULOS_NOTA[ate]}` : 'Toque nas estrelas para dar a sua nota';
        }
        grupo.addEventListener('mouseleave', () => pintar());
        grupo.append(...botoes, legenda);
        pintar();

        // análise opcional
        const campo = criar('textarea', 'av-texto-campo');
        campo.maxLength = 1000;
        campo.rows = 4;
        campo.placeholder = 'Conte como foi usar os serviços ou produtos desta empresa (opcional)';
        campo.value = minha && minha.comentario ? minha.comentario : '';
        const contador = criar('div', 'av-contador', `${campo.value.length}/1000`);
        campo.addEventListener('input', () => { contador.textContent = `${campo.value.length}/1000`; });

        const status = criar('p', 'av-status');
        status.setAttribute('role', 'status');
        status.setAttribute('aria-live', 'polite');
        if (mensagem) status.textContent = mensagem;
        if (mensagemErro) { status.textContent = mensagemErro; status.classList.add('erro'); }

        const acoes = criar('div', 'av-acoes');
        const enviar = criar('button', 'av-btn primario', minha ? 'Atualizar avaliação' : 'Enviar avaliação');
        enviar.type = 'submit';
        acoes.append(enviar);
        let excluir = null;
        if (minha) {
            excluir = criar('button', 'av-btn perigo', 'Excluir minha avaliação');
            excluir.type = 'button';
            acoes.append(excluir);
        }

        caixa.append(grupo, campo, contador, acoes, status);
        areaForm.replaceChildren(caixa);

        function falhou(erro) {
            if (erro instanceof ErroApi && erro.status === 401) {
                desenharFormularioDeslogado('Sua sessão expirou. Entre novamente para avaliar.');
                return;
            }
            status.textContent = mensagemDoErro(erro);
            status.classList.add('erro');
            enviar.disabled = false;
            if (excluir) excluir.disabled = false;
        }

        caixa.addEventListener('submit', async (evento) => {
            evento.preventDefault();
            status.classList.remove('erro');
            if (!nota) {
                status.textContent = 'Escolha uma nota de 1 a 5.';
                status.classList.add('erro');
                return;
            }
            enviar.disabled = true;
            if (excluir) excluir.disabled = true;
            status.textContent = 'Salvando…';
            try {
                estado.minha = await chamarApiAutenticada(`${base}/minha`, { method: 'PUT', corpo: { nota, comentario: campo.value.trim() || null } });
                desenharFormulario('Avaliação salva! Obrigado por ajudar outras pessoas.');
                carregar(true);
            } catch (erro) {
                falhou(erro);
            }
        });

        if (excluir) {
            excluir.addEventListener('click', async () => {
                if (!await confirmar({
                    titulo: 'Excluir a sua avaliação?',
                    texto: 'A sua nota e o seu comentário sobre esta empresa são apagados. Depois você pode avaliar de novo, se quiser.',
                    acao: 'Excluir avaliação'
                })) return;
                enviar.disabled = true;
                excluir.disabled = true;
                try {
                    await chamarApiAutenticada(`${base}/minha`, { method: 'DELETE' });
                    estado.minha = null;
                    desenharFormulario('Avaliação excluída.');
                    carregar(true);
                } catch (erro) {
                    falhou(erro);
                }
            });
        }
    }

    async function prepararFormulario() {
        const usuario = obterUsuarioLogado();
        if (!usuario || !usuario.token) {
            desenharFormularioDeslogado();
            return;
        }
        if (usuario.tipoPerfil !== 'USUARIO') {
            areaForm.replaceChildren(criar('p', 'vazio', usuario.tipoPerfil === 'ADMIN'
                ? 'A conta de administrador não avalia empresas.'
                : 'Contas de empresa não podem avaliar outras empresas.'));
            return;
        }
        areaForm.replaceChildren(criar('p', 'vazio', 'Carregando…'));
        try {
            estado.minha = await chamarApiAutenticada(`${base}/minha`);
            // a lista pode ter chegado antes: ninguém denuncia a própria avaliação
            if (estado.minha) {
                const proprio = lista.querySelector(`[data-denunciar="${estado.minha.id}"]`);
                if (proprio) proprio.remove();
            }
            desenharFormulario();
        } catch (erro) {
            if (erro instanceof ErroApi && erro.status === 401) {
                desenharFormularioDeslogado('Sua sessão expirou. Entre novamente para avaliar.');
            } else {
                estado.minha = null;
                desenharFormulario(null, mensagemDoErro(erro));
            }
        }
    }

    desenharResumo(empresa.notaMedia, empresa.totalAvaliacoes);
    prepararFormulario();
    carregar(true);
}

async function iniciarPerfil() {
    const raiz = document.getElementById('perfilConteudo');
    if (!raiz) return;

    // "Voltar" desfaz a navegação (mantém os filtros da busca); se a página foi aberta direto, vai para a busca
    document.getElementById('btnVoltar').addEventListener('click', (evento) => {
        if (history.length > 1) {
            evento.preventDefault();
            history.back();
        }
    });

    const linkBusca = () => {
        const link = criar('a', null, 'Ver todas as empresas');
        link.href = 'busca.html';
        return link;
    };

    const id = new URLSearchParams(location.search).get('id');
    if (!/^\d{1,18}$/.test(id || '')) {
        mostrarMensagem(raiz, 'Empresa não encontrada', 'O endereço desta página parece estar incompleto.', false, linkBusca());
        document.title = 'Empresa não encontrada | NexSite';
        return;
    }

    let empresa;
    try {
        empresa = await getJson(`${API_URL}/empresas/${id}`);
    } catch (erro) {
        if (erro instanceof ErroApi && erro.status === 404) {
            mostrarMensagem(raiz, 'Empresa não encontrada', 'Ela pode ter sido removida ou o endereço está incorreto.', false, linkBusca());
            document.title = 'Empresa não encontrada | NexSite';
        } else {
            mostrarMensagem(raiz, 'Não foi possível carregar a empresa', mensagemDoErro(erro), true);
        }
        return;
    }

    document.title = `${empresa.nome} | NexSite`;
    definirDescricaoDaPagina(descricaoDoPerfil(empresa));
    raiz.replaceChildren(montarPerfil(empresa));
    atualizarNotaDoTopo(empresa.notaMedia, empresa.totalAvaliacoes);

    // Painel de desempenho da empresa: conta a visita e os cliques em Site / WhatsApp / Ligar
    registrarEvento(empresa.id, 'VISITA');
    const TIPO_DO_CONTATO = { site: 'SITE', whats: 'WHATSAPP', ligar: 'LIGAR' };
    raiz.querySelectorAll('.acao, .pb-acao').forEach((link) => {
        const tipo = Object.keys(TIPO_DO_CONTATO).find((classe) => link.classList.contains(classe));
        if (tipo) link.addEventListener('click', () => registrarEvento(empresa.id, TIPO_DO_CONTATO[tipo]));
    });
    iniciarAvaliacoes(empresa);

    // Se quem está vendo é o DONO desta empresa, mostra o atalho para editar
    const logado = obterUsuarioLogado();
    if (logado && logado.token && logado.tipoPerfil === 'EMPRESA') {
        chamarApiAutenticada('/empresas/minha').then((minha) => {
            if (!minha || minha.id !== empresa.id) return;
            // a própria empresa não se denuncia
            const denunciar = raiz.querySelector('.p-denuncia');
            if (denunciar) denunciar.remove();
            const editar = criar('a', 'p-editar', '✎ Editar minha empresa');
            editar.href = 'editar-empresa.html';
            raiz.querySelector('.p-head').append(editar);
        }).catch(() => { /* sem o atalho: o perfil segue normal */ });
    }

    // botão "Favoritar": o estado vem do servidor; o clique salva
    // (são dois botões: o do topo e o da barra fixa do celular; os dois mostram sempre o mesmo estado)
    const botoesFavorito = [raiz.querySelector('.p-fav'), raiz.querySelector('.pb-fav')].filter(Boolean);
    const pintarFavoritos = () => botoesFavorito.forEach((b) => pintarCoracao(b, ehFavorita(empresa.id)));
    botoesFavorito.forEach((botao) => botao.addEventListener('click', async () => {
        await alternarFavorito(botao, empresa.id, 'perfil.html?id=' + empresa.id);
        pintarFavoritos();
    }));
    carregarFavoritos().then(pintarFavoritos);
    if (raiz.querySelector('.p-barra')) document.body.classList.add('tem-barra-contato');

    // ---- outras empresas da mesma categoria (sem repetir esta) ----
    try {
        const resposta = await getJson(`${API_URL}/empresas?categorias=${encodeURIComponent(empresa.categoria)}&tamanho=5`);
        const outras = resposta.conteudo.filter((e) => e.id !== empresa.id).slice(0, 3);
        if (outras.length) {
            document.getElementById('tituloSimilares').textContent = `Outras empresas em ${empresa.categoriaRotulo}`;
            document.getElementById('gridSimilares').replaceChildren(...outras.map(criarCartaoDestaque));
            document.getElementById('similares').hidden = false;
        }
    } catch (_) { /* sem sugestões: o perfil continua completo */ }
}
