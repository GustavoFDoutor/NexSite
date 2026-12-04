// =====================================================================
// NexSite: Minha conta da pessoa (conta.html).
// Carregado depois de js/config.js e js/nucleo.js, que trazem as funções comuns (criar, getJson, sessão...).
// Tudo que vem da API entra na tela com textContent, nunca com innerHTML.
// =====================================================================

// =====================================================================
// MINHA CONTA (conta.html): dados, favoritas e avaliações da pessoa logada
// =====================================================================

const FAVORITAS_NA_CONTA = 6;
const AVALIACOES_POR_PAGINA = 5;

async function iniciarConta() {
    const conteudo = document.getElementById('contaConteudo');
    if (!conteudo) return;

    const area = document.getElementById('contaEstado');

    function pedirLogin(texto) {
        conteudo.hidden = true;
        const entrar = criar('a', null, 'Entrar');
        entrar.href = 'login.html?retorno=conta.html';
        mostrarMensagem(area, 'Entre para ver a sua conta', texto || 'Faça login para ver seus dados, suas favoritas e suas avaliações.', false, entrar);
    }

    const usuario = obterUsuarioLogado();
    if (!usuario || !usuario.token) {
        pedirLogin();
        return;
    }
    if (usuario.tipoPerfil === 'ADMIN') {
        const painel = criar('a', null, 'Ir para a área do administrador');
        painel.href = 'admin.html';
        mostrarMensagem(area, 'Esta é a conta de administrador', 'O painel e a troca de senha ficam na área do administrador.', false, painel);
        return;
    }
    if (usuario.tipoPerfil !== 'USUARIO') {
        const minhaEmpresa = criar('a', null, 'Ir para Minha empresa');
        minhaEmpresa.href = 'editar-empresa.html';
        mostrarMensagem(area, 'Esta é uma conta de empresa', 'Os dados do anúncio ficam na página "Minha empresa".', false, minhaEmpresa);
        return;
    }

    // Meus dados (vêm do login guardado no navegador; só leitura)
    document.getElementById('contaNome').textContent = usuario.nome;
    document.getElementById('contaEmail').textContent = usuario.email || '—';
    area.replaceChildren();
    conteudo.hidden = false;
    mostrarSegurancaConta(() => pedirLogin('Sua sessão expirou. Entre novamente para ver a sua conta.'));

    const sessaoVencida = (erro) => erro instanceof ErroApi && erro.status === 401;

    // ---------- Corrigir o nome (CR-20) ----------
    const formNome = document.getElementById('formTrocaNome');
    const campoNome = document.getElementById('novoNome');
    const statusNome = document.getElementById('statusNome');
    campoNome.value = usuario.nome;

    function mostrarStatusNome(texto, erro) {
        statusNome.className = 'seg-status' + (erro ? ' erro' : '');
        statusNome.textContent = texto;
    }

    formNome.addEventListener('submit', async (evento) => {
        evento.preventDefault();
        const nome = campoNome.value.trim().replace(/\s+/g, ' ');
        if (!nome) { mostrarStatusNome('Informe o nome.', true); return; }
        if (nome === obterUsuarioLogado()?.nome) { mostrarStatusNome('Esse já é o seu nome.', true); return; }
        const botao = formNome.querySelector('button[type="submit"]');
        botao.disabled = true;
        mostrarStatusNome('Salvando…', false);
        try {
            const resposta = await chamarApiAutenticada('/conta/nome', { method: 'PUT', corpo: { nome } });
            guardarNoUsuarioLogado('nome', resposta.nome);
            document.getElementById('contaNome').textContent = resposta.nome;
            campoNome.value = resposta.nome;
            renderizarCabecalho(); // o nome do cabeçalho muda na hora
            mostrarStatusNome('Nome alterado.', false);
        } catch (erro) {
            if (sessaoVencida(erro)) { pedirLogin('Sua sessão expirou. Entre novamente para ver a sua conta.'); return; }
            mostrarStatusNome(mensagemDoErro(erro), true);
        } finally {
            botao.disabled = false;
        }
    });

    // ---------- Minhas favoritas ----------
    const gradeFavoritas = document.getElementById('contaFavoritas');
    const verTodas = document.getElementById('verTodasFavoritas');

    async function carregarFavoritasDaConta() {
        try {
            const [pagina] = await Promise.all([
                chamarApiAutenticada(`/empresas?favoritas=true&tamanho=${FAVORITAS_NA_CONTA}`),
                carregarFavoritos()
            ]);
            verTodas.hidden = pagina.totalElementos <= FAVORITAS_NA_CONTA;
            if (!pagina.conteudo.length) {
                gradeFavoritas.classList.remove('co-grid');
                const explorar = criar('a', null, 'Explorar empresas');
                explorar.href = 'busca.html';
                const vazio = criar('p', 'vazio-bloco', 'Você ainda não favoritou nenhuma empresa.');
                vazio.append(explorar);
                gradeFavoritas.replaceChildren(vazio);
                return;
            }
            gradeFavoritas.classList.add('co-grid');
            gradeFavoritas.replaceChildren(...pagina.conteudo.map(criarCartaoFavorita));
        } catch (erro) {
            if (sessaoVencida(erro)) { pedirLogin('Sua sessão expirou. Entre novamente para ver a sua conta.'); return; }
            gradeFavoritas.classList.remove('co-grid');
            gradeFavoritas.replaceChildren(criar('p', 'vazio-bloco', mensagemDoErro(erro)));
        }
    }

    // Mesmo cartão dos destaques da home, com o coração no canto
    function criarCartaoFavorita(e) {
        const cartao = criarCartaoDestaque(e);
        const coracao = criar('button', 'co-fav');
        coracao.type = 'button';
        coracao.dataset.nome = e.nome; // CR-17
        pintarCoracao(coracao, ehFavorita(e.id));
        coracao.addEventListener('click', async () => {
            const aceito = await alternarFavorito(coracao, e.id, 'conta.html');
            // desfavoritou: busca de novo (o cartão sai e, se houver mais favoritas, a próxima entra)
            if (aceito && !ehFavorita(e.id)) carregarFavoritasDaConta();
        });
        cartao.querySelector('.co-top').append(coracao);
        return cartao;
    }

    // ---------- Minhas avaliações ----------
    const listaAvaliacoes = document.getElementById('contaAvaliacoes');
    const botaoMais = document.getElementById('btnMaisAvaliacoes');
    let proximaPagina = 0;

    function criarItemAvaliacao(a) {
        const item = criar('li', 'minha-av');

        const topo = criar('div', 'minha-av-topo');
        const empresa = criar('a', 'minha-av-empresa', a.empresaNome);
        empresa.href = linkPerfil({ id: a.empresaId });
        const editar = criar('a', 'minha-av-editar', 'Editar no perfil');
        editar.href = linkPerfil({ id: a.empresaId }) + '#avaliacoes';
        topo.append(empresa, editar);

        const linha = criar('div', 'minha-av-linha');
        const quando = formatarData(a.criadoEm) + (a.editada ? ' · editada' : '');
        linha.append(criarEstrelas(a.nota, `Sua nota: ${a.nota} de 5`), criar('span', null, quando));

        item.append(topo, linha);
        if (a.comentario) item.append(criar('p', 'minha-av-comentario', a.comentario));
        // Escondida pela moderação: só a própria pessoa ainda a vê aqui
        if (a.oculta) item.append(criar('p', 'minha-av-oculta', 'Esta avaliação foi ocultada pela moderação e não aparece no perfil da empresa.'));
        return item;
    }

    async function carregarAvaliacoes() {
        botaoMais.disabled = true;
        const erroAnterior = listaAvaliacoes.parentElement.querySelector('.status-erro');
        if (erroAnterior) erroAnterior.remove();
        try {
            const pagina = await chamarApiAutenticada(`/avaliacoes/minhas?pagina=${proximaPagina}&tamanho=${AVALIACOES_POR_PAGINA}`);
            if (proximaPagina === 0 && !pagina.conteudo.length) {
                const explorar = criar('a', null, 'Encontrar empresas');
                explorar.href = 'busca.html';
                const vazio = criar('p', 'vazio-bloco', 'Você ainda não avaliou nenhuma empresa.');
                vazio.append(explorar);
                listaAvaliacoes.replaceWith(vazio);
                botaoMais.hidden = true;
                return;
            }
            listaAvaliacoes.append(...pagina.conteudo.map(criarItemAvaliacao));
            proximaPagina = pagina.pagina + 1;
            botaoMais.hidden = proximaPagina >= pagina.totalPaginas;
        } catch (erro) {
            if (sessaoVencida(erro)) { pedirLogin('Sua sessão expirou. Entre novamente para ver a sua conta.'); return; }
            botaoMais.insertAdjacentElement('afterend', criar('p', 'status-erro', mensagemDoErro(erro)));
            botaoMais.hidden = proximaPagina === 0; // sem nada carregado, não há "mais" para mostrar
        } finally {
            botaoMais.disabled = false;
        }
    }

    botaoMais.addEventListener('click', carregarAvaliacoes);
    carregarFavoritasDaConta();
    carregarAvaliacoes();
}
