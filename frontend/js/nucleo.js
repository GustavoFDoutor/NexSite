// =====================================================================
// NexSite: parte comum a todas as páginas. O endereço da API vem de js/config.js (carregado antes deste).
// Depois deste arquivo, cada página carrega só o(s) arquivo(s) dela (ex.: perfil.html -> js/perfil.js).
// A ordem importa: config.js -> nucleo.js -> arquivos da página.
//
// REGRA DE SEGURANÇA: nome, descrição e cidade das empresas são digitados por
// outras pessoas. Por isso tudo que vem da API entra na tela com textContent
// (texto puro) e nunca com innerHTML.
// =====================================================================

// Endereço da API: vem só do js/config.js (nunca da URL da página nem do armazenamento do navegador, senão um link
// malicioso poderia mandar o token de login para outro servidor). Vazio ou inválido = automático
const PORTA_API_AUTOMATICA = 8080;

function enderecoDaApi() {
    const automatico = location.protocol === 'http:' || location.protocol === 'https:'
        ? `${location.protocol}//${location.hostname}:${PORTA_API_AUTOMATICA}/api`
        : `http://localhost:${PORTA_API_AUTOMATICA}/api`; // aberto direto do disco (file://)
    const configurado = window.NEXSITE_CONFIG && typeof window.NEXSITE_CONFIG.apiUrl === 'string'
        ? window.NEXSITE_CONFIG.apiUrl.trim()
        : '';
    if (!configurado) return automatico;
    try {
        const url = new URL(configurado);
        if ((url.protocol === 'http:' || url.protocol === 'https:') && !url.username && !url.password && !url.search && !url.hash) {
            return url.href.replace(/\/+$/, '');
        }
    } catch (_) { /* não é um endereço: cai no aviso abaixo */ }
    console.warn(`NexSite: apiUrl inválido em js/config.js ("${configurado}"). Usando ${automatico}.`);
    return automatico;
}

const API_URL = enderecoDaApi();
const IBGE_URL = 'https://servicodados.ibge.gov.br/api/v1/localidades';
const CHAVE_USUARIO = 'nexsiteUsuario';
const TAMANHO_PAGINA = 10;

// Filtro de nota mínima: média de avaliações "igual ou maior que". O valor vai para a API em ?notaMin=
const OPCOES_NOTA = [
    { valor: '4.5', rotulo: '4,5 ou mais', curto: '4,5+' },
    { valor: '4', rotulo: '4 ou mais', curto: '4+' },
    { valor: '3', rotulo: '3 ou mais', curto: '3+' },
    { valor: '2', rotulo: '2 ou mais', curto: '2+' }
];

// Lista fixa das 27 UFs: só é usada se a API do IBGE estiver fora do ar.
const UFS_FALLBACK = [
    ['AC', 'Acre'], ['AL', 'Alagoas'], ['AP', 'Amapá'], ['AM', 'Amazonas'], ['BA', 'Bahia'], ['CE', 'Ceará'],
    ['DF', 'Distrito Federal'], ['ES', 'Espírito Santo'], ['GO', 'Goiás'], ['MA', 'Maranhão'], ['MT', 'Mato Grosso'],
    ['MS', 'Mato Grosso do Sul'], ['MG', 'Minas Gerais'], ['PA', 'Pará'], ['PB', 'Paraíba'], ['PR', 'Paraná'],
    ['PE', 'Pernambuco'], ['PI', 'Piauí'], ['RJ', 'Rio de Janeiro'], ['RN', 'Rio Grande do Norte'],
    ['RS', 'Rio Grande do Sul'], ['RO', 'Rondônia'], ['RR', 'Roraima'], ['SC', 'Santa Catarina'],
    ['SP', 'São Paulo'], ['SE', 'Sergipe'], ['TO', 'Tocantins']
].map(([sigla, nome]) => ({ sigla, nome }));

// =====================================================================
// AUXILIARES
// =====================================================================

class ErroApi extends Error {
    constructor(mensagem, status) {
        super(mensagem);
        this.status = status; // código HTTP (404 = não encontrado)
    }
}

const SITE_PUBLICADO = Boolean(window.NEXSITE_CONFIG && window.NEXSITE_CONFIG.publicado === true);

// No site publicado o visitante não precisa saber o endereço da API; no PC, a mensagem técnica ajuda a achar o problema
const MSG_SEM_CONEXAO = SITE_PUBLICADO
    ? 'Não foi possível falar com o servidor agora. Confira sua internet e tente de novo em instantes.'
    : `Não foi possível conectar à API em ${API_URL}. Verifique se o back-end está rodando.`;

function mensagemDoErro(erro) {
    return erro instanceof ErroApi ? erro.message : MSG_SEM_CONEXAO;
}

// No plano grátis do Render, a API "dorme" sem uso e leva até 1 minuto para ligar de novo.
// Se uma chamada à API demora, aparece um aviso no topo; ele some quando todas as chamadas terminam.
const ESPERA_ANTES_DO_AVISO_MS = 4000;
let _chamadasPendentes = 0;
let _temporizadorAvisoServidor = null;

function avisoServidor(mostrar) {
    let aviso = document.getElementById('aviso-servidor');
    if (!aviso && !mostrar) return;
    if (!aviso) {
        aviso = criar('div', 'aviso-flutuante aviso-servidor',
            'O servidor está ligando (ele descansa quando fica um tempo sem uso). Isso pode levar até 1 minuto…');
        aviso.id = 'aviso-servidor';
        aviso.setAttribute('role', 'status');
        aviso.setAttribute('aria-live', 'polite');
        document.body.append(aviso);
    }
    aviso.classList.toggle('visivel', mostrar);
}

async function fetchApi(url, opcoes) {
    if (!SITE_PUBLICADO || !String(url).startsWith(API_URL)) return fetch(url, opcoes);
    _chamadasPendentes++;
    if (_chamadasPendentes === 1) {
        _temporizadorAvisoServidor = setTimeout(() => avisoServidor(true), ESPERA_ANTES_DO_AVISO_MS);
    }
    try {
        return await fetch(url, opcoes);
    } finally {
        _chamadasPendentes--;
        if (_chamadasPendentes === 0) {
            clearTimeout(_temporizadorAvisoServidor);
            avisoServidor(false);
        }
    }
}

async function getJson(url) {
    const resposta = await fetchApi(url);
    if (!resposta.ok) {
        let mensagem = 'Não foi possível concluir a consulta.';
        try {
            const corpo = await resposta.json();
            if (corpo && corpo.erro) mensagem = corpo.erro;
        } catch (_) { /* resposta sem JSON: mantém a mensagem padrão */ }
        throw new ErroApi(mensagem, resposta.status);
    }
    return resposta.json();
}

function criar(tag, classe, texto) {
    const elemento = document.createElement(tag);
    if (classe) elemento.className = classe;
    if (texto !== undefined && texto !== null) elemento.textContent = texto;
    return elemento;
}

function atrasar(funcao, ms) {
    let temporizador;
    return (...args) => {
        clearTimeout(temporizador);
        temporizador = setTimeout(() => funcao(...args), ms);
    };
}

// Valor redondo sem centavos (R$ 120); com centavos sempre 2 casas (R$ 120,50, nunca R$ 120,5)
const moedaInteira = new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL', minimumFractionDigits: 0, maximumFractionDigits: 0 });
const moedaCentavos = new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL', minimumFractionDigits: 2, maximumFractionDigits: 2 });

function formatarMoeda(valor) {
    const numero = Number(valor);
    return (Number.isInteger(numero) ? moedaInteira : moedaCentavos).format(numero);
}

function formatarFaixaPreco(min, max) {
    if (min === null || min === undefined || max === null || max === undefined) return '';
    return Number(min) === Number(max)
        ? formatarMoeda(min)
        : formatarMoeda(min) + ' – ' + formatarMoeda(max);
}

function pluralizar(n, singular, plural) {
    return n.toLocaleString('pt-BR') + ' ' + (n === 1 ? singular : plural);
}

function inicial(nome) {
    return ((nome || '').trim()[0] || '?').toUpperCase();
}

// "Novo" = cadastrada há menos de 30 dias
// Endereço de uma imagem (logo ou foto). O id vem da API e é sempre número.
function urlFoto(id) {
    return `${API_URL}/fotos/${encodeURIComponent(id)}`;
}

/**
 * Quadrado do logo (cartões: 'co-logo'; perfil: 'p-logo'). Sem logo, ou se a imagem não carregar, mostra a inicial do nome.
 */
function criarLogo(empresa, classe) {
    const caixa = criar('div', classe, inicial(empresa.nome));
    if (empresa.logoId) {
        const img = criar('img');
        img.alt = ''; // decorativa: o nome da empresa já está ao lado
        // sem loading="lazy": a imagem só entra na página depois de carregar, e uma imagem "lazy" fora da página nunca carrega
        img.decoding = 'async';
        img.addEventListener('load', () => {
            caixa.textContent = '';
            caixa.classList.add('com-foto');
            caixa.append(img);
        });
        img.src = urlFoto(empresa.logoId);
    }
    return caixa;
}

function ehNovo(dataIso) {
    const quando = new Date(dataIso).getTime();
    return !Number.isNaN(quando) && Date.now() - quando < 30 * 24 * 60 * 60 * 1000;
}

// "novembro de 2026"
// Mesma regra do NomeUtil (back-end): cada palavra começa com letra e só tem letras, ' - . ;
// e pelo menos duas palavras com 2 letras ou mais. Devolve a mensagem de erro, ou null se o nome serve.
function conferirNomeCompleto(nome) {
    const palavras = nome.trim().split(/\s+/).filter(Boolean);
    if (!palavras.length) return 'O nome é obrigatório.';
    if (!palavras.every((p) => /^\p{L}[\p{L}'’.\-]*$/u.test(p))) return 'O nome deve ter apenas letras.';
    const comDuasLetras = palavras.filter((p) => (p.match(/\p{L}/gu) || []).length >= 2);
    return comDuasLetras.length >= 2 ? null : 'Informe o nome completo (nome e sobrenome).';
}

function formatarMesAno(dataIso) {
    const data = new Date(dataIso);
    if (Number.isNaN(data.getTime())) return '';
    const texto = data.toLocaleDateString('pt-BR', { month: 'long', year: 'numeric' }); // "novembro de 2026"
    return texto.charAt(0).toUpperCase() + texto.slice(1);                            // "Novembro de 2026"
}

// Só aceita links http/https. Mesmo que algo estranho chegue da API, "javascript:" etc. nunca vira link.
function urlSegura(valor) {
    try {
        const url = new URL(valor);
        return url.protocol === 'http:' || url.protocol === 'https:' ? url : null;
    } catch (_) {
        return null;
    }
}

// "62999999999" -> "(62) 99999-9999"; "6233334444" -> "(62) 3333-4444"
function formatarTelefone(digitos) {
    if (!/^\d{10,11}$/.test(digitos || '')) return '';
    const corte = digitos.length === 11 ? 7 : 6;
    return `(${digitos.slice(0, 2)}) ${digitos.slice(2, corte)}-${digitos.slice(corte)}`;
}

// Máscara enquanto a pessoa digita: (62) 99999-9999 ou (62) 3333-4444
function mascararTelefone(valor) {
    let d = valor.replace(/\D/g, '');
    if (d.length > 11 && d.startsWith('55')) d = d.slice(2); // colou com +55
    d = d.slice(0, 11);
    if (d.length === 0) return '';
    if (d.length <= 2) return '(' + d;
    if (d.length <= 6) return `(${d.slice(0, 2)}) ${d.slice(2)}`;
    const corte = d.length === 11 ? 7 : 6;
    return `(${d.slice(0, 2)}) ${d.slice(2, corte)}-${d.slice(corte)}`;
}

// Selo dos anúncios do plano Patrocinado (cartões e perfil)
function seloPatrocinado() {
    const selo = criar('span', 'selo-patrocinado', 'Patrocinado');
    selo.title = 'Anúncio patrocinado';
    return selo;
}

function linkPerfil(empresa) {
    return 'perfil.html?id=' + encodeURIComponent(empresa.id);
}

// Nome da empresa como link para o perfil
function criarNomeComLink(empresa) {
    const nome = criar('div', 'co-name');
    const link = criar('a', null, empresa.nome);
    link.href = linkPerfil(empresa);
    nome.append(link);
    return nome;
}

// Estrelas de 0 a 5 (aceita fração: 4,3 enche 86% da quinta estrela)
function criarEstrelas(valor, rotulo) {
    const caixa = criar('span', 'estrelas');
    caixa.setAttribute('role', 'img');
    caixa.setAttribute('aria-label', rotulo || `Nota ${valor} de 5`);
    const cheias = criar('span', 'estrelas-cheias', '★★★★★');
    cheias.setAttribute('aria-hidden', 'true');
    cheias.style.width = (Math.max(0, Math.min(5, Number(valor) || 0)) / 5) * 100 + '%';
    caixa.append(cheias);
    return caixa;
}

// 4.3 -> "4,3"; 5 -> "5,0"
function formatarNota(nota) {
    return Number(nota).toLocaleString('pt-BR', { minimumFractionDigits: 1, maximumFractionDigits: 1 });
}

// "★ 4,3 (12)" ou "Sem avaliações" para os cartões
function criarSeloNota(empresa) {
    if (!empresa.totalAvaliacoes) return criar('span', 'co-rating sem', 'Sem avaliações');
    const selo = criar('span', 'co-rating', `★ ${formatarNota(empresa.notaMedia)} (${empresa.totalAvaliacoes.toLocaleString('pt-BR')})`);
    selo.title = `Nota média ${formatarNota(empresa.notaMedia)} de 5, ${pluralizar(empresa.totalAvaliacoes, 'avaliação', 'avaliações')}`;
    return selo;
}

function formatarData(dataIso) {
    const data = new Date(dataIso);
    return Number.isNaN(data.getTime()) ? '' : data.toLocaleDateString('pt-BR', { day: 'numeric', month: 'long', year: 'numeric' });
}

function mostrarMensagem(container, titulo, texto, erro, acao) {
    const caixa = criar('div', 'state-msg' + (erro ? ' erro' : ''));
    caixa.append(criar('b', null, titulo), document.createTextNode(texto));
    if (acao) caixa.append(document.createElement('br'), acao);
    container.replaceChildren(caixa);
}

// =====================================================================
// OPÇÕES (categorias e tipos) vindas do back-end: uma única fonte da verdade
// =====================================================================

let _opcoes = null;

function carregarOpcoes() {
    if (!_opcoes) {
        _opcoes = getJson(`${API_URL}/empresas/opcoes`).catch((erro) => {
            _opcoes = null; // tenta de novo na próxima vez
            throw erro;
        });
    }
    return _opcoes;
}

// =====================================================================
// ESTADOS E CIDADES (API do IBGE)
// =====================================================================

let _estados = null;
const _cidades = {};

async function carregarEstados() {
    if (_estados) return _estados;
    try {
        const dados = await getJson(`${IBGE_URL}/estados?orderBy=nome`);
        _estados = dados.map((e) => ({ sigla: e.sigla, nome: e.nome }));
    } catch (_) {
        _estados = UFS_FALLBACK; // IBGE fora do ar: usa a lista fixa
    }
    return _estados;
}

// Devolve a lista de cidades, ou null se o IBGE não respondeu
async function carregarCidades(uf) {
    if (_cidades[uf]) return _cidades[uf];
    try {
        const dados = await getJson(`${IBGE_URL}/estados/${encodeURIComponent(uf)}/municipios?orderBy=nome`);
        _cidades[uf] = dados.map((m) => m.nome);
        return _cidades[uf];
    } catch (_) {
        return null;
    }
}

/**
 * Liga um <select> de estado a um <select> de cidade (carregada conforme o estado).
 * Se o IBGE falhar, a cidade vira um campo de texto, para ninguém ficar travado.
 */
function criarSeletorLocalidade({ estado, cidade, cidadeTexto, rotuloEstado, rotuloCidade, aoMudar }) {

    function resetarCidade() {
        cidade.replaceChildren(new Option(rotuloCidade, ''));
        cidade.disabled = true;
        cidade.hidden = false;
        if (cidadeTexto) {
            cidadeTexto.hidden = true;
            cidadeTexto.value = '';
        }
    }

    async function preencherCidades(uf, selecionada) {
        resetarCidade();
        if (!uf) return;

        cidade.replaceChildren(new Option('Carregando…', ''));
        const lista = await carregarCidades(uf);
        if (estado.value !== uf) return; // o usuário trocou de estado enquanto carregava

        if (lista) {
            cidade.replaceChildren(new Option(rotuloCidade, ''), ...lista.map((nome) => new Option(nome, nome)));
            cidade.disabled = false;
            if (selecionada) {
                const igual = Array.from(cidade.options).find((o) => o.value.toLowerCase() === selecionada.toLowerCase());
                cidade.value = igual ? igual.value : '';
            }
        } else if (cidadeTexto) {
            cidade.hidden = true;
            cidadeTexto.hidden = false;
            cidadeTexto.value = selecionada || '';
        } else {
            cidade.replaceChildren(new Option(rotuloCidade, ''));
        }
    }

    estado.addEventListener('change', async () => {
        await preencherCidades(estado.value, '');
        if (aoMudar) aoMudar();
    });
    cidade.addEventListener('change', () => { if (aoMudar) aoMudar(); });
    if (cidadeTexto) {
        cidadeTexto.addEventListener('input', atrasar(() => { if (aoMudar) aoMudar(); }, 400));
    }

    return {
        async iniciar() {
            const estados = await carregarEstados();
            estado.replaceChildren(new Option(rotuloEstado, ''), ...estados.map((e) => new Option(e.nome, e.sigla)));
            resetarCidade();
        },
        async definir(uf, nomeCidade) {
            const existe = Array.from(estado.options).some((o) => o.value === uf);
            estado.value = existe ? uf : '';
            await preencherCidades(estado.value, nomeCidade);
        },
        obterEstado() { return estado.value; },
        obterCidade() {
            return cidadeTexto && !cidadeTexto.hidden ? cidadeTexto.value.trim() : cidade.value;
        }
    };
}

// =====================================================================
// CARTÕES DE EMPRESA
// =====================================================================

// Linha da página de busca
function criarCartaoLista(e) {
    const linha = criar('div', 'co-row');
    linha.append(criarLogo(e, 'co-logo'));

    const corpo = criar('div', 'co-body');
    const topo = criar('div', 'co-top');
    const identificacao = document.createElement('div');
    if (e.patrocinada) identificacao.append(seloPatrocinado());
    identificacao.append(criarNomeComLink(e), criar('div', 'co-cat', `${rotuloCategorias(e)} · ${e.tipoRotulo}`));
    topo.append(identificacao);
    corpo.append(topo);

    if (e.descricao) corpo.append(criar('p', 'co-desc', e.descricao));

    const meta = criar('div', 'co-meta');
    meta.append(criarSeloNota(e), criar('span', 'co-loc', `📍 ${e.cidade}, ${e.estado}`), criar('span', 'co-price', formatarFaixaPreco(e.precoMin, e.precoMax)));
    corpo.append(meta);

    const acoes = criar('div', 'co-actions');
    const ver = criar('a', 'co-btn', 'Ver empresa');
    ver.href = linkPerfil(e);
    acoes.append(ver);
    if (mostrarBotaoFavoritar()) {
        const favorito = criar('button', 'co-fav');
        favorito.type = 'button';
        favorito.dataset.id = e.id;
        favorito.dataset.nome = e.nome;
        pintarCoracao(favorito, ehFavorita(e.id));
        acoes.append(favorito);
    }

    linha.append(corpo, acoes);
    return linha;
}

// Cartão da seção "Empresas em destaque" da home
function criarCartaoDestaque(e) {
    const cartao = criar('div', 'co-card');

    const topo = criar('div', 'co-top');
    const id = criar('div', 'co-id');
    const textos = document.createElement('div');
    if (e.patrocinada) textos.append(seloPatrocinado());
    textos.append(criarNomeComLink(e), criar('div', 'co-cat', `${rotuloCategorias(e)} · ${e.tipoRotulo}`));
    id.append(criarLogo(e, 'co-logo'), textos);
    topo.append(id);
    cartao.append(topo);

    if (e.descricao) cartao.append(criar('p', 'co-desc', e.descricao));

    const meta = criar('div', 'co-meta');
    meta.append(criarSeloNota(e), criar('span', 'co-loc', `${e.cidade}, ${e.estado}`), criar('span', 'co-price', formatarFaixaPreco(e.precoMin, e.precoMax)));
    cartao.append(meta);
    const conhecer = criar('a', 'co-btn', 'Ver empresa'); // mesmo nome da busca (CR-05)
    conhecer.href = linkPerfil(e);
    cartao.append(conhecer);
    return cartao;
}

// Cartão da seção "Descubra novos negócios" da home
function criarCartaoNovo(e) {
    const cartao = criar('div', 'new-card');
    if (e.patrocinada) cartao.append(seloPatrocinado());
    if (ehNovo(e.criadoEm)) cartao.append(criar('span', 'new-badge', 'Novo'));
    cartao.append(criarNomeComLink(e), criar('div', 'co-cat', rotuloCategorias(e)));
    if (e.descricao) cartao.append(criar('p', 'co-desc', e.descricao));
    const conhecer = criar('a', 'new-link', 'Ver empresa →'); // mesmo nome da busca (CR-05)
    conhecer.href = linkPerfil(e);
    cartao.append(conhecer);
    return cartao;
}


// Uma avaliação (perfil e "Minha conta")
function criarItemAvaliacao(av) {
    const item = criar('article', 'av-item');
    const cabecalho = criar('div', 'av-cab');
    const info = criar('div', 'av-info');
    info.append(criar('div', 'av-nome', av.autor), criar('div', 'av-data', formatarData(av.criadoEm) + (av.editada ? ' · editada' : '')));
    cabecalho.append(criar('div', 'av-avatar', inicial(av.autor)), info, criarEstrelas(av.nota, `Nota ${av.nota} de 5`));
    item.append(cabecalho);
    if (av.comentario) item.append(criar('p', 'av-texto', av.comentario));
    return item;
}

// =====================================================================
// SESSÃO: usuário logado, cabeçalho e chamadas que exigem login
// O login devolve um token. Ele fica guardado junto do usuário no navegador e vai no
// cabeçalho "Authorization: Bearer ..." dos pedidos que exigem login (ex.: avaliar uma empresa).
// O servidor guarda só o hash do token e pode encerrar a sessão (logout).
// =====================================================================

function obterUsuarioLogado() {
    try {
        const bruto = localStorage.getItem(CHAVE_USUARIO) || sessionStorage.getItem(CHAVE_USUARIO);
        if (!bruto) return null;
        const usuario = JSON.parse(bruto);
        return usuario && typeof usuario.nome === 'string' && usuario.nome.trim() ? usuario : null;
    } catch (_) {
        return null; // storage bloqueado ou conteúdo corrompido: trata como deslogado
    }
}

// Depois de a empresa mudar o nome, atualiza o nome guardado no login (o cabeçalho mostra esse nome)
function atualizarNomeDoUsuarioLogado(nome) {
    [localStorage, sessionStorage].forEach((storage) => {
        try {
            const bruto = storage.getItem(CHAVE_USUARIO);
            if (!bruto) return;
            const usuario = JSON.parse(bruto);
            usuario.nome = nome;
            storage.setItem(CHAVE_USUARIO, JSON.stringify(usuario));
        } catch (_) { /* storage indisponível ou conteúdo corrompido: ignora */ }
    });
}

// Guarda um dado extra no login já salvo (ex.: o id da empresa da conta), no mesmo lugar onde o login está
function guardarNoUsuarioLogado(campo, valor) {
    [localStorage, sessionStorage].forEach((storage) => {
        try {
            const bruto = storage.getItem(CHAVE_USUARIO);
            if (!bruto) return;
            const usuario = JSON.parse(bruto);
            usuario[campo] = valor;
            storage.setItem(CHAVE_USUARIO, JSON.stringify(usuario));
        } catch (_) { /* storage indisponível: ignora */ }
    });
}

function limparLogin() {
    try {
        localStorage.removeItem(CHAVE_USUARIO);
        sessionStorage.removeItem(CHAVE_USUARIO);
    } catch (_) { /* sem acesso ao storage: nada a limpar */ }
}

async function sair() {
    const usuario = obterUsuarioLogado();
    if (usuario && usuario.token) {
        try {
            // Avisa o servidor para apagar a sessão (espera no máximo 1,5 s: sair nunca pode travar)
            await Promise.race([
                fetch(`${API_URL}/auth/logout`, { method: 'POST', headers: { Authorization: 'Bearer ' + usuario.token } }),
                new Promise((resolve) => setTimeout(resolve, 1500))
            ]);
        } catch (_) { /* sem conexão: mesmo assim sai deste navegador */ }
    }
    limparLogin();
    window.location.reload(); // recarrega a página e os botões "Entrar" / "Criar conta" voltam
}

// O link do nome aponta para perfil.html?id=<empresa da conta>. O id vem do servidor (GET /empresas/minha) e fica guardado no login.
function ligarNomeAoPerfil(link, usuario) {
    const idValido = (id) => Number.isInteger(id) && id > 0;
    let descobrindo = null;
    const descobrir = () => {
        if (!descobrindo) {
            descobrindo = chamarApiAutenticada('/empresas/minha').then((minha) => {
                if (!minha || !idValido(minha.id)) throw new ErroApi('Empresa não encontrada.', 404);
                guardarNoUsuarioLogado('empresaId', minha.id);
                link.href = 'perfil.html?id=' + minha.id;
                return minha.id;
            }).finally(() => { descobrindo = null; });
        }
        return descobrindo;
    };
    if (idValido(usuario.empresaId)) {
        link.href = 'perfil.html?id=' + usuario.empresaId;
    } else {
        link.href = '#';
        descobrir().catch(() => { /* o clique tenta de novo e mostra o motivo */ });
    }
    link.addEventListener('click', (evento) => {
        if (link.getAttribute('href') !== '#') return; // já sabemos o id: segue o link normalmente
        evento.preventDefault();
        descobrir().then((id) => window.location.assign('perfil.html?id=' + id))
            .catch((erro) => mostrarAviso(erro && erro.message ? erro.message : 'Não foi possível abrir a página da empresa.')); // aviso do site, não alert() (CR-05)
    });
}

// Monta o cabeçalho conforme o estado de login (só a parte "header-actions")
function renderizarCabecalho() {
    const area = document.querySelector('.header-actions');
    if (!area) return;
    const usuario = obterUsuarioLogado();

    if (usuario) {
        const caixa = criar('div', 'user-box');
        const ehEmpresa = usuario.tipoPerfil === 'EMPRESA';
        // Conta de empresa: o nome é um link para a página pública da própria empresa
        // Conta de usuário: o nome leva para "Minha conta"
        const nome = criar('a', 'user-name', usuario.nome); // textContent: o nome nunca é interpretado como HTML
        // Conta de administrador: o nome leva para o painel (admin.html)
        const ehAdmin = usuario.tipoPerfil === 'ADMIN';
        nome.title = usuario.nome + (ehEmpresa ? ' (ver página da empresa)' : ehAdmin ? ' (área do administrador)' : ' (minha conta)');
        if (ehEmpresa) ligarNomeAoPerfil(nome, usuario);
        else nome.href = ehAdmin ? 'admin.html' : 'conta.html';
        const botaoSair = criar('button', 'btn btn-ghost', 'Sair');
        botaoSair.type = 'button';
        botaoSair.addEventListener('click', sair);
        caixa.append(nome);
        // Empresa no computador: atalhos para o desempenho e a edição (no celular eles ficam na barra de baixo)
        if (ehEmpresa) {
            [['desempenho.html', 'Desempenho'], ['editar-empresa.html', 'Editar']].forEach(([href, texto]) => {
                const atalho = criar('a', 'btn btn-ghost user-atalho', texto);
                atalho.href = href;
                if (paginaAtual() === href) atalho.setAttribute('aria-current', 'page');
                caixa.append(atalho);
            });
        }
        caixa.append(botaoSair);
        area.replaceChildren(caixa);
    } else {
        const entrar = criar('a', 'btn btn-ghost', 'Entrar');
        entrar.href = 'login.html';
        const criarConta = criar('a', 'btn btn-primary', 'Criar conta');
        criarConta.href = 'cadastro.html';
        area.replaceChildren(entrar, criarConta);
    }
    montarNavegacaoApp(usuario);
}

// =====================================================================
// CELULAR: barra de navegação no pé da tela, como num aplicativo.
// É montada em todas as páginas com cabeçalho, mas o CSS só a mostra em telas estreitas
// (no computador fica escondida e o cabeçalho continua o de sempre).
// Os ícones são SVG montados com createElementNS: nada entra como HTML.
// =====================================================================

const SVG_NS = 'http://www.w3.org/2000/svg';
const ICONES_NAV = {
    inicio: ['M3 10.5 12 3l9 7.5V20a1 1 0 0 1-1 1h-5v-6h-6v6H4a1 1 0 0 1-1-1z'],
    buscar: ['M11 4a7 7 0 1 0 0 14a7 7 0 1 0 0-14z', 'm20 20-4-4'],
    favoritas: ['M12 20s-7.5-4.6-9.3-9C1.6 8 3.6 5 6.8 5c2.1 0 3.6 1.2 5.2 3 1.6-1.8 3.1-3 5.2-3 3.2 0 5.2 3 4.1 6-1.8 4.4-9.3 9-9.3 9z'],
    conta: ['M12 4a4 4 0 1 0 0 8a4 4 0 1 0 0-8z', 'M4 21c.6-3.9 3.9-6.5 8-6.5s7.4 2.6 8 6.5'],
    empresa: ['M3.5 9 5 4h14l1.5 5', 'M4.5 9v11h15V9', 'M3.5 9h17', 'M10 20v-5h4v5'],
    editar: ['M4 20h4L19 9l-4-4L4 16z', 'm13.5 6.5 4 4'],
    desempenho: ['M4 20h16', 'M7 16v-4', 'M12 16V7', 'M17 16v-7'],
    painel: ['M12 3 20 6v6c0 4.4-3.3 8.2-8 9-4.7-.8-8-4.6-8-9V6z', 'm8.5 12 2.5 2.5 4.5-5'],
    entrar: ['M14 4h5a1 1 0 0 1 1 1v14a1 1 0 0 1-1 1h-5', 'M10 16.5 14.5 12 10 7.5', 'M14.5 12H3']
};

function criarIcone(caminhos) {
    const svg = document.createElementNS(SVG_NS, 'svg');
    svg.setAttribute('viewBox', '0 0 24 24');
    svg.setAttribute('aria-hidden', 'true');
    svg.setAttribute('focusable', 'false');
    caminhos.forEach((d) => {
        const caminho = document.createElementNS(SVG_NS, 'path');
        caminho.setAttribute('d', d);
        svg.append(caminho);
    });
    return svg;
}

// Nome do arquivo da página atual, sempre com ".html" (ex.: "busca.html").
// Publicado, o Cloudflare usa endereços sem ".html" (/busca em vez de /busca.html); no PC, com. Os dois dão o mesmo nome.
function paginaAtual() {
    const nome = location.pathname.split('/').pop() || 'index.html';
    return /\.[a-z0-9]+$/i.test(nome) ? nome : nome + '.html';
}

function montarNavegacaoApp(usuario) {
    document.querySelectorAll('.nav-app').forEach((antiga) => antiga.remove());
    const pagina = paginaAtual();
    const params = new URLSearchParams(location.search);
    const naBusca = pagina === 'busca.html';
    const soFavoritas = params.get('favoritas') === 'true';

    const itens = [
        { icone: 'inicio', rotulo: 'Início', href: 'index.html', ativo: pagina === 'index.html' },
        { icone: 'buscar', rotulo: 'Buscar', href: 'busca.html', ativo: naBusca && !soFavoritas }
    ];
    const tipo = usuario && usuario.tipoPerfil;
    if (tipo === 'USUARIO') {
        itens.push({ icone: 'favoritas', rotulo: 'Favoritas', href: 'busca.html?favoritas=true', ativo: naBusca && soFavoritas });
        itens.push({ icone: 'conta', rotulo: 'Conta', href: 'conta.html', ativo: pagina === 'conta.html' });
    } else if (tipo === 'EMPRESA') {
        const naPropriaPagina = pagina === 'perfil.html' && Number.isInteger(usuario.empresaId) && params.get('id') === String(usuario.empresaId);
        itens.push({ icone: 'empresa', rotulo: 'Minha página', paginaDaEmpresa: true, ativo: naPropriaPagina });
        itens.push({ icone: 'desempenho', rotulo: 'Desempenho', href: 'desempenho.html', ativo: pagina === 'desempenho.html' });
        itens.push({ icone: 'editar', rotulo: 'Editar', href: 'editar-empresa.html', ativo: pagina === 'editar-empresa.html' });
    } else if (tipo === 'ADMIN') {
        itens.push({ icone: 'painel', rotulo: 'Painel', href: 'admin.html', ativo: pagina === 'admin.html' });
    } else {
        itens.push({ icone: 'entrar', rotulo: 'Entrar', href: 'login.html', ativo: false });
    }

    const nav = criar('nav', itens.length >= 5 ? 'nav-app nav-cinco' : 'nav-app');
    nav.setAttribute('aria-label', 'Navegação principal');
    itens.forEach((item) => {
        const link = criar('a', 'nav-app-item');
        if (item.paginaDaEmpresa) ligarNomeAoPerfil(link, usuario); // descobre o id da empresa, se ainda não souber
        else link.href = item.href;
        if (item.ativo) link.setAttribute('aria-current', 'page');
        link.append(criarIcone(ICONES_NAV[item.icone]), criar('span', null, item.rotulo));
        nav.append(link);
    });
    document.body.append(nav);
    document.body.classList.add('tem-nav-app');
}

// Conta uma visita ou um clique no painel de desempenho da empresa. Nunca atrapalha a página:
// "keepalive" deixa o envio terminar mesmo se o clique abrir outra página, e qualquer erro é ignorado.
// O login vai junto (se houver) só para o servidor não contar a própria empresa nem o admin.
function registrarEvento(empresaId, tipo) {
    const usuario = obterUsuarioLogado();
    const headers = { 'Content-Type': 'application/json' };
    if (usuario && usuario.token) headers.Authorization = 'Bearer ' + usuario.token;
    try {
        fetch(`${API_URL}/empresas/${encodeURIComponent(empresaId)}/eventos`, {
            method: 'POST', keepalive: true, headers, body: JSON.stringify({ tipo })
        }).catch(() => { /* contagem é opcional */ });
    } catch (_) { /* navegador sem fetch/keepalive: segue sem contar */ }
}

// Chamada que exige login. 204 -> null. Sessão vencida (401) limpa o login e atualiza o cabeçalho.
async function chamarApiAutenticada(caminho, { method = 'GET', corpo } = {}) {
    const usuario = obterUsuarioLogado();
    if (!usuario || !usuario.token) throw new ErroApi('Faça login para continuar.', 401);

    const opcoes = { method, headers: { Authorization: 'Bearer ' + usuario.token } };
    if (corpo instanceof FormData) {
        opcoes.body = corpo; // envio de arquivo: o navegador monta o multipart (e o Content-Type com o "boundary")
    } else if (corpo !== undefined) {
        opcoes.headers['Content-Type'] = 'application/json';
        opcoes.body = JSON.stringify(corpo);
    }

    const resposta = await fetchApi(`${API_URL}${caminho}`, opcoes);
    if (resposta.status === 204) return null;
    if (!resposta.ok) {
        let mensagem = 'Não foi possível concluir a ação.';
        try {
            const dados = await resposta.json();
            if (dados && dados.erro) mensagem = dados.erro;
        } catch (_) { /* resposta sem JSON: mantém a mensagem padrão */ }
        if (resposta.status === 401) {
            limparLogin();
            renderizarCabecalho();
        }
        throw new ErroApi(mensagem, resposta.status);
    }
    return resposta.json();
}

// =====================================================================
// FAVORITOS (salvos no banco, por usuário; só contas de usuário favoritam)
// =====================================================================

let _favoritos = null; // ids das favoritas do usuário logado (null = ainda não carregado)

// Quem não é conta de pessoa (empresa ou administrador) não favorita: a mensagem diz qual é a conta
function msgNaoFavorita(usuario) {
    return usuario && usuario.tipoPerfil === 'ADMIN'
        ? 'A conta de administrador não favorita empresas.'
        : 'Contas de empresa não podem favoritar empresas.';
}

function usuarioPodeFavoritar() {
    const usuario = obterUsuarioLogado();
    return Boolean(usuario && usuario.token && usuario.tipoPerfil === 'USUARIO');
}

// CR-16: o botão de favoritar aparece para quem pode usar (conta de usuário) e para quem não entrou
// (o clique convida a entrar). Contas de empresa e de administrador nunca favoritam, então não veem o botão.
function mostrarBotaoFavoritar() {
    const usuario = obterUsuarioLogado();
    return !usuario || !usuario.token || usuario.tipoPerfil === 'USUARIO';
}

async function carregarFavoritos() {
    if (!usuarioPodeFavoritar()) {
        _favoritos = new Set();
        return _favoritos;
    }
    if (_favoritos) return _favoritos;
    try {
        const dados = await chamarApiAutenticada('/favoritos');
        _favoritos = new Set(dados.ids);
    } catch (_) {
        _favoritos = new Set(); // sem conexão ou sessão vencida: segue sem corações marcados
    }
    return _favoritos;
}

function ehFavorita(id) {
    return Boolean(_favoritos && _favoritos.has(id));
}

// Coração dos cartões (só o símbolo) ou botão "Favoritar" do perfil (com texto)
function pintarCoracao(botao, favorita) {
    botao.classList.toggle('favorita', favorita);
    botao.setAttribute('aria-pressed', String(favorita));
    // CR-17: com o nome da empresa (data-nome), o leitor de tela diferencia os corações da lista
    const nome = botao.dataset.nome;
    botao.setAttribute('aria-label', nome
        ? (favorita ? `Remover ${nome} dos favoritos` : `Adicionar ${nome} aos favoritos`)
        : (favorita ? 'Remover dos favoritos' : 'Adicionar aos favoritos'));
    if (botao.classList.contains('p-fav')) botao.textContent = favorita ? '♥ Favorita' : '♡ Favoritar';
    else botao.textContent = favorita ? '♥' : '♡';
}

// Mensagem flutuante que some sozinha (opcionalmente com um link, ex.: "Entrar")
function mostrarAviso(mensagem, link) {
    let aviso = document.getElementById('aviso-flutuante');
    if (!aviso) {
        aviso = criar('div', 'aviso-flutuante');
        aviso.id = 'aviso-flutuante';
        aviso.setAttribute('role', 'status');
        aviso.setAttribute('aria-live', 'polite');
        document.body.append(aviso);
    }
    aviso.replaceChildren(document.createTextNode(mensagem));
    if (link) {
        const anchor = criar('a', null, link.texto);
        anchor.href = link.href;
        aviso.append(anchor);
    }
    aviso.classList.add('visivel');
    clearTimeout(aviso._temporizador);
    aviso._temporizador = setTimeout(() => aviso.classList.remove('visivel'), 6000);
}

/**
 * Mini tela de confirmação, no lugar do confirm() do navegador. Devolve uma Promise: true se a pessoa clicou
 * no botão da ação; false se clicou em Cancelar, apertou Esc ou clicou fora da caixa.
 * O texto pode ter o nome de uma empresa (digitado por outra pessoa): tudo entra com textContent.
 * perigo: botão da ação em vermelho (apagar, suspender, encerrar...).
 */
function confirmar({ titulo, texto, acao, perigo = true }) {
    return new Promise((resolver) => {
        const anterior = document.activeElement;
        const janela = criar('dialog', 'confirmacao');
        const cabecalho = criar('h2', null, titulo);
        cabecalho.id = 'confirmacao-titulo';
        const explicacao = criar('p', null, texto);
        explicacao.id = 'confirmacao-texto';
        janela.setAttribute('aria-labelledby', cabecalho.id);
        janela.setAttribute('aria-describedby', explicacao.id);

        const cancelar = criar('button', 'confirmacao-cancelar', 'Cancelar');
        cancelar.type = 'button';
        const ok = criar('button', 'confirmacao-ok' + (perigo ? ' perigo' : ''), acao);
        ok.type = 'button';
        const botoes = criar('div', 'confirmacao-botoes');
        botoes.append(cancelar, ok);
        janela.append(cabecalho, explicacao, botoes);

        let resposta = false;
        cancelar.addEventListener('click', () => janela.close());
        ok.addEventListener('click', () => { resposta = true; janela.close(); });
        // Clique no fundo escuro, fora da caixa (o clique na borda interna da caixa também tem o <dialog> como alvo)
        janela.addEventListener('click', (evento) => {
            if (evento.target !== janela) return;
            const r = janela.getBoundingClientRect();
            const dentro = evento.clientX >= r.left && evento.clientX <= r.right && evento.clientY >= r.top && evento.clientY <= r.bottom;
            if (!dentro) janela.close();
        });
        // Esc também fecha (o navegador dispara "close" sem resposta)
        janela.addEventListener('close', () => {
            janela.remove();
            if (anterior && typeof anterior.focus === 'function' && document.contains(anterior)) anterior.focus();
            resolver(resposta);
        });

        document.body.append(janela);
        janela.showModal();
        cancelar.focus(); // o mais seguro fica escolhido: Enter sem querer não apaga nada
    });
}

/**
 * Favorita/desfavorita uma empresa. O coração muda na hora e volta atrás se o servidor recusar.
 * "retorno" é a página para onde o login deve voltar (só os formatos aceitos pelo login).
 * Devolve true se o servidor aceitou a mudança.
 */
async function alternarFavorito(botao, empresaId, retorno) {
    const usuario = obterUsuarioLogado();
    if (!usuario || !usuario.token) {
        mostrarAviso('Entre na sua conta para favoritar empresas.', { texto: 'Entrar', href: 'login.html?retorno=' + encodeURIComponent(retorno) });
        return;
    }
    if (usuario.tipoPerfil !== 'USUARIO') {
        mostrarAviso(msgNaoFavorita(usuario));
        return;
    }
    if (botao.disabled) return;

    await carregarFavoritos();
    const favoritar = !ehFavorita(empresaId);
    botao.disabled = true;
    pintarCoracao(botao, favoritar);
    try {
        await chamarApiAutenticada(`/favoritos/${empresaId}`, { method: favoritar ? 'PUT' : 'DELETE' });
        if (favoritar) _favoritos.add(empresaId);
        else _favoritos.delete(empresaId);
        return true;
    } catch (erro) {
        pintarCoracao(botao, !favoritar); // desfaz
        if (erro instanceof ErroApi && erro.status === 401) {
            mostrarAviso('Sua sessão expirou. Entre novamente para favoritar.', { texto: 'Entrar', href: 'login.html?retorno=' + encodeURIComponent(retorno) });
        } else {
            mostrarAviso(mensagemDoErro(erro));
        }
        return false;
    } finally {
        botao.disabled = false;
    }
}

// "Tecnologia, Design": todas as categorias da empresa (a principal primeiro)
function rotuloCategorias(empresa) {
    return empresa.categorias && empresa.categorias.length
        ? empresa.categorias.map((c) => c.rotulo).join(', ')
        : empresa.categoriaRotulo;
}

// Mensagem que aparece na próxima página aberta (ex.: depois de inativar a conta ou de entrar numa conta inativa)
const CHAVE_AVISO = 'nexsite_aviso';

function avisarNaProximaPagina(texto) {
    try { sessionStorage.setItem(CHAVE_AVISO, texto); } catch (_) { /* sem storage: segue sem o aviso */ }
}

function mostrarAvisoPendente() {
    try {
        const texto = sessionStorage.getItem(CHAVE_AVISO);
        if (!texto) return;
        sessionStorage.removeItem(CHAVE_AVISO);
        mostrarAviso(texto);
    } catch (_) { /* sem storage: nada a mostrar */ }
}

// =====================================================================
// INÍCIO: o que toda página faz ao abrir. Cada página carrega só os arquivos dela,
// então aqui só são chamadas as funções que existem na página aberta.
// =====================================================================

document.addEventListener('DOMContentLoaded', () => {

    // 1. Passa o texto digitado na busca da index para o campo da página de busca
    const urlParams = new URLSearchParams(window.location.search);
    const query = urlParams.get('q');
    const searchInput = document.querySelector('.search-bar input[type="text"]');
    if (query && searchInput) {
        searchInput.value = query;
    }

    // 2. Módulos de cada página (cada um também confere se a página tem os elementos dele)
    if (typeof iniciarHome === 'function') iniciarHome();                         // js/inicio.js
    if (typeof iniciarBusca === 'function') iniciarBusca();                       // js/busca.js
    if (typeof iniciarFiltrosMobile === 'function') iniciarFiltrosMobile();       // js/busca.js
    if (typeof iniciarCadastroEmpresa === 'function') {                           // js/campos-empresa.js
        camposEmpresaProntos = iniciarCadastroEmpresa(); // cadastro e edição usam os mesmos campos
    }
    if (typeof iniciarEdicaoEmpresa === 'function') iniciarEdicaoEmpresa();       // js/editar-empresa.js
    if (typeof iniciarDesempenho === 'function') iniciarDesempenho();             // js/desempenho.js
    if (typeof iniciarContagemLogin === 'function') iniciarContagemLogin();       // js/entrar.js
    if (typeof iniciarPerfil === 'function') iniciarPerfil();                     // js/perfil.js
    if (typeof iniciarConta === 'function') iniciarConta();                       // js/conta.js
    if (typeof iniciarAdmin === 'function') iniciarAdmin();                       // js/admin.js

    // 2.5 Cabeçalho: nome do usuário e "Sair" no lugar de "Entrar" / "Criar conta"
    renderizarCabecalho();
    mostrarAvisoPendente(); // ex.: "Sua conta foi reativada" depois do login

    // 3. Login e cadastro (js/entrar.js)
    if (typeof iniciarEntrada === 'function') iniciarEntrada();
});
