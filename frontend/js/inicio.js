// =====================================================================
// NexSite: página inicial (index.html).
// Carregado depois de js/config.js e js/nucleo.js, que trazem as funções comuns (criar, getJson, sessão...).
// Tudo que vem da API entra na tela com textContent, nunca com innerHTML.
// =====================================================================

// =====================================================================
// PÁGINA INICIAL: totais por categoria e empresas recentes (tudo do banco)
// =====================================================================

async function iniciarHome() {
    const resumoHome = document.getElementById('resumoHome');
    if (!resumoHome) return;

    const [resumo, recentes, melhores] = await Promise.allSettled([
        getJson(`${API_URL}/empresas/resumo`),
        // As 4 primeiras vão para "Descubra novos negócios"; as outras são candidatas aos cartões do topo
        getJson(`${API_URL}/empresas?tamanho=${RECENTES_DA_HOME}`),
        // Destaques: as patrocinadas primeiro e depois as mais bem avaliadas (a nota pesa a quantidade de avaliações)
        getJson(`${API_URL}/empresas?ordem=destaques&tamanho=5`)
    ]);

    // ---- totais ----
    if (resumo.status === 'fulfilled') {
        const { total, porCategoria } = resumo.value;

        const quantas = (tile) => porCategoria[tile.dataset.categoria] || 0;
        const tiles = [...document.querySelectorAll('.cat-tile[data-categoria]')];
        tiles.forEach((tile) => {
            tile.querySelector('.cat-count').textContent = pluralizar(quantas(tile), 'empresa', 'empresas');
        });
        // "Explore por categoria": a que tem mais empresas vem primeiro (empate: fica a ordem do HTML)
        if (tiles.length) tiles[0].parentElement.append(...tiles.sort((a, b) => quantas(b) - quantas(a)));

        if (total === 0) {
            resumoHome.textContent = 'Ainda não há empresas cadastradas. Seja a primeira!';
        } else {
            resumoHome.replaceChildren(criar('b', null, total.toLocaleString('pt-BR')), document.createTextNode(total === 1 ? ' empresa na plataforma' : ' empresas na plataforma'));
            const nomes = {};
            document.querySelectorAll('.cat-tile[data-categoria]').forEach((t) => { nomes[t.dataset.categoria] = t.querySelector('.cat-name').textContent; });
            Object.entries(porCategoria)
                .filter(([, n]) => n > 0)
                .sort((a, b) => b[1] - a[1])
                .slice(0, 2)
                .forEach(([categoria, n]) => {
                    resumoHome.append(document.createTextNode(' · '), criar('b', null, n.toLocaleString('pt-BR')), document.createTextNode(` em ${nomes[categoria] || categoria}`));
                });
        }
    }

    const jaNaPagina = new Set(); // ids que já aparecem nas seções de baixo (os cartões do topo não repetem)

    // ---- "Descubra novos negócios": as 4 cadastradas mais recentemente ----
    const empresasRecentes = recentes.status === 'fulfilled' ? recentes.value.conteudo : [];
    const novas = empresasRecentes.slice(0, NOVAS_NA_HOME);
    if (novas.length) {
        novas.forEach((e) => jaNaPagina.add(e.id));
        document.getElementById('gridNovos').replaceChildren(...novas.map(criarCartaoNovo));
        document.getElementById('novos').hidden = false;
    }

    // ---- destaques: patrocinadas e mais bem avaliadas (quem não é patrocinada só entra se já foi avaliada) ----
    if (melhores.status === 'fulfilled') {
        const destaques = melhores.value.conteudo.filter((e) => e.patrocinada || e.totalAvaliacoes > 0);
        if (destaques.length) {
            destaques.forEach((e) => jaNaPagina.add(e.id));
            document.getElementById('gridDestaques').replaceChildren(...destaques.map(criarCartaoDestaque));
            document.getElementById('destaque').hidden = false;
        }
    }

    // ---- cartões decorativos do topo: sorteados entre as que não aparecem embaixo, de categorias diferentes ----
    const cartoesHero = [...document.querySelectorAll('.index-card')];
    const escolhidas = escolherParaOTopo(empresasRecentes.filter((e) => !jaNaPagina.has(e.id)), cartoesHero.length);
    cartoesHero.forEach((cartao, i) => {
        const e = escolhidas[i];
        if (!e) { cartao.hidden = true; return; } // poucas empresas: mostra menos cartões em vez de repetir
        cartao.querySelector('.co-name').textContent = e.nome;
        cartao.querySelector('.co-cat').textContent = `${e.categoriaRotulo} · ${e.cidade}, ${e.estado}`;
        cartao.href = linkPerfil(e);
        cartao.hidden = false;
    });
}

const RECENTES_DA_HOME = 24; // dentro do limite de página da API (50)
const NOVAS_NA_HOME = 4;

// Embaralha as candidatas e pega até "quantas", primeiro uma de cada categoria; se faltar, completa com as outras
function escolherParaOTopo(candidatas, quantas) {
    const lista = [...candidatas];
    for (let i = lista.length - 1; i > 0; i--) { // Fisher-Yates
        const j = Math.floor(Math.random() * (i + 1));
        [lista[i], lista[j]] = [lista[j], lista[i]];
    }
    const escolhidas = [];
    const categorias = new Set();
    lista.forEach((e) => {
        if (escolhidas.length < quantas && !categorias.has(e.categoria)) {
            escolhidas.push(e);
            categorias.add(e.categoria);
        }
    });
    lista.forEach((e) => {
        if (escolhidas.length < quantas && !escolhidas.includes(e)) escolhidas.push(e);
    });
    return escolhidas;
}
