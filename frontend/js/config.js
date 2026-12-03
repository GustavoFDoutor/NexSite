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
// Lembre de incluir o endereço do site em CORS_ORIGENS no back-end (veja o README).
// =====================================================================

window.NEXSITE_CONFIG = {
    apiUrl: ''
};
