// =====================================================================
// NexSite: campos da empresa (categoria, tipo, local, preço), iguais no cadastro (cadastro.html) e na edição (editar-empresa.html).
// Carregado depois de js/config.js e js/nucleo.js, que trazem as funções comuns (criar, getJson, sessão...).
// Tudo que vem da API entra na tela com textContent, nunca com innerHTML.
// =====================================================================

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
