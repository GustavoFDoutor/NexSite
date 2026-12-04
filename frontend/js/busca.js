// =====================================================================
// NexSite: busca (busca.html) e tela de filtros do celular (filtros.html).
// Carregado depois de js/config.js e js/nucleo.js, que trazem as funções comuns (criar, getJson, sessão...).
// Tudo que vem da API entra na tela com textContent, nunca com innerHTML.
// =====================================================================

// =====================================================================
// FILTROS <-> URL <-> API
// URL da busca: busca.html?categorias=TECNOLOGIA,MARKETING&estado=GO&cidade=Goiânia&precoMin=100&p=2
// (na URL a página começa em 1; na API começa em 0)
// =====================================================================

function filtrosDaUrl(search) {
    const p = new URLSearchParams(search);
    const lista = (nome) => p.getAll(nome).flatMap((v) => v.split(',')).map((v) => v.trim()).filter(Boolean);
    return {
        q: (p.get('q') || '').trim(),
        categorias: lista('categorias'),
        tipos: lista('tipos'),
        estado: (p.get('estado') || '').trim().toUpperCase(),
        cidade: (p.get('cidade') || '').trim(),
        precoMin: (p.get('precoMin') || '').trim(),
        precoMax: (p.get('precoMax') || '').trim(),
        notaMin: (p.get('notaMin') || '').trim(),
        favoritas: p.get('favoritas') === 'true',
        ordem: p.get('ordem') || 'recentes',
        pagina: Math.max(1, parseInt(p.get('p'), 10) || 1)
    };
}

function preencherParametros(p, f) {
    if (f.q) p.set('q', f.q);
    if (f.categorias.length) p.set('categorias', f.categorias.join(','));
    if (f.tipos.length) p.set('tipos', f.tipos.join(','));
    if (f.estado) p.set('estado', f.estado);
    if (f.cidade) p.set('cidade', f.cidade);
    if (f.precoMin !== '') p.set('precoMin', f.precoMin);
    if (f.precoMax !== '') p.set('precoMax', f.precoMax);
    if (f.notaMin !== '') p.set('notaMin', f.notaMin);
    if (f.favoritas) p.set('favoritas', 'true');
}

// Parâmetros da barra de endereço (só o que foge do padrão)
function paramsDaUrl(f) {
    const p = new URLSearchParams();
    preencherParametros(p, f);
    if (f.ordem && f.ordem !== 'recentes') p.set('ordem', f.ordem);
    if (f.pagina > 1) p.set('p', String(f.pagina));
    return p.toString();
}

// Link "Entrar" do filtro de favoritas: depois do login, volta à busca com os filtros atuais e as favoritas marcadas (CR-15)
function linkEntrarComFavoritas(f) {
    return 'login.html?retorno=' + encodeURIComponent('busca.html?' + paramsDaUrl({ ...f, favoritas: true, pagina: 1 }));
}

// Parâmetros da chamada à API
function paramsDaApi(f, tamanho) {
    const p = new URLSearchParams();
    preencherParametros(p, f);
    p.set('ordem', f.ordem || 'recentes');
    p.set('pagina', String(f.pagina - 1));
    p.set('tamanho', String(tamanho));
    return p.toString();
}

function temFiltros(f) {
    return Boolean(f.q || f.categorias.length || f.tipos.length || f.estado || f.cidade || f.precoMin !== '' || f.precoMax !== '' || f.notaMin !== '' || f.favoritas);
}

// Descarta da URL valores que o back-end não reconhece (evita erro 400 por URL editada à mão)
function sanearFiltros(f, opcoes) {
    const categorias = new Set(opcoes.categorias.map((o) => o.valor));
    const tipos = new Set(opcoes.tipos.map((o) => o.valor));
    f.categorias = f.categorias.filter((v) => categorias.has(v));
    f.tipos = f.tipos.filter((v) => tipos.has(v));
    if (!['recentes', 'melhores', 'nome', 'preco'].includes(f.ordem)) f.ordem = 'recentes';
    if (!UFS_FALLBACK.some((uf) => uf.sigla === f.estado)) f.estado = ''; // só as 27 siglas reais
    if (f.precoMin !== '' && !(Number(f.precoMin) >= 0)) f.precoMin = '';
    if (f.precoMax !== '' && !(Number(f.precoMax) >= 0)) f.precoMax = '';
    // "4.0" vira "4"; só valores que o filtro oferece são aceitos (evita erro 400 por URL editada à mão)
    if (f.notaMin !== '') f.notaMin = String(Number(f.notaMin));
    if (!OPCOES_NOTA.some((o) => o.valor === f.notaMin)) f.notaMin = '';
    return f;
}

// =====================================================================
// PÁGINA DE BUSCA (barra lateral + resultados paginados)
// =====================================================================

async function iniciarBusca() {
    const lista = document.getElementById('listaEmpresas');
    if (!lista) return;

    const elContagem = document.getElementById('contagemResultados');
    const elPaginacao = document.getElementById('paginacao');
    const elCategorias = document.getElementById('filtroCategorias');
    const elTipos = document.getElementById('filtroTipos');
    const elPrecoMin = document.getElementById('filtroPrecoMin');
    const elPrecoMax = document.getElementById('filtroPrecoMax');
    const elErroPreco = document.getElementById('erroPreco');
    const elNota = document.getElementById('filtroNota');
    const elDicaNota = document.getElementById('dicaNota');
    const elFavoritas = document.getElementById('filtroFavoritas');
    const elDicaFavoritas = document.getElementById('dicaFavoritas');
    const elOrdenar = document.getElementById('ordenar');
    const elNotaOrdem = document.getElementById('notaOrdem');
    const campoBusca = document.querySelector('.search-bar input[type="text"]');
    const formBusca = document.querySelector('.search-bar');

    let f = filtrosDaUrl(location.search);
    let queryAtual = location.search;   // a URL pode não aceitar replaceState (arquivo aberto direto do disco)
    let requisicao = 0;                 // numera as consultas, para ignorar respostas atrasadas
    let localidadePronta = false;

    document.getElementById('btnFiltrarMobile').addEventListener('click', () => {
        location.href = 'filtros.html' + queryAtual;
    });

    // ---- opções vindas do back-end ----
    let opcoes;
    try {
        opcoes = await carregarOpcoes();
    } catch (erro) {
        elContagem.textContent = '';
        mostrarMensagem(lista, 'Não foi possível carregar a página', mensagemDoErro(erro), true);
        return;
    }
    sanearFiltros(f, opcoes);

    // ---- montar a barra lateral ----
    function montarChecks(container, itens, selecionados) {
        container.replaceChildren();
        itens.forEach((item) => {
            const rotulo = criar('label', 'check-row');
            const caixa = document.createElement('input');
            caixa.type = 'checkbox';
            caixa.value = item.valor;
            caixa.checked = selecionados.includes(item.valor);
            rotulo.append(caixa, document.createTextNode(' ' + item.rotulo));
            container.append(rotulo);
        });
        container.addEventListener('change', aplicar);
    }
    const lerChecks = (container) => Array.from(container.querySelectorAll('input:checked')).map((i) => i.value);

    montarChecks(elCategorias, opcoes.categorias, f.categorias);
    montarChecks(elTipos, opcoes.tipos, f.tipos);
    // grupo "Avaliação": uma escolha só (Qualquer nota, 4,5 ou mais, 4 ou mais...)
    [{ valor: '', rotulo: 'Qualquer nota' }, ...OPCOES_NOTA].forEach((opcao) => {
        const rotulo = criar('label', 'check-row');
        const radio = document.createElement('input');
        radio.type = 'radio';
        radio.name = 'notaMin';
        radio.value = opcao.valor;
        radio.checked = opcao.valor === f.notaMin;
        rotulo.append(radio);
        if (opcao.valor) rotulo.append(criarEstrelas(Number(opcao.valor), `${opcao.rotulo.replace(' ou mais', '')} estrelas ou mais`));
        rotulo.append(document.createTextNode(' ' + opcao.rotulo));
        elNota.append(rotulo);
    });
    elNota.addEventListener('change', aplicar);
    elDicaNota.hidden = f.notaMin === '';

    // grupo "Favoritas": só funciona para contas de usuário logadas (as favoritas ficam salvas no servidor)
    // CR-15: o link "Entrar" leva os filtros atuais; sincronizarUrl() atualiza o endereço a cada mudança
    let entrarFavoritas = null;
    const atualizarEntrarFavoritas = () => {
        if (entrarFavoritas) entrarFavoritas.href = linkEntrarComFavoritas(f);
    };
    function configurarFavoritas() {
        const usuario = obterUsuarioLogado();
        elFavoritas.checked = f.favoritas;
        elDicaFavoritas.hidden = true;
        elFavoritas.disabled = false;
        if (!usuario || !usuario.token) {
            elFavoritas.disabled = true;
            entrarFavoritas = criar('a', null, 'Entrar');
            atualizarEntrarFavoritas();
            elDicaFavoritas.replaceChildren(document.createTextNode('Entre na sua conta para filtrar pelas suas favoritas. '), entrarFavoritas);
            elDicaFavoritas.hidden = false;
        } else if (usuario.tipoPerfil !== 'USUARIO') {
            elFavoritas.disabled = true;
            elDicaFavoritas.textContent = 'Disponível só para contas de usuário.';
            elDicaFavoritas.hidden = false;
        }
    }
    configurarFavoritas();
    elFavoritas.addEventListener('change', aplicar);

    elPrecoMin.value = f.precoMin;
    elPrecoMax.value = f.precoMax;
    elOrdenar.value = f.ordem;
    if (campoBusca) campoBusca.value = f.q;

    const seletor = criarSeletorLocalidade({
        estado: document.getElementById('filtroEstado'),
        cidade: document.getElementById('filtroCidade'),
        cidadeTexto: document.getElementById('filtroCidadeTexto'),
        rotuloEstado: 'Todos os estados',
        rotuloCidade: 'Todas as cidades',
        aoMudar: () => aplicar()
    });

    // ---- ler a tela / sincronizar ----
    function lerFiltrosDaTela() {
        f.categorias = lerChecks(elCategorias);
        f.tipos = lerChecks(elTipos);
        if (localidadePronta) {
            f.estado = seletor.obterEstado();
            f.cidade = seletor.obterCidade();
        }
        f.precoMin = elPrecoMin.value.trim();
        f.precoMax = elPrecoMax.value.trim();
        const marcada = elNota.querySelector('input:checked');
        f.notaMin = marcada ? marcada.value : '';
        elDicaNota.hidden = f.notaMin === '';
        f.favoritas = elFavoritas.checked;
        f.ordem = elOrdenar.value;
    }

    function precoValido() {
        const invalido = f.precoMin !== '' && f.precoMax !== '' && Number(f.precoMin) > Number(f.precoMax);
        elErroPreco.hidden = !invalido;
        return !invalido;
    }

    function sincronizarUrl() {
        const qs = paramsDaUrl(f);
        queryAtual = qs ? '?' + qs : '';
        atualizarEntrarFavoritas();
        try {
            history.replaceState(null, '', location.pathname + queryAtual);
        } catch (_) { /* arquivo aberto direto do disco: o navegador não deixa mexer na URL */ }
    }

    function aplicar() {
        lerFiltrosDaTela();
        f.pagina = 1;
        if (!precoValido()) return;
        sincronizarUrl();
        buscar();
    }
    const aplicarComAtraso = atrasar(aplicar, 400);

    elPrecoMin.addEventListener('input', aplicarComAtraso);
    elPrecoMax.addEventListener('input', aplicarComAtraso);
    elOrdenar.addEventListener('change', aplicar);

    if (formBusca) {
        formBusca.addEventListener('submit', (e) => {
            e.preventDefault();
            lerFiltrosDaTela();
            f.q = campoBusca.value.trim();
            f.pagina = 1;
            if (!precoValido()) return;
            sincronizarUrl();
            buscar();
        });
    }

    async function limparTudo() {
        f = { ...f, q: '', categorias: [], tipos: [], estado: '', cidade: '', precoMin: '', precoMax: '', notaMin: '', favoritas: false, pagina: 1 };
        elFavoritas.checked = false;
        elNota.querySelectorAll('input').forEach((i) => { i.checked = i.value === ''; });
        elDicaNota.hidden = true;
        elCategorias.querySelectorAll('input').forEach((i) => { i.checked = false; });
        elTipos.querySelectorAll('input').forEach((i) => { i.checked = false; });
        elPrecoMin.value = '';
        elPrecoMax.value = '';
        elErroPreco.hidden = true;
        if (campoBusca) campoBusca.value = '';
        if (localidadePronta) await seletor.definir('', '');
        sincronizarUrl();
        buscar();
    }
    document.getElementById('limparFiltros').addEventListener('click', limparTudo);

    // favoritar: fica salvo no servidor (precisa estar logado como usuário)
    lista.addEventListener('click', async (e) => {
        const botao = e.target.closest('.co-fav');
        if (!botao) return;
        const empresaId = Number(botao.dataset.id);
        const mudou = await alternarFavorito(botao, empresaId, 'busca.html' + queryAtual);
        // em "Só as minhas favoritas", quem foi desfavoritada sai da lista (busca de novo: total e páginas ficam certos)
        if (mudou && f.favoritas && !ehFavorita(empresaId)) buscar();
    });

    function mostrarFavoritasIndisponiveis() {
        const usuario = obterUsuarioLogado();
        if (usuario && usuario.token) { // conta de empresa ou de administrador
            mostrarMensagem(lista, 'Favoritas indisponíveis', msgNaoFavorita(usuario), false);
            return;
        }
        const entrar = criar('a', null, 'Entrar');
        entrar.href = 'login.html?retorno=' + encodeURIComponent('busca.html' + queryAtual);
        mostrarMensagem(lista, 'Entre para ver as suas favoritas', 'Faça login para guardar e filtrar as empresas que você mais gosta.', false, entrar);
    }

    // ---- consulta e desenho ----
    async function buscar() {
        const id = ++requisicao;
        lista.classList.add('carregando');
        elNotaOrdem.hidden = f.ordem !== 'melhores'; // explica o critério de "Mais bem avaliadas"
        try {
            // "Só as minhas favoritas" depende de quem está logado
            if (f.favoritas && !usuarioPodeFavoritar()) {
                elContagem.textContent = '';
                elPaginacao.replaceChildren();
                mostrarFavoritasIndisponiveis();
                return;
            }
            const caminho = `/empresas?${paramsDaApi(f, TAMANHO_PAGINA)}`;
            const [dados] = await Promise.all([
                f.favoritas ? chamarApiAutenticada(caminho) : getJson(API_URL + caminho),
                carregarFavoritos() // para os corações já saírem pintados
            ]);
            if (id !== requisicao) return;

            // página pedida na URL além do fim: volta para a última
            if (dados.conteudo.length === 0 && dados.totalElementos > 0 && f.pagina > dados.totalPaginas) {
                f.pagina = dados.totalPaginas;
                sincronizarUrl();
                return buscar();
            }
            desenhar(dados);
        } catch (erro) {
            if (id !== requisicao) return;
            elContagem.textContent = '';
            elPaginacao.replaceChildren();
            if (f.favoritas && erro instanceof ErroApi && erro.status === 401) {
                configurarFavoritas(); // a sessão venceu: o grupo vira "Entrar"
                mostrarFavoritasIndisponiveis();
            } else {
                mostrarMensagem(lista, 'Não foi possível carregar as empresas', mensagemDoErro(erro), true);
            }
        } finally {
            if (id === requisicao) lista.classList.remove('carregando');
        }
    }

    function desenhar(dados) {
        const total = dados.totalElementos;
        elContagem.replaceChildren(criar('b', null, total.toLocaleString('pt-BR')), document.createTextNode(total === 1 ? ' empresa encontrada' : ' empresas encontradas'));

        if (dados.conteudo.length === 0) {
            if (f.favoritas && !temFiltros({ ...f, favoritas: false })) {
                const todas = criar('button', null, 'Ver todas as empresas');
                todas.type = 'button';
                todas.addEventListener('click', () => { elFavoritas.checked = false; aplicar(); });
                mostrarMensagem(lista, 'Você ainda não favoritou nenhuma empresa', 'Toque no ♡ de uma empresa para guardá-la aqui.', false, todas);
            } else if (temFiltros(f)) {
                const limpar = criar('button', null, 'Limpar filtros');
                limpar.type = 'button';
                limpar.addEventListener('click', limparTudo);
                mostrarMensagem(lista, 'Nenhuma empresa encontrada', 'Tente remover algum filtro ou buscar por outro termo.', false, limpar);
            } else {
                const cadastrar = criar('a', null, 'Cadastrar minha empresa');
                cadastrar.href = 'cadastro.html';
                mostrarMensagem(lista, 'Ainda não há empresas cadastradas', 'Seja a primeira a aparecer por aqui.', false, cadastrar);
            }
            elPaginacao.replaceChildren();
            return;
        }

        lista.replaceChildren(...dados.conteudo.map(criarCartaoLista));
        desenharPaginacao(f.pagina, dados.totalPaginas);
    }

    function numerosDePagina(atual, total) {
        if (total <= 7) return Array.from({ length: total }, (_, i) => i + 1);
        const conjunto = new Set([1, total, atual - 1, atual, atual + 1]);
        const numeros = Array.from(conjunto).filter((n) => n >= 1 && n <= total).sort((a, b) => a - b);
        const saida = [];
        numeros.forEach((n, i) => {
            if (i > 0 && n - numeros[i - 1] > 1) saida.push('…');
            saida.push(n);
        });
        return saida;
    }

    function desenharPaginacao(atual, total) {
        elPaginacao.replaceChildren();
        if (total <= 1) return;

        const botao = (texto, pagina, ativo, desativado, rotuloAcessivel) => {
            const b = criar('button', 'page-btn' + (ativo ? ' active' : ''), texto);
            b.type = 'button';
            b.disabled = Boolean(desativado);
            if (rotuloAcessivel) b.setAttribute('aria-label', rotuloAcessivel);
            if (ativo) b.setAttribute('aria-current', 'page');
            b.addEventListener('click', () => {
                f.pagina = pagina;
                sincronizarUrl();
                window.scrollTo({ top: 0, behavior: 'smooth' });
                buscar();
            });
            return b;
        };

        elPaginacao.append(botao('←', atual - 1, false, atual === 1, 'Página anterior'));
        numerosDePagina(atual, total).forEach((n) => {
            elPaginacao.append(n === '…' ? criar('span', 'page-gap', '…') : botao(String(n), n, n === atual, false));
        });
        elPaginacao.append(botao('→', atual + 1, false, atual === total, 'Próxima página'));
    }

    // ---- começa: busca já com os filtros da URL; a localidade carrega em paralelo ----
    buscar();
    await seletor.iniciar();
    await seletor.definir(f.estado, f.cidade);
    localidadePronta = true;
}

// =====================================================================
// TELA DE FILTROS (versão celular)
// =====================================================================

async function iniciarFiltrosMobile() {
    const chipsCategorias = document.getElementById('chipsCategorias');
    if (!chipsCategorias) return;

    const chipsTipos = document.getElementById('chipsTipos');
    const listaOrdem = document.getElementById('listaOrdem');
    const elPrecoMin = document.getElementById('filtroPrecoMin');
    const elPrecoMax = document.getElementById('filtroPrecoMax');
    const elErroPreco = document.getElementById('erroPreco');
    const chipsNota = document.getElementById('chipsNota');
    const elDicaNota = document.getElementById('dicaNota');
    const chipsFavoritas = document.getElementById('chipsFavoritas');
    const elDicaFavoritas = document.getElementById('dicaFavoritas');
    const btnVer = document.getElementById('btnVer');
    const original = location.search; // filtros que a página de busca já tinha

    document.getElementById('btnFechar').href = 'busca.html' + original;
    document.getElementById('btnCancelar').href = 'busca.html' + original;
    btnVer.href = 'busca.html' + original;

    let f = filtrosDaUrl(original);
    let requisicao = 0;
    let localidadePronta = false;

    let opcoes;
    try {
        opcoes = await carregarOpcoes();
    } catch (erro) {
        chipsCategorias.replaceChildren(criar('p', 'filter-error', mensagemDoErro(erro)));
        return;
    }
    sanearFiltros(f, opcoes);

    function montarChips(container, itens, selecionados) {
        container.replaceChildren();
        itens.forEach((item) => {
            const chip = criar('button', 'chip-option' + (selecionados.includes(item.valor) ? ' active' : ''), item.rotulo);
            chip.type = 'button';
            chip.dataset.valor = item.valor;
            chip.addEventListener('click', () => {
                chip.classList.toggle('active');
                atualizar();
            });
            container.append(chip);
        });
    }
    const lerChips = (container) => Array.from(container.querySelectorAll('.chip-option.active')).map((c) => c.dataset.valor);

    montarChips(chipsCategorias, opcoes.categorias, f.categorias);
    montarChips(chipsTipos, opcoes.tipos, f.tipos);
    // Avaliação: chips de escolha única; tocar no que já está ativo desmarca
    OPCOES_NOTA.forEach((opcao) => {
        const chip = criar('button', 'chip-option' + (opcao.valor === f.notaMin ? ' active' : ''), '★ ' + opcao.curto);
        chip.type = 'button';
        chip.dataset.valor = opcao.valor;
        chip.setAttribute('aria-label', opcao.rotulo + ' estrelas');
        chip.addEventListener('click', () => {
            const ativar = !chip.classList.contains('active');
            chipsNota.querySelectorAll('.chip-option').forEach((c) => c.classList.remove('active'));
            if (ativar) chip.classList.add('active');
            atualizar();
        });
        chipsNota.append(chip);
    });
    elDicaNota.hidden = f.notaMin === '';

    // Favoritas: só contas de usuário logadas
    const chipFavoritas = criar('button', 'chip-option' + (f.favoritas ? ' active' : ''), '♥ Só as minhas favoritas');
    chipFavoritas.type = 'button';
    chipFavoritas.addEventListener('click', () => {
        chipFavoritas.classList.toggle('active');
        atualizar();
    });
    chipsFavoritas.append(chipFavoritas);
    const usuarioLogado = obterUsuarioLogado();
    let entrarFavoritas = null; // CR-15: atualizado em atualizar(), junto com o botão "Ver N empresas"
    if (!usuarioLogado || !usuarioLogado.token) {
        chipFavoritas.disabled = true;
        entrarFavoritas = criar('a', null, 'Entrar');
        entrarFavoritas.href = linkEntrarComFavoritas(f);
        elDicaFavoritas.replaceChildren(document.createTextNode('Entre na sua conta para filtrar pelas suas favoritas. '), entrarFavoritas);
        elDicaFavoritas.hidden = false;
    } else if (usuarioLogado.tipoPerfil !== 'USUARIO') {
        chipFavoritas.disabled = true;
        elDicaFavoritas.textContent = 'Disponível só para contas de usuário.';
        elDicaFavoritas.hidden = false;
    }

    elPrecoMin.value = f.precoMin;
    elPrecoMax.value = f.precoMax;

    function marcarOrdem(valor) {
        listaOrdem.querySelectorAll('.radio-row').forEach((linha) => {
            linha.classList.toggle('selected', linha.dataset.valor === valor);
        });
    }
    marcarOrdem(f.ordem);
    listaOrdem.addEventListener('click', (e) => {
        const linha = e.target.closest('.radio-row');
        if (!linha) return;
        marcarOrdem(linha.dataset.valor);
        atualizar();
    });

    const seletor = criarSeletorLocalidade({
        estado: document.getElementById('filtroEstado'),
        cidade: document.getElementById('filtroCidade'),
        cidadeTexto: document.getElementById('filtroCidadeTexto'),
        rotuloEstado: 'Todos os estados',
        rotuloCidade: 'Todas as cidades',
        aoMudar: () => atualizar()
    });

    function lerFiltrosDaTela() {
        f.categorias = lerChips(chipsCategorias);
        f.tipos = lerChips(chipsTipos);
        if (localidadePronta) {
            f.estado = seletor.obterEstado();
            f.cidade = seletor.obterCidade();
        }
        f.precoMin = elPrecoMin.value.trim();
        f.precoMax = elPrecoMax.value.trim();
        const notaAtiva = chipsNota.querySelector('.chip-option.active');
        f.notaMin = notaAtiva ? notaAtiva.dataset.valor : '';
        elDicaNota.hidden = f.notaMin === '';
        f.favoritas = chipFavoritas.classList.contains('active');
        const marcada = listaOrdem.querySelector('.radio-row.selected');
        f.ordem = marcada ? marcada.dataset.valor : 'recentes';
        f.pagina = 1;
    }

    function precoValido() {
        const invalido = f.precoMin !== '' && f.precoMax !== '' && Number(f.precoMin) > Number(f.precoMax);
        elErroPreco.hidden = !invalido;
        return !invalido;
    }

    // Atualiza o link do botão e o número de empresas ("Ver 12 empresas")
    const contar = atrasar(async () => {
        const id = ++requisicao;
        try {
            const caminho = `/empresas?${paramsDaApi(f, 1)}`;
            const dados = f.favoritas ? await chamarApiAutenticada(caminho) : await getJson(API_URL + caminho);
            if (id !== requisicao) return;
            btnVer.textContent = 'Ver ' + pluralizar(dados.totalElementos, 'empresa', 'empresas');
        } catch (_) {
            if (id === requisicao) btnVer.textContent = 'Ver empresas';
        }
    }, 250);

    function atualizar() {
        lerFiltrosDaTela();
        if (!precoValido()) return;
        const qs = paramsDaUrl(f);
        btnVer.href = 'busca.html' + (qs ? '?' + qs : '');
        if (entrarFavoritas) entrarFavoritas.href = linkEntrarComFavoritas(f);
        contar();
    }

    elPrecoMin.addEventListener('input', atualizar);
    elPrecoMax.addEventListener('input', atualizar);
    btnVer.addEventListener('click', (e) => { if (!precoValido()) e.preventDefault(); });

    document.getElementById('btnLimpar').addEventListener('click', async () => {
        chipsCategorias.querySelectorAll('.chip-option').forEach((c) => c.classList.remove('active'));
        chipsTipos.querySelectorAll('.chip-option').forEach((c) => c.classList.remove('active'));
        chipsNota.querySelectorAll('.chip-option').forEach((c) => c.classList.remove('active'));
        chipFavoritas.classList.remove('active');
        elPrecoMin.value = '';
        elPrecoMax.value = '';
        marcarOrdem('recentes');
        if (localidadePronta) await seletor.definir('', '');
        atualizar();
    });

    contar();
    await seletor.iniciar();
    await seletor.definir(f.estado, f.cidade);
    localidadePronta = true;
}
