// =====================================================================
// NexSite: segurança da conta (trocar e-mail e senha, inativar), usada em conta.html, editar-empresa.html e admin.html.
// Carregado depois de js/config.js e js/nucleo.js, que trazem as funções comuns (criar, getJson, sessão...).
// Tudo que vem da API entra na tela com textContent, nunca com innerHTML.
// =====================================================================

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
