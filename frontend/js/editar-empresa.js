// =====================================================================
// NexSite: Minha empresa (editar-empresa.html): dados do anúncio, logo e fotos.
// Carregado depois de js/config.js e js/nucleo.js, que trazem as funções comuns (criar, getJson, sessão...).
// Tudo que vem da API entra na tela com textContent, nunca com innerHTML.
// =====================================================================

// =====================================================================
// EDITAR MINHA EMPRESA (editar-empresa.html)
// Reaproveita os mesmos campos do cadastro (chips de categoria, estado/cidade pelo IBGE, máscara de telefone)
// =====================================================================

async function iniciarEdicaoEmpresa() {
    const form = document.getElementById('formEdicao');
    if (!form) return;

    const area = document.getElementById('editarEstado');
    const status = document.getElementById('statusEdicao');
    const botaoSalvar = document.getElementById('btnSalvar');
    const verPerfil = document.getElementById('verPerfil');

    function pedirLogin(texto) {
        form.hidden = true;
        ['segurancaConta', 'planoEmpresa', 'fotosEmpresa'].forEach((id) => {
            const bloco = document.getElementById(id);
            if (bloco) bloco.hidden = true;
        });
        const entrar = criar('a', null, 'Entrar');
        entrar.href = 'login.html?retorno=editar-empresa.html';
        mostrarMensagem(area, 'Entre na conta da sua empresa', texto || 'Faça login com a conta da sua empresa para editar o anúncio.', false, entrar);
    }

    function mostrarStatus(texto, erro) {
        status.className = 'status' + (erro ? ' erro' : '');
        status.textContent = texto;
    }

    // Coloca no formulário o que está no servidor
    async function preencher(minha) {
        document.getElementById('nome').value = minha.nome || '';
        document.getElementById('cnpjAtual').value = minha.cnpj || '';
        document.getElementById('tipoEmpresa').value = minha.tipo;
        categoriasCadastro.splice(0, categoriasCadastro.length, ...minha.categorias.map((c) => c.valor));
        if (atualizarChipsCadastro) atualizarChipsCadastro();
        await seletorCadastro.definir(minha.estado, minha.cidade);
        document.getElementById('precoMin').value = minha.precoMin;
        document.getElementById('precoMax').value = minha.precoMax;
        document.getElementById('site').value = minha.site || '';
        document.getElementById('telefone').value = mascararTelefone(minha.telefone || '');
        document.getElementById('descricao').value = minha.descricao || '';
        verPerfil.href = 'perfil.html?id=' + minha.id;
    }

    const usuario = obterUsuarioLogado();
    if (!usuario || !usuario.token) {
        pedirLogin();
        return;
    }
    if (usuario.tipoPerfil !== 'EMPRESA') {
        form.hidden = true;
        const inicio = criar('a', null, 'Voltar para a página inicial');
        inicio.href = 'index.html';
        mostrarMensagem(area, 'Esta página é para contas de empresa', 'Contas de usuário não têm anúncio para editar.', false, inicio);
        return;
    }

    area.replaceChildren(criar('p', 'vazio', 'Carregando…'));
    let minhaInicial; // a empresa como está no servidor (dados do anúncio e plano)
    let planoAtual = null; // CR-11: plano atual, para o texto da confirmação de troca
    const ROTULOS_PLANO = { GRATUITO: 'Gratuito', NORMAL: 'Normal', PATROCINADO: 'Patrocinado' };
    try {
        await camposEmpresaProntos; // opções de categoria, tipos e estados
        minhaInicial = await chamarApiAutenticada('/empresas/minha');
        await preencher(minhaInicial);
    } catch (erro) {
        if (erro instanceof ErroApi && erro.status === 401) {
            pedirLogin('Sua sessão expirou. Entre novamente para editar.');
        } else {
            form.hidden = true;
            mostrarMensagem(area, 'Não foi possível carregar a sua empresa', mensagemDoErro(erro), true);
        }
        return;
    }
    area.replaceChildren();
    form.hidden = false;
    desenharPlano(minhaInicial);
    mostrarSegurancaConta(() => pedirLogin('Sua sessão expirou. Entre novamente.'));
    iniciarFotosEmpresa(() => pedirLogin('Sua sessão expirou. Entre novamente.'));

    // ---------- plano do anúncio ----------
    // Mostra o plano atual, o prazo do gratuito (ou o aviso de que acabou) e marca a opção atual
    function desenharPlano(minha) {
        const secao = document.getElementById('planoEmpresa');
        if (!secao) return;
        planoAtual = minha;
        secao.hidden = false;
        const atual = document.getElementById('planoAtual');
        atual.replaceChildren(document.createTextNode('Seu plano: '), criar('b', null, minha.planoRotulo));
        if (minha.plano === 'GRATUITO' && minha.gratisAte && !minha.gratisVencido) {
            const dias = Math.max(1, Math.ceil((new Date(minha.gratisAte).getTime() - Date.now()) / 86400000));
            atual.append(document.createTextNode(` · grátis até ${formatarData(minha.gratisAte)} (${dias === 1 ? 'falta 1 dia' : `faltam ${dias} dias`}). Depois disso, escolha um plano para o anúncio continuar no site.`));
        }
        const aviso = document.getElementById('planoAviso');
        aviso.hidden = !minha.gratisVencido;
        aviso.textContent = minha.gratisVencido ? 'Seu período grátis acabou e o anúncio saiu do site. Escolha um plano para ele voltar.' : '';
        secao.querySelectorAll('.plano-opcao').forEach((botao) => {
            const ehAtual = botao.dataset.plano === minha.plano;
            botao.classList.toggle('atual', ehAtual);
            botao.setAttribute('aria-pressed', String(ehAtual));
            botao.disabled = ehAtual;
        });
    }

    const statusPlano = document.getElementById('planoStatus');
    document.querySelectorAll('#planoEmpresa .plano-opcao').forEach((botao) => {
        botao.addEventListener('click', async () => {
            if (botao.classList.contains('atual')) return;
            // CR-11: troca de plano só depois de confirmar (e avisando se ainda há dias grátis)
            const novo = ROTULOS_PLANO[botao.dataset.plano] || botao.dataset.plano;
            const aindaGratis = planoAtual && planoAtual.plano === 'GRATUITO' && planoAtual.gratisAte && !planoAtual.gratisVencido;
            const ok = await confirmar({
                titulo: `Mudar para ${novo}?`,
                texto: aindaGratis
                    ? `Os dias grátis que faltam (até ${formatarData(planoAtual.gratisAte)}) serão perdidos e o anúncio passa para o plano ${novo}.`
                    : `O anúncio passa para o plano ${novo}.`,
                acao: 'Mudar plano',
                perigo: false
            });
            if (!ok) return;
            const botoes = document.querySelectorAll('#planoEmpresa .plano-opcao');
            botoes.forEach((b) => { b.disabled = true; });
            statusPlano.className = 'seg-status';
            statusPlano.textContent = 'Salvando…';
            try {
                const minha = await chamarApiAutenticada('/empresas/minha/plano', { method: 'PUT', corpo: { plano: botao.dataset.plano } });
                desenharPlano(minha);
                statusPlano.textContent = `Plano alterado para ${minha.planoRotulo}.`;
            } catch (erro) {
                if (erro instanceof ErroApi && erro.status === 401) { pedirLogin('Sua sessão expirou. Entre novamente.'); return; }
                statusPlano.className = 'seg-status erro';
                statusPlano.textContent = mensagemDoErro(erro);
                botoes.forEach((b) => { b.disabled = b.classList.contains('atual'); });
            }
        });
    });

    form.addEventListener('submit', async (evento) => {
        evento.preventDefault();
        const nome = document.getElementById('nome').value.trim();
        if (!nome) { mostrarStatus('Informe o nome da empresa.', true); return; }
        const lido = lerDadosDoAnuncio();
        if (lido.erro) { mostrarStatus(lido.erro, true); return; }

        botaoSalvar.disabled = true;
        mostrarStatus('Salvando…', false);
        try {
            const salvo = await chamarApiAutenticada('/empresas/minha', { method: 'PUT', corpo: { nome: nome, ...lido.dados } });
            atualizarNomeDoUsuarioLogado(salvo.nome);
            renderizarCabecalho();
            await preencher(salvo); // mostra o que o servidor realmente guardou (já padronizado)
            desenharPlano(salvo);
            mostrarStatus('Alterações salvas! ', false);
            const ver = criar('a', null, 'Ver como ficou no perfil público');
            ver.href = 'perfil.html?id=' + salvo.id;
            status.append(ver);
        } catch (erro) {
            if (erro instanceof ErroApi && erro.status === 401) pedirLogin('Sua sessão expirou. Entre novamente para salvar.');
            else mostrarStatus(mensagemDoErro(erro), true);
        } finally {
            botaoSalvar.disabled = false;
        }
    });
}

// =====================================================================
// LOGO E FOTOS DA EMPRESA (editar-empresa.html)
// O servidor confere o tipo de verdade e regrava a imagem; aqui só evitamos enviar algo que com certeza será recusado.
// =====================================================================

const TIPOS_DE_IMAGEM = ['image/jpeg', 'image/png'];
const TAMANHO_MAXIMO_IMAGEM = 2 * 1024 * 1024;

function erroDoArquivo(arquivo) {
    if (!TIPOS_DE_IMAGEM.includes(arquivo.type)) return 'Envie uma imagem JPEG ou PNG.';
    if (arquivo.size > TAMANHO_MAXIMO_IMAGEM) return 'A imagem pode ter no máximo 2 MB.';
    return null;
}

async function iniciarFotosEmpresa(aoExpirar) {
    const secao = document.getElementById('fotosEmpresa');
    if (!secao) return;

    const previa = document.getElementById('logoPrevia');
    const btnLogo = document.getElementById('btnLogo');
    const btnRemoverLogo = document.getElementById('btnRemoverLogo');
    const arquivoLogo = document.getElementById('arquivoLogo');
    const grade = document.getElementById('fotosGrade');
    const contador = document.getElementById('fotosContador');
    const btnAdicionar = document.getElementById('btnAdicionarFoto');
    const arquivoFoto = document.getElementById('arquivoFoto');
    const status = document.getElementById('fotosStatus');
    const nomeEmpresa = () => document.getElementById('nome').value || '';
    let ocupado = false;
    let atual = { logoId: null, fotos: [], maxFotos: 6 };

    function mostrarStatus(texto, erro) {
        status.className = 'seg-status' + (erro ? ' erro' : '');
        status.textContent = texto;
    }

    function desenhar(dados) {
        atual = dados;
        previa.replaceChildren(criarLogo({ nome: nomeEmpresa(), logoId: dados.logoId }, 'co-logo'));
        btnLogo.textContent = dados.logoId ? 'Trocar logo' : 'Enviar logo';
        btnRemoverLogo.hidden = !dados.logoId;

        grade.replaceChildren(...dados.fotos.map((id, i) => {
            const item = criar('li', 'fotos-item');
            const img = criar('img');
            img.alt = `Foto ${i + 1}`;
            img.loading = 'lazy';
            img.src = urlFoto(id);
            const remover = criar('button', 'fotos-remover', 'Remover');
            remover.type = 'button';
            remover.setAttribute('aria-label', `Remover a foto ${i + 1}`);
            remover.addEventListener('click', async () => {
                if (!await confirmar({
                    titulo: 'Remover esta foto?',
                    texto: 'A foto sai da galeria do seu anúncio e é apagada.',
                    acao: 'Remover foto'
                })) return;
                executar(() => chamarApiAutenticada(`/empresas/minha/fotos/${encodeURIComponent(id)}`, { method: 'DELETE' }), 'Foto removida.');
            });
            item.append(img, remover);
            return item;
        }));
        if (!dados.fotos.length) grade.append(criar('li', 'fotos-vazio', 'Nenhuma foto ainda.'));

        contador.textContent = `${dados.fotos.length} de ${dados.maxFotos}`;
        const cheia = dados.fotos.length >= dados.maxFotos;
        btnAdicionar.disabled = ocupado || cheia;
        btnAdicionar.title = cheia ? 'Remova uma foto para adicionar outra.' : '';
        btnLogo.disabled = ocupado;
        btnRemoverLogo.disabled = ocupado;
    }

    // Faz a ação e, no fim, busca de novo o que está no servidor (a fonte da verdade)
    async function executar(acao, sucesso) {
        if (ocupado) return;
        ocupado = true;
        desenhar(atual);
        mostrarStatus('Salvando…', false);
        try {
            await acao();
            ocupado = false;
            desenhar(await chamarApiAutenticada('/empresas/minha/fotos'));
            mostrarStatus(sucesso, false);
        } catch (erro) {
            ocupado = false;
            if (erro instanceof ErroApi && erro.status === 401) { aoExpirar(); return; }
            desenhar(atual);
            mostrarStatus(mensagemDoErro(erro), true);
        }
    }

    function enviar(input, rota, metodo, sucesso) {
        const arquivo = input.files && input.files[0];
        input.value = ''; // permite escolher o mesmo arquivo de novo depois
        if (!arquivo) return;
        const erro = erroDoArquivo(arquivo);
        if (erro) { mostrarStatus(erro, true); return; }
        const dados = new FormData();
        dados.append('arquivo', arquivo);
        executar(() => chamarApiAutenticada(rota, { method: metodo, corpo: dados }), sucesso);
    }

    btnLogo.addEventListener('click', () => arquivoLogo.click());
    btnAdicionar.addEventListener('click', () => arquivoFoto.click());
    arquivoLogo.addEventListener('change', () => enviar(arquivoLogo, '/empresas/minha/logo', 'PUT', 'Logo salvo.'));
    arquivoFoto.addEventListener('change', () => enviar(arquivoFoto, '/empresas/minha/fotos', 'POST', 'Foto adicionada.'));
    btnRemoverLogo.addEventListener('click', async () => {
        if (!await confirmar({
            titulo: 'Remover o logo?',
            texto: 'O logo é apagado. No lugar dele aparece a inicial do nome da empresa.',
            acao: 'Remover logo'
        })) return;
        executar(() => chamarApiAutenticada('/empresas/minha/logo', { method: 'DELETE' }), 'Logo removido.');
    });

    try {
        desenhar(await chamarApiAutenticada('/empresas/minha/fotos'));
        secao.hidden = false;
    } catch (erro) {
        if (erro instanceof ErroApi && erro.status === 401) { aoExpirar(); return; }
        secao.hidden = false;
        mostrarStatus('Não foi possível carregar as fotos: ' + mensagemDoErro(erro), true);
    }
}
