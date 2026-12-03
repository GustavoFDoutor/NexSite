// =====================================================================
// NexSite: script único de todas as páginas. O endereço da API vem de js/config.js (carregado antes deste).
// Cada página só ativa o trecho dela, quando encontra os elementos certos.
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
    const favorito = criar('button', 'co-fav');
    favorito.type = 'button';
    favorito.dataset.id = e.id;
    pintarCoracao(favorito, ehFavorita(e.id));
    acoes.append(ver, favorito);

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
    const conhecer = criar('a', 'co-btn', 'Conhecer empresa');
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
    const conhecer = criar('a', 'new-link', 'Conhecer empresa →');
    conhecer.href = linkPerfil(e);
    cartao.append(conhecer);
    return cartao;
}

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
    function configurarFavoritas() {
        const usuario = obterUsuarioLogado();
        elFavoritas.checked = f.favoritas;
        elDicaFavoritas.hidden = true;
        elFavoritas.disabled = false;
        if (!usuario || !usuario.token) {
            elFavoritas.disabled = true;
            const entrar = criar('a', null, 'Entrar');
            entrar.href = 'login.html?retorno=' + encodeURIComponent('busca.html?' + paramsDaUrl({ ...f, favoritas: true, pagina: 1 }));
            elDicaFavoritas.replaceChildren(document.createTextNode('Entre na sua conta para filtrar pelas suas favoritas. '), entrar);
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
    if (!usuarioLogado || !usuarioLogado.token) {
        chipFavoritas.disabled = true;
        const entrar = criar('a', null, 'Entrar');
        entrar.href = 'login.html?retorno=' + encodeURIComponent('busca.html?' + paramsDaUrl({ ...f, favoritas: true, pagina: 1 }));
        elDicaFavoritas.replaceChildren(document.createTextNode('Entre na sua conta para filtrar pelas suas favoritas. '), entrar);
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

// =====================================================================
// CADASTRO: campos extras da empresa (categoria, tipo, local, preço)
// =====================================================================

let seletorCadastro = null;
let atualizarChipsCadastro = null;          // redesenha os chips de categoria (a tela de edição usa para preencher)
let camposEmpresaProntos = Promise.resolve(); // termina quando categorias, tipos e estados já foram carregados
let categoriasCadastro = []; // categorias escolhidas, na ordem em que foram marcadas (a primeira é a principal)
const MAX_CATEGORIAS = 3;

/**
 * Lê e confere os campos do anúncio da empresa (usados no cadastro e na edição).
 * Devolve { dados } quando está tudo certo ou { erro: 'mensagem' } no primeiro problema.
 * O back-end repete todas essas regras: aqui é só para avisar mais rápido.
 */
function lerDadosDoAnuncio() {
    const categorias = [...categoriasCadastro];
    const tipoEmpresa = document.getElementById('tipoEmpresa').value;
    const estado = document.getElementById('estado').value;
    const cidade = seletorCadastro ? seletorCadastro.obterCidade() : '';
    const precoMin = parseFloat(document.getElementById('precoMin').value);
    const precoMax = parseFloat(document.getElementById('precoMax').value);
    const descricao = document.getElementById('descricao').value.trim();
    const site = document.getElementById('site').value.trim();
    const telefone = document.getElementById('telefone').value.trim();

    // "campo": qual campo destacar em vermelho quando há erro
    if (!categorias.length) return { erro: 'Escolha pelo menos uma categoria para a empresa.', campo: 'categoriasEmpresa' };
    if (!tipoEmpresa) return { erro: 'Informe se a empresa é prestadora de serviços, loja ou site.', campo: 'tipoEmpresa' };
    if (!estado || !cidade) return { erro: 'Informe o estado e a cidade da empresa.', campo: estado ? 'cidade' : 'estado' };
    if (Number.isNaN(precoMin) || Number.isNaN(precoMax)) return { erro: 'Informe a faixa de preço (mínimo e máximo).', campo: Number.isNaN(precoMin) ? 'precoMin' : 'precoMax' };
    if (precoMin < 0 || precoMax < 0) return { erro: 'A faixa de preço não pode ser negativa.', campo: precoMin < 0 ? 'precoMin' : 'precoMax' };
    if (precoMax < precoMin) return { erro: 'O preço máximo não pode ser menor que o mínimo.', campo: 'precoMax' };

    return {
        dados: {
            categorias: categorias, // de 1 a 3; a primeira é a principal
            tipoEmpresa: tipoEmpresa,
            estado: estado,
            cidade: cidade,
            precoMin: precoMin,
            precoMax: precoMax,
            descricao: descricao || null,
            site: site || null,         // opcional: o back-end confere o formato
            telefone: telefone || null  // opcional
        }
    };
}

async function iniciarCadastroEmpresa() {
    const campos = document.getElementById('empresaFields');
    if (!campos) return;

    seletorCadastro = criarSeletorLocalidade({
        estado: document.getElementById('estado'),
        cidade: document.getElementById('cidade'),
        cidadeTexto: document.getElementById('cidadeTexto'),
        rotuloEstado: 'Selecione o estado',
        rotuloCidade: 'Selecione a cidade'
    });

    const telefone = document.getElementById('telefone');
    if (telefone) {
        telefone.addEventListener('input', () => { telefone.value = mascararTelefone(telefone.value); });
    }

    const [opcoes] = await Promise.allSettled([carregarOpcoes(), seletorCadastro.iniciar()]);

    if (opcoes.status === 'fulfilled') {
        const tipo = document.getElementById('tipoEmpresa');
        opcoes.value.tipos.forEach((o) => tipo.append(new Option(o.rotulo, o.valor)));

        // categorias: de 1 a 3, em chips. A primeira marcada vira a principal.
        const grupo = document.getElementById('categoriasEmpresa');
        const dica = document.getElementById('dicaCategorias');
        const textoDica = dica.textContent;
        const chips = opcoes.value.categorias.map((o) => {
            const chip = criar('button', 'chip-option', o.rotulo);
            chip.type = 'button';
            chip.dataset.valor = o.valor;
            chip.dataset.rotulo = o.rotulo;
            chip.setAttribute('aria-pressed', 'false');
            chip.addEventListener('click', () => {
                const posicao = categoriasCadastro.indexOf(o.valor);
                if (posicao >= 0) categoriasCadastro.splice(posicao, 1);
                else if (categoriasCadastro.length < MAX_CATEGORIAS) categoriasCadastro.push(o.valor);
                atualizarChips();
            });
            grupo.append(chip);
            return chip;
        });
        atualizarChipsCadastro = atualizarChips;
        function atualizarChips() {
            const cheio = categoriasCadastro.length >= MAX_CATEGORIAS;
            chips.forEach((chip) => {
                const posicao = categoriasCadastro.indexOf(chip.dataset.valor);
                const ativa = posicao >= 0;
                chip.classList.toggle('active', ativa);
                chip.setAttribute('aria-pressed', String(ativa));
                chip.disabled = cheio && !ativa; // com 3 escolhidas, as outras ficam bloqueadas
                chip.textContent = chip.dataset.rotulo + (posicao === 0 ? ' (principal)' : '');
            });
            dica.textContent = cheio ? '3 de 3 escolhidas. Desmarque uma para trocar.' : textoDica;
        }
    } else {
        document.getElementById('avisoOpcoes').hidden = false;
    }
}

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
    const favoritar = criar('button', 'p-fav');
    favoritar.type = 'button';
    pintarCoracao(favoritar, false);
    cabecalho.append(criar('h1', 'p-nome', e.nome), tags, criar('p', 'p-local', `📍 ${e.cidade}, ${e.estado}`), criar('div', 'p-nota'), favoritar);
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
    const favoritarBarra = criar('button', 'pb-fav');
    favoritarBarra.type = 'button';
    pintarCoracao(favoritarBarra, false);
    barra.append(favoritarBarra);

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
    function comDenuncia(item, av) {
        const usuario = obterUsuarioLogado();
        if (usuario && usuario.tipoPerfil === 'ADMIN') return item;
        if (estado.minha && estado.minha.id === av.id) return item;

        const botao = criar('button', 'av-denunciar', 'Denunciar');
        botao.dataset.denunciar = String(av.id);
        item.append(botao);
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
            .catch((erro) => alert(erro && erro.message ? erro.message : 'Não foi possível abrir a página da empresa.'));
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
    botao.setAttribute('aria-label', favorita ? 'Remover dos favoritos' : 'Adicionar aos favoritos');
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

// =====================================================================
// DESEMPENHO DA EMPRESA (desempenho.html)
// Visitas ao perfil e cliques em Site / WhatsApp / Ligar nos últimos 7 ou 30 dias, comparando com o período anterior.
// Só a própria empresa vê (o servidor recusa qualquer outra conta).
// =====================================================================
function iniciarDesempenho() {
    const secao = document.getElementById('desempenhoEmpresa');
    if (!secao) return;
    const area = document.getElementById('desempenhoEstado');

    const aoExpirar = (texto) => {
        secao.hidden = true;
        const entrar = criar('a', null, 'Entrar');
        entrar.href = 'login.html?retorno=desempenho.html';
        mostrarMensagem(area, 'Entre na conta da sua empresa', texto || 'Faça login com a conta da sua empresa para ver as visitas e os contatos.', false, entrar);
    };
    const usuario = obterUsuarioLogado();
    if (!usuario || !usuario.token) return aoExpirar();
    if (usuario.tipoPerfil !== 'EMPRESA') {
        const inicio = criar('a', null, 'Voltar para a página inicial');
        inicio.href = 'index.html';
        mostrarMensagem(area, 'Esta página é para contas de empresa', 'O desempenho mostra as visitas e os contatos do anúncio de uma empresa.', false, inicio);
        return;
    }

    const botoes = [...secao.querySelectorAll('.des-periodo button')];
    const status = document.getElementById('desStatus');
    const numero = new Intl.NumberFormat('pt-BR');
    const dataCurta = (iso) => {
        const [ano, mes, dia] = iso.split('-');
        return `${dia}/${mes}`;
    };

    // "+25% vs. anterior" (comparado com os 7 ou 30 dias antes); sem base de comparação, mostra só que é novo
    const variacao = (agora, antes, dias) => {
        const el = criar('span', 'des-variacao');
        if (antes === 0) {
            el.textContent = agora > 0 ? 'novo no período' : '—';
            if (agora > 0) el.classList.add('subiu');
            return el;
        }
        const pct = Math.round(((agora - antes) / antes) * 100);
        el.textContent = `${pct > 0 ? '+' : ''}${pct}% vs. anterior`;
        el.title = `Comparado com os ${dias} dias antes deste período`;
        if (pct > 0) el.classList.add('subiu');
        if (pct < 0) el.classList.add('caiu');
        return el;
    };

    const cartao = (rotulo, agora, antes, dias) => {
        const c = criar('div', 'des-cartao');
        c.append(criar('span', null, rotulo), criar('b', null, numero.format(agora)), variacao(agora, antes, dias));
        return c;
    };

    function desenhar(d) {
        const a = d.atual, p = d.anterior;
        document.getElementById('desPeriodoTexto').textContent =
            `De ${dataCurta(d.de)} a ${dataCurta(d.ate)} (hoje incluído).`;
        document.getElementById('desCartoes').replaceChildren(
            cartao('Visitas ao perfil', a.visitas, p.visitas, d.dias),
            cartao('Cliques no WhatsApp', a.whatsapp, p.whatsapp, d.dias),
            cartao('Cliques em Ligar', a.ligar, p.ligar, d.dias),
            cartao('Cliques no site', a.site, p.site, d.dias)
        );

        // Taxa de contato: de cada 100 visitas, quantas viraram um clique em algum contato
        const ctr = document.getElementById('desCtr');
        if (a.visitas > 0) {
            const taxa = Math.round((a.cliques / a.visitas) * 100);
            ctr.replaceChildren('Taxa de contato: ', criar('b', null, `${taxa}%`),
                ` (${numero.format(a.cliques)} ${a.cliques === 1 ? 'clique' : 'cliques'} em contatos a cada ${numero.format(a.visitas)} ${a.visitas === 1 ? 'visita' : 'visitas'}).`);
        } else {
            ctr.textContent = '';
        }

        // Gráfico: uma barra por dia, altura proporcional ao dia com mais visitas
        const maiorDia = Math.max(0, ...d.porDia.map((x) => x.visitas));
        const maior = Math.max(1, maiorDia);
        const grafico = document.getElementById('desGrafico');
        grafico.replaceChildren(...d.porDia.map((x) => {
            const barra = criar('div', x.visitas ? 'des-barra' : 'des-barra zero');
            barra.style.height = `${(x.visitas / maior) * 100}%`;
            barra.title = `${dataCurta(x.dia)}: ${x.visitas} ${x.visitas === 1 ? 'visita' : 'visitas'}, ${x.cliques} ${x.cliques === 1 ? 'clique' : 'cliques'}`;
            return barra;
        }));
        grafico.setAttribute('aria-label', `Visitas por dia: ${numero.format(a.visitas)} no total, no máximo ${numero.format(maiorDia)} num dia.`);
        document.getElementById('desEixoInicio').textContent = dataCurta(d.de);
        document.getElementById('desEixoFim').textContent = 'Hoje';
        // Sem nenhuma visita no período: só o aviso, sem um gráfico em branco
        document.getElementById('desVazio').hidden = a.visitas > 0;
        secao.querySelector('.des-grafico-area').hidden = a.visitas === 0;
    }

    async function carregar(dias) {
        botoes.forEach((b) => {
            b.setAttribute('aria-pressed', String(Number(b.dataset.dias) === dias));
            b.disabled = true;
        });
        status.textContent = '';
        status.classList.remove('erro');
        try {
            desenhar(await chamarApiAutenticada(`/empresas/minha/desempenho?dias=${dias}`));
            secao.hidden = false;
        } catch (erro) {
            if (erro instanceof ErroApi && erro.status === 401) return aoExpirar('Sua sessão expirou. Entre novamente.');
            secao.hidden = false;
            status.textContent = mensagemDoErro(erro);
            status.classList.add('erro');
        } finally {
            botoes.forEach((b) => { b.disabled = false; });
        }
    }

    botoes.forEach((b) => b.addEventListener('click', () => {
        if (b.getAttribute('aria-pressed') !== 'true') carregar(Number(b.dataset.dias));
    }));
    carregar(30);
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

// =====================================================================
// SEGURANÇA DA CONTA: trocar e-mail e senha (conta.html para pessoas, editar-empresa.html para empresas)
// O bloco só aparece para o tipo de conta do atributo data-para. "aoExpirar" é chamado se a sessão vencer.
// =====================================================================

function mostrarSegurancaConta(aoExpirar) {
    const secao = document.getElementById('segurancaConta');
    if (!secao || secao.dataset.iniciado) return;
    const usuario = obterUsuarioLogado();
    if (!usuario || usuario.tipoPerfil !== secao.dataset.para) return;
    secao.dataset.iniciado = 'sim';
    secao.hidden = false;

    const emailAtual = document.getElementById('segEmailAtual');
    emailAtual.textContent = usuario.email || '—';

    function status(elemento, texto, erro) {
        elemento.className = 'seg-status' + (erro ? ' erro' : '');
        elemento.textContent = texto;
    }

    // Envia o pedido com o botão travado; devolve a resposta ou null (o erro já foi mostrado)
    async function enviar(form, elStatus, caminho, corpo) {
        const botao = form.querySelector('button[type="submit"]');
        botao.disabled = true;
        status(elStatus, 'Salvando…', false);
        try {
            return { resposta: await chamarApiAutenticada(caminho, { method: 'PUT', corpo }) };
        } catch (erro) {
            if (erro instanceof ErroApi && erro.status === 401) {
                secao.hidden = true;
                aoExpirar();
            } else {
                status(elStatus, mensagemDoErro(erro), true);
            }
            return null;
        } finally {
            botao.disabled = false;
        }
    }

    // ---------- trocar e-mail (pessoa e empresa; o admin não tem: o e-mail dele vem do ADMIN_EMAIL) ----------
    const formEmail = document.getElementById('formTrocaEmail');
    const elNovoEmail = document.getElementById('segNovoEmail');
    const elSenhaEmail = document.getElementById('segSenhaEmail');
    const statusEmail = document.getElementById('segStatusEmail');

    if (formEmail) formEmail.addEventListener('submit', async (evento) => {
        evento.preventDefault();
        const novoEmail = elNovoEmail.value.trim();
        if (!novoEmail) { status(statusEmail, 'Informe o novo e-mail.', true); return; }
        if (!elNovoEmail.checkValidity()) { status(statusEmail, 'Forneça um e-mail válido.', true); return; }
        if (!elSenhaEmail.value) { status(statusEmail, 'Informe a senha atual.', true); return; }

        const r = await enviar(formEmail, statusEmail, '/conta/email', { novoEmail, senhaAtual: elSenhaEmail.value });
        if (!r) return;
        guardarNoUsuarioLogado('email', r.resposta.email);
        emailAtual.textContent = r.resposta.email;
        const dadosEmail = document.getElementById('contaEmail'); // "Meus dados" na página Minha conta
        if (dadosEmail) dadosEmail.textContent = r.resposta.email;
        formEmail.reset();
        status(statusEmail, 'E-mail alterado. Use o novo e-mail para entrar.', false);
    });

    // ---------- trocar senha ----------
    const formSenha = document.getElementById('formTrocaSenha');
    const elAtual = document.getElementById('segSenhaAtual');
    const elNova = document.getElementById('segNovaSenha');
    const elConfirmar = document.getElementById('segConfirmarSenha');
    const statusSenha = document.getElementById('segStatusSenha');

    formSenha.addEventListener('submit', async (evento) => {
        evento.preventDefault();
        // Mesmas regras do back-end (ele confere de novo)
        if (!elAtual.value) { status(statusSenha, 'Informe a senha atual.', true); return; }
        if (elNova.value.length < 8 || elNova.value.length > 72) { status(statusSenha, 'A nova senha deve ter entre 8 e 72 caracteres.', true); return; }
        if (elNova.value !== elConfirmar.value) { status(statusSenha, 'A confirmação não é igual à nova senha.', true); return; }
        if (elNova.value === elAtual.value) { status(statusSenha, 'A nova senha deve ser diferente da atual.', true); return; }

        const r = await enviar(formSenha, statusSenha, '/conta/senha', { senhaAtual: elAtual.value, novaSenha: elNova.value });
        if (!r) return;
        formSenha.reset();
        status(statusSenha, 'Senha alterada. Os outros aparelhos foram desconectados.', false);
    });

    // ---------- inativar a conta (nada é apagado; entrar de novo reativa) ----------
    const formInativar = document.getElementById('formInativar');
    if (!formInativar) return; // a área do administrador não tem (a conta de admin não pode ser inativada)
    const elSenhaInativar = document.getElementById('segSenhaInativar');
    const statusInativar = document.getElementById('segStatusInativar');
    const ehEmpresa = usuario.tipoPerfil === 'EMPRESA';
    document.getElementById('segTextoInativar').textContent = ehEmpresa
        ? 'O anúncio da sua empresa sai do site (busca, página inicial e perfil) e você sai de todos os aparelhos. Nada é apagado: para voltar, é só entrar de novo com seu e-mail e senha.'
        : 'Sua conta fica desativada e você sai de todos os aparelhos. Suas avaliações continuam publicadas. Nada é apagado: para voltar, é só entrar de novo com seu e-mail e senha.';

    formInativar.addEventListener('submit', async (evento) => {
        evento.preventDefault();
        if (!elSenhaInativar.value) { status(statusInativar, 'Informe a senha atual.', true); return; }
        const pergunta = ehEmpresa
            ? 'O anúncio da sua empresa sai do site até você entrar de novo.'
            : 'Você poderá voltar entrando de novo com seu e-mail e senha.';
        if (!await confirmar({ titulo: 'Inativar a conta?', texto: pergunta, acao: 'Inativar conta' })) return;

        const r = await enviar(formInativar, statusInativar, '/conta/inativar', { senhaAtual: elSenhaInativar.value });
        if (!r) return;
        limparLogin(); // o servidor já encerrou todas as sessões
        avisarNaProximaPagina('Sua conta foi inativada. Para voltar, é só entrar de novo com seu e-mail e senha.');
        window.location.assign('index.html');
    });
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

    function abrir(nome) {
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
        if (window.location.hash !== '#' + nome) history.replaceState(null, '', '#' + nome);
    }
    abas.forEach((b) => b.addEventListener('click', () => abrir(b.dataset.aba)));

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

// =====================================================================
// INÍCIO
// =====================================================================

document.addEventListener('DOMContentLoaded', () => {

    // 1. Passa o texto digitado na busca da index para o campo da página de busca
    const urlParams = new URLSearchParams(window.location.search);
    const query = urlParams.get('q');
    const searchInput = document.querySelector('.search-bar input[type="text"]');
    if (query && searchInput) {
        searchInput.value = query;
    }

    // 2. Módulos de cada página (só rodam se a página tiver os elementos deles)
    iniciarHome();
    iniciarBusca();
    iniciarFiltrosMobile();
    camposEmpresaProntos = iniciarCadastroEmpresa(); // cadastro e edição usam os mesmos campos
    iniciarEdicaoEmpresa();
    iniciarDesempenho();
    iniciarContagemLogin();
    iniciarPerfil();
    iniciarConta();
    iniciarAdmin();

    // 2.5 Cabeçalho: nome do usuário e "Sair" no lugar de "Entrar" / "Criar conta"
    renderizarCabecalho();
    mostrarAvisoPendente(); // ex.: "Sua conta foi reativada" depois do login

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
});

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
