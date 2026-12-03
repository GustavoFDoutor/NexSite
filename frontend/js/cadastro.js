// =========================================================
// Cadastro: troca entre o passo 1 (tipo de perfil) e o passo 2 (formulário)
// e máscara do CNPJ. O envio para a API fica no script.js.
// =========================================================
(function () {
    let tipoSelecionado = 'USUARIO';
    let rotuloSelecionado = 'Perfil de usuário';

    function selecionarOpcao(cartao) {
        document.querySelectorAll('.option-card').forEach(c => c.classList.remove('selected'));
        cartao.classList.add('selected');
        tipoSelecionado = cartao.dataset.tipo;
        rotuloSelecionado = cartao.dataset.rotulo;
    }

    function irParaPasso2() {
        document.querySelector('[data-step="1"]').classList.remove('active');
        document.querySelector('[data-step="2"]').classList.add('active');
        document.getElementById('dot1').classList.remove('active');
        document.getElementById('dot2').classList.add('active');

        const typeLabel = document.getElementById('typeLabel');
        typeLabel.textContent = rotuloSelecionado;   // texto exibido
        typeLabel.dataset.tipo = tipoSelecionado;    // valor enviado ao back-end

        const isEmpresa = tipoSelecionado === 'EMPRESA';
        document.getElementById('cnpjField').hidden = !isEmpresa;
        document.getElementById('empresaFields').hidden = !isEmpresa;
        document.getElementById('nomeLabel').textContent = isEmpresa ? 'Nome da empresa' : 'Nome completo';
        document.getElementById('nome').placeholder = isEmpresa ? 'Nome da sua empresa' : 'Nome e sobrenome';

        window.scrollTo(0, 0);
    }

    function irParaPasso1() {
        document.querySelector('[data-step="2"]').classList.remove('active');
        document.querySelector('[data-step="1"]').classList.add('active');
        document.getElementById('dot2').classList.remove('active');
        document.getElementById('dot1').classList.add('active');
    }

    document.querySelectorAll('.option-card').forEach(cartao => {
        cartao.addEventListener('click', () => selecionarOpcao(cartao));
    });
    document.getElementById('btnContinuar').addEventListener('click', irParaPasso2);
    document.getElementById('linkVoltar').addEventListener('click', irParaPasso1);
    document.getElementById('btnTrocarTipo').addEventListener('click', irParaPasso1);

    // O formulário nunca recarrega a página; quem envia os dados é o script.js.
    document.querySelector('[data-step="2"] form').addEventListener('submit', (e) => e.preventDefault());

    // Máscara de CNPJ: XX.XXX.XXX/XXXX-00
    // Desde jul/2026 o CNPJ pode ter letras nas 12 primeiras posições; os 2 últimos dígitos são sempre números.
    document.getElementById('cnpj').addEventListener('input', (e) => {
        const bruto = e.target.value.toUpperCase().replace(/[^0-9A-Z]/g, '').slice(0, 14);
        const base = bruto.slice(0, 12);                  // letras ou números
        const dv = bruto.slice(12).replace(/\D/g, '');    // dígitos verificadores: só números

        let v = base.slice(0, 2);
        if (base.length > 2)  v += '.' + base.slice(2, 5);
        if (base.length > 5)  v += '.' + base.slice(5, 8);
        if (base.length > 8)  v += '/' + base.slice(8, 12);
        if (dv)               v += '-' + dv;
        e.target.value = v;
    });
})();
