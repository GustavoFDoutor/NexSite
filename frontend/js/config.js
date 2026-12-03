// =====================================================================
// Configuração do front do NexSite. É o único arquivo que muda ao publicar o site.
// Não coloque senha nem chave aqui: este arquivo é público, como o resto do front.
//
// apiUrl: endereço da API (o back-end), terminando em /api.
//   ''  (vazio) = automático: a API fica no mesmo computador que serve o site, na porta 8080.
//        Ex.: site em http://192.168.0.10:5500 → API em http://192.168.0.10:8080/api
//        (site aberto direto do disco, file:// → http://localhost:8080/api)
//   ou o endereço completo, ex.: 'https://api.nexsite.com.br/api'
//
// Aqui a escolha é feita pelo endereço em que o site está aberto:
//   - no PC de desenvolvimento ou na rede de casa (localhost, 127.x, 192.168.x, 10.x, 172.16–31.x, file://)
//     → automático, a API do próprio PC (os testes nunca vão para o banco de verdade);
//   - em qualquer outro endereço (o site publicado) → a API publicada no Render.
//
// Lembre de incluir o endereço do site em CORS_ORIGENS no back-end (veja o README).
// =====================================================================

(function () {
    const API_PUBLICADA = 'https://nexsite-api.onrender.com/api';

    const host = location.hostname;
    const noPcOuNaRede = location.protocol === 'file:'
        || host === 'localhost' || host.endsWith('.localhost') || host === '[::1]'
        || /^127\./.test(host) || /^10\./.test(host) || /^192\.168\./.test(host)
        || /^172\.(1[6-9]|2\d|3[01])\./.test(host);

    window.NEXSITE_CONFIG = {
        apiUrl: noPcOuNaRede ? '' : API_PUBLICADA,
        // Site publicado: mensagens de erro para o visitante (sem detalhes técnicos) e aviso de "servidor iniciando"
        publicado: !noPcOuNaRede
    };
})();
