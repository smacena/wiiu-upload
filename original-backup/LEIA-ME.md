# Backup do site original (Wii U Image Share / Posta-Imagens)

Fonte: https://web.archive.org/web/20200417033343/https://i.nintendo.net/wiiu/
(captura de 17/04/2020). Uso pessoal, só para estudo do projeto.

## Arquivos guardados
- index.raw.html      HTML bruto (o que vale; sem o que o Wayback injeta)
- index.wayback.html  HTML com as reescritas do Wayback (só referência)
- css/main.css, css/layout.css
- js/jquery.cookie.js (versão com o invólucro do Wayback; é o plugin v1.3 comum)
- js/main.js, js/layout.js
- img/: logo_US_en.png (título em inglês), btn_twitter_00, btn_facebook_00,
  btn_tumblr_00, btn_submit_00, btn_back_00, btn_logout_00, btn_link_00,
  check_00 (3 ícones de "ok" lado a lado), post_00 (ícone do Publicar), nintendo.png

## Ainda faltam (pedir ao Sandro)
- opcional: notice, contact

## Observações
- titlelist e notice NÃO foram arquivados pelo Wayback (a API não achou captura).
  O arquivo titlelist.html veio com 0 bytes; não adianta tentar de novo.
- layout.js redireciona para commonError?message_type=11 se a data atual estiver
  a mais de 180 dias de 17/04/2020: abrir o backup no navegador vai redirecionar.
  Ler só como texto.
- main.js usa o User-Agent apenas para detectar "3DS". Nenhum JS lê o jogo.
