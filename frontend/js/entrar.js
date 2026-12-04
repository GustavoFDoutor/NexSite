// =====================================================================
// NexSite: login (login.html) e cadastro (cadastro.html).
// Carregado depois de js/config.js e js/nucleo.js, que trazem as funções comuns (criar, getJson, sessão...).
// Tudo que vem da API entra na tela com textContent, nunca com innerHTML.
// =====================================================================

// =====================================================================
// LOGIN: quantas empresas há na plataforma (dado real)
// =====================================================================

async function iniciarContagemLogin() {
    const elemento = document.getElementById('contagemPlataforma');
    if (!elemento) return;
    try {
        const { total } = await getJson(`${API_URL}/empresas/resumo`);
        if (total > 0) {
            elemento.textContent = total === 1 ? '1 empresa já está na plataforma' : `${total.toLocaleString('pt-BR')} empresas já estão na plataforma`;
            elemento.hidden = false;
        }
    } catch (_) { /* sem API: simplesmente não mostra a frase */ }
}

// LOGIN REAL e CADASTRO: chamado pelo início (js/nucleo.js) depois de montar o cabeçalho
function iniciarEntrada() {
    // =========================================================
    // 3. LOGIN REAL (valida e-mail e senha no back-end)
    // Erros aparecem dentro do formulário (não em janela de alerta) e o botão fica travado enquanto espera
    // =========================================================
    const loginForm = document.querySelector('.form-panel form');
    if (loginForm) {
        const caixaErro = document.getElementById('loginErro');
        const botao = loginForm.querySelector('button[type="submit"]');

        // Veio de "Entrar para favoritar/avaliar"? O "Criar conta" leva o mesmo retorno, para voltar ao mesmo lugar depois
        const retorno = retornoDoLogin();
        const linkCriarConta = document.querySelector('.footer-note a[href="cadastro.html"]');
        if (retorno && linkCriarConta) linkCriarConta.href = 'cadastro.html?retorno=' + encodeURIComponent(retorno);

        loginForm.addEventListener('submit', async (e) => {
            e.preventDefault();
            if (botao.disabled) return; // já está enviando

            const email = document.getElementById('email').value.trim();
            const senha = document.getElementById('senha').value;
            const lembrar = loginForm.querySelector('input[type="checkbox"]').checked;

            if (!email) { mostrarErroNoFormulario(caixaErro, 'Informe o e-mail.', 'email'); return; }
            if (!senha) { mostrarErroNoFormulario(caixaErro, 'Informe a senha.', 'senha'); return; }
            limparErroNoFormulario(caixaErro);

            const destravar = travarBotao(botao, 'Entrando…', caixaErro);
            try {
                const usuario = await entrarNaApi(email, senha);
                concluirLogin(usuario, lembrar, destinoDepoisDoLogin(usuario));
                // não destrava: a página já está mudando
            } catch (erro) {
                destravar();
                mostrarErroNoFormulario(caixaErro, erro instanceof ErroApi ? erro.message : MSG_SEM_CONEXAO);
                if (!(erro instanceof ErroApi)) console.error('Falha na comunicação:', erro);
            }
        });
    }

    // =========================================================
    // 4. INTEGRAÇÃO REAL DO CADASTRO COM O BACK-END (JAVA)
    // Depois de criar a conta, já entra nela: empresa vai para "Minha empresa", pessoa volta para onde estava
    // =========================================================
    const cadastroForm = document.querySelector('[data-step="2"] form');
    if (cadastroForm) {
        const caixaErro = document.getElementById('cadastroErro');
        const botao = cadastroForm.querySelector('button[type="submit"]');

        // "Já tem uma conta? Entrar" mantém o retorno (ex.: voltar ao perfil que a pessoa queria favoritar)
        const retorno = retornoDoLogin();
        if (retorno) document.querySelectorAll('a[href="login.html"]').forEach((link) => {
            link.href = 'login.html?retorno=' + encodeURIComponent(retorno);
        });

        // CR-14: quando o próprio navegador barra o envio (ex.: e-mail sem "@"), o "submit" nem acontece.
        // O evento "invalid" não sobe para o form, por isso a escuta é na fase de captura.
        cadastroForm.addEventListener('invalid', () => limparErroNoFormulario(caixaErro), true);

        cadastroForm.addEventListener('submit', async (e) => {
            e.preventDefault();
            if (botao.disabled) return;

            const nome = document.getElementById('nome').value;
            const email = document.getElementById('email').value.trim();
            const senha = document.getElementById('senha').value;
            const confirmar = document.getElementById('confirmar').value;
            const cnpj = document.getElementById('cnpj').value.trim();
            // Valor fixo ("USUARIO" ou "EMPRESA"), não o texto exibido na tela
            const tipoPerfil = document.getElementById('typeLabel').dataset.tipo;
            const isEmpresa = tipoPerfil === 'EMPRESA';

            // Pessoa: nome e sobrenome, só com letras (o back-end confere de novo com a mesma regra)
            if (!isEmpresa) {
                const erroNome = conferirNomeCompleto(nome);
                if (erroNome) { mostrarErroNoFormulario(caixaErro, erroNome, 'nome'); return; }
            } else if (!nome.trim()) {
                mostrarErroNoFormulario(caixaErro, 'Informe o nome da empresa.', 'nome');
                return;
            }

            const dados = { nome: nome, email: email, senha: senha, tipoPerfil: tipoPerfil };

            if (isEmpresa) {
                if (!cnpj) { mostrarErroNoFormulario(caixaErro, 'Informe o CNPJ da empresa.', 'cnpj'); return; }
                const anuncio = lerDadosDoAnuncio(); // mesma leitura e mesmas mensagens da tela de edição
                if (anuncio.erro) { mostrarErroNoFormulario(caixaErro, anuncio.erro, anuncio.campo); return; }
                Object.assign(dados, { cnpj: cnpj }, anuncio.dados);
            }

            if (!email) { mostrarErroNoFormulario(caixaErro, 'Informe o e-mail.', 'email'); return; }
            if (senha.length < 8) { mostrarErroNoFormulario(caixaErro, 'A senha precisa ter pelo menos 8 caracteres.', 'senha'); return; }
            if (senha !== confirmar) { mostrarErroNoFormulario(caixaErro, 'As senhas não coincidem.', 'confirmar'); return; }
            limparErroNoFormulario(caixaErro);

            const destravar = travarBotao(botao, 'Criando conta…', caixaErro);
            try {
                const resposta = await fetchApi(`${API_URL}/auth/cadastro`, {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify(dados)
                });
                if (!resposta.ok) {
                    let corpo = {};
                    try { corpo = await resposta.json(); } catch (_) { /* resposta sem JSON */ }
                    destravar();
                    const mensagem = corpo.erro || 'Não foi possível criar a conta. Verifique os dados.';
                    mostrarErroNoFormulario(caixaErro, mensagem, campoDoErroDoCadastro(corpo, mensagem));
                    return;
                }
            } catch (erro) {
                console.error('Falha na comunicação:', erro);
                destravar();
                mostrarErroNoFormulario(caixaErro, MSG_SEM_CONEXAO);
                return;
            }

            // Conta criada: entra direto com o mesmo e-mail e senha
            try {
                const usuario = await entrarNaApi(email, senha);
                avisarNaProximaPagina(isEmpresa
                    ? 'Conta criada! Agora adicione o logo e as fotos da sua empresa.'
                    : 'Conta criada! Bem-vindo ao NexSite.');
                concluirLogin(usuario, false, isEmpresa ? 'editar-empresa.html' : destinoDepoisDoLogin(usuario));
            } catch (_) {
                // muito raro (ex.: a conexão caiu bem agora): a conta existe, então só falta entrar
                avisarNaProximaPagina('Conta criada! Entre com o seu e-mail e senha para continuar.');
                const retorno = retornoDoLogin();
                window.location.assign('login.html' + (retorno ? '?retorno=' + encodeURIComponent(retorno) : ''));
            }
        });
    }
}

// =====================================================================
// LOGIN E CADASTRO: funções de apoio
// =====================================================================

// Só esses formatos de endereço relativo são aceitos como "retorno" (nunca sites de fora)
const RETORNO_PERMITIDO = /^(perfil\.html\?id=\d{1,18}|editar-empresa\.html|desempenho\.html|conta\.html|admin\.html|busca\.html(\?[\w%.,=&+*-]*)?)$/;

function retornoDoLogin() {
    const retorno = new URLSearchParams(window.location.search).get('retorno') || '';
    return RETORNO_PERMITIDO.test(retorno) ? retorno : '';
}

function destinoDepoisDoLogin(usuario) {
    return retornoDoLogin() || (usuario.tipoPerfil === 'ADMIN' ? 'admin.html' : 'index.html'); // admin sem retorno vai para o painel
}

// POST /auth/login. Devolve os dados do usuário (com o token) ou lança ErroApi com a mensagem do servidor
async function entrarNaApi(email, senha) {
    const resposta = await fetchApi(`${API_URL}/auth/login`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ email: email, senha: senha })
    });
    if (!resposta.ok) {
        let mensagem = 'Não foi possível entrar. Verifique os dados.';
        try {
            const corpo = await resposta.json();
            if (corpo.erro) mensagem = corpo.erro;
        } catch (_) { /* resposta sem JSON: mantém a mensagem padrão */ }
        throw new ErroApi(mensagem, resposta.status);
    }
    return resposta.json();
}

// Guarda só os dados públicos (para mostrar o nome na tela) e o token. Nunca a senha.
// "Lembrar de mim" mantém o login após fechar o navegador.
function concluirLogin(usuario, lembrar, destino) {
    localStorage.removeItem(CHAVE_USUARIO);
    sessionStorage.removeItem(CHAVE_USUARIO);
    const reativada = usuario.reativada === true;
    delete usuario.reativada; // não precisa ficar guardado
    (lembrar ? localStorage : sessionStorage).setItem(CHAVE_USUARIO, JSON.stringify(usuario));
    if (reativada) avisarNaProximaPagina('Bem-vindo de volta! Sua conta foi reativada.');
    window.location.assign(destino);
}

// Qual campo destacar quando o servidor recusa o cadastro
const CAMPOS_DO_CADASTRO = {
    nome: 'nome', email: 'email', senha: 'senha', cnpj: 'cnpj', categorias: 'categoriasEmpresa',
    tipoEmpresa: 'tipoEmpresa', estado: 'estado', cidade: 'cidade', precoMin: 'precoMin', precoMax: 'precoMax',
    site: 'site', telefone: 'telefone', descricao: 'descricao'
};
function campoDoErroDoCadastro(corpo, mensagem) {
    const nomes = corpo && corpo.campos ? Object.keys(corpo.campos) : [];
    const nome = nomes.find((n) => CAMPOS_DO_CADASTRO[n]);
    if (nome) return CAMPOS_DO_CADASTRO[nome];
    // erros de regra (sem "campos"): pela mensagem
    if (/e-mail/i.test(mensagem)) return 'email';
    if (/CNPJ/.test(mensagem)) return 'cnpj';
    if (/cidade/i.test(mensagem)) return 'cidade';
    if (/site/i.test(mensagem)) return 'site';
    if (/telefone/i.test(mensagem)) return 'telefone';
    return null;
}

// Mensagem de erro dentro do formulário, no lugar da janela de alerta, e o campo com problema em vermelho
function mostrarErroNoFormulario(caixa, mensagem, idCampo) {
    limparErroNoFormulario(caixa);
    caixa.classList.remove('info');
    caixa.textContent = mensagem; // textContent: a mensagem nunca é interpretada como HTML
    caixa.hidden = false;
    let campo = idCampo ? document.getElementById(idCampo) : null;
    if (campo && campo.hidden && idCampo === 'cidade') campo = document.getElementById('cidadeTexto'); // cidade digitada
    if (campo) {
        campo.classList.add('campo-erro');
        campo.setAttribute('aria-invalid', 'true');
        campo.setAttribute('aria-describedby', caixa.id);
        if (campo.matches('input, select, textarea')) campo.focus();
        else campo.scrollIntoView({ block: 'center', behavior: 'smooth' });
    } else {
        caixa.scrollIntoView({ block: 'center', behavior: 'smooth' });
    }
}

function limparErroNoFormulario(caixa) {
    caixa.hidden = true;
    caixa.textContent = '';
    document.querySelectorAll('.campo-erro').forEach((c) => {
        c.classList.remove('campo-erro');
        c.removeAttribute('aria-invalid');
        c.removeAttribute('aria-describedby');
    });
}

// O campo deixa de ficar vermelho assim que a pessoa mexe nele
document.addEventListener('input', (evento) => {
    const campo = evento.target.closest && evento.target.closest('.campo-erro');
    if (campo) {
        campo.classList.remove('campo-erro');
        campo.removeAttribute('aria-invalid');
    }
});

// Botão travado com texto de espera ("Entrando…"). Se demorar, avisa que o servidor pode estar "acordando"
// (hospedagens gratuitas desligam a API parada e levam até um minuto para ligar de novo).
// Devolve a função que destrava.
const DEMORA_PARA_AVISAR_MS = 6000;

function travarBotao(botao, texto, caixaAviso) {
    const original = botao.textContent;
    botao.disabled = true;
    botao.textContent = texto;
    botao.setAttribute('aria-busy', 'true');
    const relogio = setTimeout(() => {
        if (!caixaAviso) return;
        caixaAviso.classList.add('info');
        caixaAviso.textContent = 'O servidor está demorando um pouco para responder (pode estar ligando). Aguarde, isso pode levar até um minuto.';
        caixaAviso.hidden = false;
    }, DEMORA_PARA_AVISAR_MS);
    return () => {
        clearTimeout(relogio);
        botao.disabled = false;
        botao.textContent = original;
        botao.removeAttribute('aria-busy');
        if (caixaAviso && caixaAviso.classList.contains('info')) {
            caixaAviso.classList.remove('info');
            caixaAviso.hidden = true;
        }
    };
}
