// =====================================================================
// NexSite: painel de desempenho da empresa (desempenho.html).
// Carregado depois de js/config.js e js/nucleo.js, que trazem as funções comuns (criar, getJson, sessão...).
// Tudo que vem da API entra na tela com textContent, nunca com innerHTML.
// =====================================================================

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

        // Cliques por visita (CR-04): média de cliques em contatos para cada visita.
        // Não é porcentagem: cada endereço de internet conta uma visita por dia e até um clique por dia em cada
        // contato (site, WhatsApp e ligar), como o MetricaService faz (CR-18). Por isso a média pode chegar a 3
        // e passar de 1 (antes aparecia, por exemplo, "300%", que parecia erro).
        const ctr = document.getElementById('desCtr');
        if (a.visitas > 0) {
            const media = (a.cliques / a.visitas).toLocaleString('pt-BR', { maximumFractionDigits: 1 });
            ctr.replaceChildren('Cliques por visita: ', criar('b', null, media),
                ` (${numero.format(a.cliques)} ${a.cliques === 1 ? 'clique' : 'cliques'} em contatos e ${numero.format(a.visitas)} ${a.visitas === 1 ? 'visita' : 'visitas'} no período).`);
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
