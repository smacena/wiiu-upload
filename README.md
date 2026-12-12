# Wii U Upload — guia do projeto

Projeto de aprendizado: um servidor local (Mac e/ou Ubuntu) que recebe imagens
enviadas pelo **navegador do Wii U** (sem desbloqueio, sem homebrew), para montar
uma biblioteca pessoal de screenshots organizada por jogo.

> Atualizado em 29/11/2026. Este arquivo substitui o README antigo, que

> **Repositório privado.** `original-backup/` e `layout-estatico/img/` contêm
> imagens, CSS e JS do site da Nintendo, guardados só para estudo e uso pessoal.
> **Não tornar este repositório público.**
> descrevia o `wiiu_library.py` (descartado, ver seção 10).

---

## 1. Objetivo

Abrir uma página no navegador do Wii U ou do 3DS, escolher uma screenshot e enviá-la para o
computador, que guarda a imagem numa pasta por jogo.

**Divisão de trabalho (atualizada):** o Claude escreve todo o código; o Sandro roda o servidor e testa nos consoles (Wii U, 3DS) e nos dois computadores.

## 2. Restrições (não negociáveis)

- Wii U original, **sem desbloqueio**: nada de homebrew ou hacks.
- A página roda em **HTTP puro, sem HTTPS**.
- **Sem login**.
- A página precisa ter um botão de upload (`<input type="file">`). Pela
  experiência do Sandro com outros sites, é isso que faz o sistema do Wii U
  oferecer o envio de imagem. Isso ainda precisa ser confirmado na etapa 4.
- HTML simples: o navegador do Wii U é antigo (baseado em WebKit), então nada de
  JavaScript moderno (`fetch`, arrow functions, template literals, etc.) na página.

- O navegador do **3DS** é ainda mais limitado que o do Wii U: tela de 320 × 240 (baixo)
  e 400 × 240 (cima), sem JavaScript moderno, sem recursos CSS novos.

## 3. Decisões tomadas

| Assunto | Decisão |
|---|---|
| Máquinas | **MacBook (M1) e Ubuntu**, alternando por dia (ver seção 5). Galaxy/Termux/Syncthing foram descartados como parte do roteiro principal. |
| Linguagem do servidor | **Python com Flask** (a ideia inicial era Node, mas o Flask entrega o arquivo pronto em `request.files`, sem biblioteca extra). |
| Como aprender | O Claude escreve o código; o Sandro testa. |
| Editor | VS Code |
| Porta | **3000** nos dois sistemas |
| Consoles | **Wii U e Nintendo 3DS** (o Sandro tem os dois). O servidor os distingue pelo User-Agent. Wii U primeiro, 3DS em seguida, sobre o mesmo servidor. |
| IP | Sem reserva no roteador. O Sandro confere o IP da máquina em uso antes de acessar pelo Wii U (ver seção 4). |
| Etapa 9 (reconhecer o jogo pela imagem) | **Opcional**. Pode nem ser feita. |
| Receptor Android | Ideia futura: **app Android nativo** (ver seção 11). |

## 4. Avisos e possíveis bloqueios

1. **Firewall**
   - **macOS**: na primeira vez que o Python abrir uma porta, o Mac pergunta se
     aceita conexões de entrada. Clicar em **Permitir**.
   - **Ubuntu**: se o `ufw` estiver ativo, liberar a porta com
     `sudo ufw allow 3000/tcp`. Para ver se está ativo: `sudo ufw status`.
2. **Porta 5000 no macOS**: o AirPlay Receiver usa essa porta nas versões
   recentes. Por isso usamos **3000** (nos dois sistemas, para não haver diferença).
3. **Host `0.0.0.0`**: se o servidor escutar só em `localhost`/`127.0.0.1`, apenas
   a própria máquina enxerga. Para o Wii U, tem que ser `0.0.0.0`.
4. **Nunca usar `debug=True` junto com `0.0.0.0`**: o modo debug do Flask abre um
   console que executa código, e ficaria acessível a qualquer aparelho da rede.
5. **O IP muda de máquina para máquina** (e pode mudar com o tempo). Antes de
   acessar pelo Wii U, conferir o IP da máquina em uso:
   - Mac: `ipconfig getifaddr en0` (se não imprimir nada, tentar `en1`)
   - Ubuntu: `hostname -I`
   Só **uma** máquina sobe o servidor por vez.
6. **Mesma rede Wi-Fi**: o Wii U e o computador precisam estar no mesmo roteador,
   e não em rede de convidados.
7. **Segurança básica**: sem login, qualquer aparelho da rede local pode enviar
   arquivos. Por isso: aceitar só extensões de imagem, limitar o tamanho do upload
   e nunca confiar no nome do arquivo que chega (usar `secure_filename`).

## 5. Trabalho em dois sistemas (Mac e Ubuntu)

**Regra de trabalho:**

- No começo de cada sessão, o Sandro avisa em qual sistema está.
- Toda configuração feita num sistema entra como **pendência** no outro.
- Quando o Sandro avisar que trocou de sistema, o Claude começa pela lista de
  pendências e só depois segue com o projeto.

**Quadro de configurações** (✅ feito, ⏳ pendente):

| Configuração | Mac | Ubuntu |
|---|---|---|
| Python 3 e venv | ⏳ | ✅ (Python 3.10.12; precisou de `sudo apt install python3.10-venv`) |
| Flask instalado no `.venv` | ⏳ | ✅ (Flask 3.1.3) |
| Firewall liberando a porta 3000 | ⏳ | ⏳ |
| Repositório do projeto (`smacena/wiiu-upload`, privado) | ⏳ clonar | ✅ ligado à `main` |

**Diferenças entre os sistemas:**

- **Pasta `.venv`**: não dá para copiar de um sistema para o outro. Cada máquina
  cria a sua.
- **Dependências**: guardar a lista em `requirements.txt`; cada máquina roda
  `pip install -r requirements.txt`.
- **Sincronizar o código**: a sugestão é Git (por exemplo, um repositório privado
  no GitHub), com `.venv` e a pasta das imagens no `.gitignore`. **Decidido:** Git,
  repositório privado `smacena/wiiu-upload` (branch `main`).

## 6. Roteiro (checklist)

- [x] **Etapa 1** — Ambiente: Python, venv e Flask funcionando (Ubuntu feito; Mac pendente)
- [x] **Etapa 2** — Servidor "Hello World" acessível pelo IP, no navegador do computador (Ubuntu, porta 3000)
- [ ] **Etapa 3** — Mesma página aberta no navegador do Wii U e no do 3DS (anotar o User-Agent de cada um)
- [x] **Etapa 4** — Formulário com `<input type="file">` (confirmar que o Wii U abre o seletor de imagens)
- [x] **Etapa 5** — Rota que recebe o POST e salva a imagem numa pasta
- [x] **Etapa 5.1** — Investigação: o servidor grava em `logs/` (acessos.jsonl, envios.jsonl) o nome do arquivo original, cabeçalhos, User-Agent e campos do formulário. **Falta testar nos consoles.**
- [x] **Etapa 5.2 (3DS)** — Suporte ao Nintendo 3DS: ler o EXIF `Software` da foto (Pillow) e consultar `dados/3ds_titulos.json`; layout estreito (tela de 320 px)
- [x] **Etapa 5.3** — Gravar os dados no EXIF das imagens, Wii U e 3DS (ver seção 8, "Gravar no EXIF")
- [x] **Etapa 6** — Campo para marcar o jogo no mesmo formulário
- [x] **Etapa 7** — Pastas por jogo, nome de arquivo único, evitar duplicatas por hash
- [x] **Etapa 8** — Galeria para navegar nas imagens
- [ ] **Etapa 9 (opcional)** — Sugestão automática do jogo pela imagem (ver seção 9)

## 7. Etapa 1 — preparar o ambiente

Repetir em **cada sistema** em que for trabalhar.

Verificar o que já existe:

```bash
which python3
python3 --version
```

- `which <programa>` mostra o caminho do executável. Se não imprimir nada, o
  programa não está instalado.
- `--version` mostra a versão (precisa ser 3.9 ou mais recente).

**Só no Ubuntu**, se faltar o módulo de venv ou o pip:

```bash
sudo apt install python3 python3-venv python3-pip
```

Criar a pasta e o ambiente virtual:

```bash
mkdir -p ~/wiiu-upload
cd ~/wiiu-upload
python3 -m venv .venv
source .venv/bin/activate
pip install flask
```

- `mkdir -p` cria a pasta sem dar erro se ela já existir.
- `~` é o atalho para a pasta pessoal; `cd` entra na pasta.
- `-m venv` manda o Python rodar o módulo `venv`; `.venv` é o nome da pasta
  criada, com um Python e um pip só deste projeto. Isso evita o erro
  `externally-managed-environment` (macOS e Ubuntu recentes).
- `source .venv/bin/activate` ativa o ambiente (o terminal mostra `(.venv)` no
  começo da linha). **Repetir em todo terminal novo** antes de trabalhar.
- `pip install flask` instala o Flask só dentro do ambiente.

Conferir:

```bash
python -c "import flask; print(flask.__version__)"
```

Deve imprimir um número de versão. Depois, abrir a pasta `~/wiiu-upload` no
VS Code (File > Open Folder) e criar o arquivo `server.py`.

## 8. Próximas etapas — dicas (o código é do Sandro)

**Etapa 2 — Hello World.** Estrutura de partida, com lacunas para preencher:

```python
from flask import Flask

app = Flask(__name__)

# 1) crie uma rota para "/" que devolva um HTML simples
#    pesquise: @app.route

# 2) ao final do arquivo, rode o servidor:
#    app.run(host=..., port=...)   # host e porta, conforme seção 4
```

Rodar com `python server.py` (com o ambiente ativado) e testar **primeiro no
computador**, em `http://<IP-da-máquina>:3000` (e não em `localhost`, para
simular o que o Wii U vai ver).

**Etapa 3 — Wii U.** Abrir o navegador do console e digitar o endereço acima. Se
não abrir: conferir firewall, mesma rede Wi-Fi e se o servidor está em `0.0.0.0`.

**Etapa 4 — Formulário.** Termos para pesquisar: `<form method="post"
enctype="multipart/form-data">`, `<input type="file" name="imagem">` e
`<input type="submit">`. O `enctype` é obrigatório; sem ele, o arquivo não vai.
No primeiro teste, deixar o `<input type="file">` **visível e simples** (sem
escondê-lo atrás de um botão estilizado), para saber se o Wii U abre o seletor.

**Etapa 5 — Receber o arquivo.** No Flask a rota precisa aceitar `POST`
(`methods=["POST"]`), e o arquivo chega em `request.files`. Termos para
pesquisar: `request.files`, `secure_filename` (do `werkzeug.utils`),
`file.save()` e `app.config["MAX_CONTENT_LENGTH"]` (limite de tamanho).

**Pista forte (projeto de terceiros ImageShare): o nome do arquivo.** O
projeto https://github.com/corbindavenport/imageshare (GPL-3.0; **não copiamos o
código dele**) detecta o jogo do Wii U assim: o seletor de arquivo do sistema
entrega a screenshot com o nome `WiiU_screenshot_TV_<5 caracteres>.jpg` (ou
`..._GamePad_...` para a tela do GamePad), e esses 5 caracteres são parte do Title
ID do jogo. Conferido nas 3 screenshots reais do repositório deles (1280x720, JPEG,
sem EXIF): `010ED` = MARIO KART 8, `01436` = Zelda Wind Waker HD, `019E6` = Zelda
Twilight Princess HD. Isso também explica o site original: o formulário não tinha
campo de jogo porque o servidor lia o nome do arquivo. **Ainda não confirmado no
nosso Wii U**: o log da Etapa 5 deve gravar o nome do arquivo **antes** de qualquer
`secure_filename`. As imagens não trazem o jogo no EXIF (só JFIF), então o item 3
fica em segundo plano. Tabela pronta em `dados/wiiu_titulos.json` (2875 jogos).

**3DS (mesmo projeto de terceiros):** lá o jogo vem **dentro da imagem**, no EXIF
`Software` (ex.: `00863`) com `Model = Nintendo 3DS`; o nome do arquivo (`HNI_0048.JPG`)
não ajuda. Mesma regra de código do Wii U. Conferido nas 5 fotos de teste.
Tabela em `dados/3ds_titulos.json` (4240 jogos). Detalhes em `dados/LEIA-ME.md`.

**Pista do site original, NÃO verificada** (backup de 17/04/2020 em
`original-backup/`; material achado na internet, pode estar errado ou incompleto
e **não é base do nosso formulário**):
o formulário do original (`action="postImage"`, `method="post"`,
`enctype="multipart/form-data"`) tem **só três campos**: `hidden_key` (hidden,
um token), `image` (arquivo, **sem** `accept`) e `message` (texto, até 80
caracteres). **Não existe campo de jogo**, e mesmo assim a página diz "uma
etiqueta do software pode ser adicionada automaticamente". Logo, o servidor
descobria o jogo por algo que chegava **junto da requisição**: cabeçalhos ou
cookies (o `jquery.cookie.js` está na página) ou o próprio arquivo da imagem.
Isso sobe a prioridade dos itens 1, 3, 6 e 7 abaixo; o JPEG enviado pelo seletor
do sistema é a pista mais provável. Hipótese a testar no Wii U: só o log do
nosso próprio servidor confirma.
O `main.js` e o `layout.js` do original foram lidos: o JS da página só cuida de
cookies de login e do botão de envio, e **não lê nenhuma informação de jogo**
(só olha o User-Agent para detectar "3DS"). A `titlelist` não foi arquivada
pelo Wayback e não é recuperável.

**Etapa 5.1 — Investigação: o que o Wii U manda?** Descobrir se o navegador
envia algo além da imagem (por exemplo, o jogo em execução). Do mais simples ao
mais complexo; parar assim que algo útil aparecer:

1. **Cabeçalhos HTTP**: gravar `request.headers` num arquivo de log. Inclui o
   `User-Agent` (identifica o console e a versão), idioma, cookies e qualquer
   cabeçalho incomum.
2. **Formulário, arquivos e URL**: gravar também `request.form`, `request.files`
   e `request.args` no mesmo log.
3. **Metadados da imagem**: rodar `exiftool` numa screenshot enviada. (Mac:
   `brew install exiftool`; Ubuntu: `sudo apt install libimage-exiftool-perl`.)
   O texto original assumia que o jogo não vinha gravado na imagem; isso é uma
   suposição a conferir.
4. **JavaScript de teste**: uma página que liste as propriedades de `navigator`
   e `window` (o navegador pode expor objetos próprios do Wii U). JS antigo
   apenas: `var`, `for`, concatenação com `+`.
5. **Captura de pacotes**: `tcpdump` ou Wireshark no computador, filtrando pelo
   IP do Wii U. Como o tráfego é HTTP puro, dá para ler tudo. Só vale a pena se
   os passos 1 a 4 não mostrarem nada.

**Frentes extras da investigação** (objetivo: explorar o máximo possível, sem
desbloquear o console):

6. **Nome original do arquivo (PRIORIDADE MÁXIMA)**: gravar `file.filename` *antes* de passar por
   `secure_filename`, mais o `Content-Type` e os cabeçalhos da parte multipart.
   O sistema pode nomear as screenshots com data, hora ou um código do jogo.
7. **Estrutura da imagem**, além do EXIF: comentários de JPEG, blocos de PNG,
   resolução (TV e GamePad têm tamanhos diferentes), tamanho em bytes. Ferramentas:
   `exiftool`, `file`, `identify` (ImageMagick), `strings` e `xxd` (cabeçalho em hexa).
8. **Teste A/B** (o método mais importante): enviar screenshots de 2 ou 3 jogos
   diferentes, com o mesmo procedimento, e comparar os logs e os metadados. O que
   mudar entre os jogos é a pista; o que for igual em todos não ajuda.
9. **Contexto de abertura do navegador**: comparar o envio com o navegador aberto
   pelo menu HOME (jogo suspenso) e, se algum jogo permitir, aberto de dentro do jogo.
   Ver se o `User-Agent`, o `Referer` ou outros cabeçalhos mudam.
10. **Objetos do navegador no JS de teste**: além de `navigator` e `window`, listar
    `window.wiiu` (se existir), `document.cookie`, `document.referrer`, `screen`,
    `localStorage` e `window.name`.
11. **Tráfego do próprio Wii U** (observação passiva): o log de DNS do roteador
    (ou um Pi-hole) e o `tcpdump` mostram *com quais servidores* o console fala
    ao tirar ou enviar uma screenshot. O conteúdo é HTTPS e fica ilegível, mas os
    nomes dos servidores podem dar pistas.

**Experimentos incertos** (podem não funcionar; vale tentar mesmo assim, desde
que não exijam desbloquear o console):

12. **Proxy no computador** (`mitmproxy`, ou `tinyproxy`/`squid` só para log):
    nas configurações de internet do Wii U, apontar o proxy manual para o IP do
    computador. Três resultados possíveis, do melhor ao pior: (a) o navegador
    passa pelo proxy e dá para ver os domínios acessados (`CONNECT`); (b) além
    disso, o Wii U aceita o certificado do proxy e o HTTPS fica legível (improvável,
    porque não dá para instalar certificado sem hack); (c) o Wii U ignora o proxy
    ou dá erro de certificado. Anotar qual deles aconteceu, inclusive o erro.
13. **HTTPS com certificado autoassinado no nosso servidor**: ver se o navegador
    do Wii U mostra um aviso com opção de continuar. Se mostrar, o proxy do item 12
    poderia funcionar para o tráfego **do navegador** (o aviso seria aceito na mão),
    mas não para o tráfego do sistema. Isso é só experimento; a página final
    continua em HTTP.
14. **Variar o seletor de arquivo**: testar `accept="image/*"`, `accept="image/jpeg"`,
    e sem `accept`. O sistema pode oferecer fontes diferentes
    (screenshots do console, cartão SD) conforme o que a página pede. Anotar o
    que o seletor lista: nomes, pastas e datas dos arquivos já podem dar pistas.
15. **Requisição crua**: capturar os bytes exatos de um upload (por exemplo com
    `nc -l 3000 > bruto.txt` ou o `tcpdump`), não só o que o Flask interpreta. Mostra
    a ordem e a grafia dos cabeçalhos, o separador do multipart e campos extras.
16. **Cookies e armazenamento**: fazer o servidor mandar um cookie e ver se o
    Wii U o devolve; testar se `localStorage` persiste entre sessões do navegador.
17. **Variar o tipo de página**: com `<meta>` diferentes, URLs com `?teste=1`,
    `<a>` com esquemas como `wiiu://` (só para ver se há reação). Provavelmente
    nada acontece, mas custa pouco.

**Plano B, só se todos os testes acima falharem** (não descobre o jogo "de
verdade"; a marcação é feita na mão):

- **Jogo lembrado**: a página guarda o último jogo escolhido (cookie ou
  `localStorage`) e já o deixa selecionado. Como o Wii U só envia **uma imagem por
  vez** e você joga um jogo por vez, na maior parte dos envios basta escolher a
  imagem e apertar "Enviar".
- **Voltar direto ao formulário**: depois de cada envio, a página mostra "enviado"
  e um link para enviar outra imagem, já com o mesmo jogo selecionado. Isso
  reduz o trabalho de mandar várias imagens, uma de cada vez.
- **Marcar depois na galeria**: as imagens ficam numa pasta "sem jogo" e o Sandro
  marca o jogo de cada uma na mão, na galeria (Etapa 8).

Descartado por desnecessário: agrupar as imagens por horário.

**Limite:** o canal interno entre o sistema do Wii U e o navegador fica dentro
do console e não é acessível sem hack, o que o projeto exclui. O que é possível
ver é o que o navegador envia ao nosso servidor, o que passa pela rede e o que
os experimentos acima conseguirem. É possível que seja só a imagem; nesse caso,
as ideias que contornam o problema, e depois a Etapa 9 (opcional), são a saída.

**Como registrar:** manter um arquivo `investigacao.md` com uma linha por teste
(jogo, sistema usado, o que o log mostrou), para comparar depois.

**Gravar no EXIF (mudança planejada, vale para Wii U e 3DS).** Os dados descobertos
no envio ficam gravados dentro do próprio JPEG. Desenho já testado em rascunho nas
8 imagens reais de teste (3 do Wii U, 5 do 3DS); **o código não está no projeto**:
- Biblioteca: `piexif` (pip, funciona no Mac e no Ubuntu). Troca só o bloco EXIF; os
  pixels ficam idênticos (conferido por hash), sem recomprimir.
- O que gravar: `ImageDescription` e `XPTitle` (aceita japonês) com o nome do jogo;
  `UserComment` com um JSON em ASCII (console, código do jogo, região, tela, nome
  original do arquivo, jogo detectado, jogo digitado, data do envio, User-Agent).
- Wii U: as imagens vêm sem EXIF, então também gravar `Make = Nintendo` e
  `Model = Nintendo Wii U`. 3DS: já têm Make, Model, Software (código do jogo) e a
  miniatura; **não sobrescrever**, só acrescentar. No teste, o único que mudou além do
  que acrescentamos foram os ponteiros internos de posição, o que é normal.
- O jogo detectado vale mais que o texto digitado no formulário; o texto só é usado quando o jogo não é
  reconhecido (e fica sempre no `UserComment`, campo `jogo_informado`). A galeria (Etapa 8) deve regravar o
  EXIF quando ele corrigir o jogo.
- Só JPEG por enquanto (PNG e outros ficam sem alteração). Alternativa mais completa:
  `exiftool` (instalar com apt ou brew), que também grava XMP, mas é um programa extra.

**Etapas 6 a 8.** Quando chegarmos lá, o Claude detalha. Ideias já conhecidas:
`<select>` ou campo de texto para o jogo, hash SHA-256 do arquivo para detectar
duplicatas, e uma página que lista as imagens por pasta.

## 9. Etapa 9 (opcional) — identificar o jogo pela imagem

**Esta etapa é opcional e pode nunca ser feita.** Antes dela, vale ver o que a
Etapa 5.1 revela: se o Wii U mandar o jogo de algum jeito, não há motivo para
adivinhar pela imagem.

**Não resolve:** hash perceptual (pHash/dHash). Ele só diz se duas imagens são
*parecidas*, então serve para achar duplicatas, mas duas telas diferentes do
mesmo jogo têm hashes muito distintos.

**Caminhos que funcionam:**

1. **Embeddings + vizinhos mais próximos (kNN).** Cada imagem vira uma lista de
   números (por exemplo com o modelo CLIP, via `open_clip`), e imagens de aparência
   parecida ficam próximas. Uma imagem nova é comparada com as já marcadas, e o
   jogo mais comum entre os vizinhos vira a sugestão.
2. **Olhar só para o HUD.** A interface (barra de vida, minimapa) muda pouco e é
   típica de cada jogo; recortar essa região melhora a comparação.
3. **OCR** (`pytesseract`, `easyocr`) para ler textos fixos da tela. Serve como
   complemento.

Funcionamento desejado: o sistema **sugere** o jogo e o Sandro confirma com um
clique; cada correção vira um novo exemplo.

**Avisos:** precisa de acervo já marcado; os modelos são pesados (centenas de MB)
e rodam bem no M1. Em celular seriam pesados demais: se um dia houver receptor
Android, o reconhecimento rodaria depois, no computador.

## 10. O que foi descartado

- **`wiiu_library.py`** (primeira versão, escrita pronta pelo Claude): script de
  terminal com `add`, `list`, `search` e `gallery`, que organizava imagens já
  existentes numa pasta. Não fazia upload pelo navegador do Wii U, que é o
  centro do projeto. Algumas ideias dele voltam mais tarde (pastas por jogo,
  dedupe por hash, galeria), mas escritas pelo Sandro.
- **Node.js/Express**: trocado por Flask (ver seção 3).
- **Galaxy/Termux e Syncthing**: fora do roteiro principal.
- **Reserva de IP no roteador**: não será feita; o IP é conferido na máquina.

## 11. Ideias futuras

- **App Android nativo** como receptor das imagens do Wii U (preferido ao
  Termux). Um servidor HTTP embutido (NanoHTTPD ou Ktor, em Kotlin), com botão
  de ligar/desligar e o IP na tela. Pontos de atenção: *foreground service*
  (o Android mata apps em segundo plano), otimização de bateria, gravação em
  pastas por jogo (armazenamento restrito) e IP do celular que muda mais.
  Só começar depois das Etapas 1 a 8 funcionando no computador.

## 12. Protótipo visual — pendências (para depois)

O Sandro fez um protótipo (`index.html`, `style.css`, `script.js`) imitando o
Post-Screen original. **Não é para consertar agora.** Pendências:

- **Layout/CSS**: prefixos `-webkit-` (flex, gradientes, sticky, filter), trocar
  `gap` por `margin`, tirar a rolagem interna da `div` de 480px.
- **Layout refeito pelo Claude: FEITO** (pasta `wiiu-ui/`: `index.html`, `enviar.html`,
  `publicado.html`, `style.css`, `img/`; prévias em `wiiu-ui/previa/`). Falta
  testar no Wii U de verdade. O botão "Enviar" ainda aponta para `/enviar`, que
  só existe na Etapa 5. Decisão original do Sandro:
- **Refazer o layout (decisão do Sandro)**: o Claude pode criar um layout novo,
  sem seguir o protótipo, desde que fique igual às imagens de referência do
  Post-Screen original e use a resolução exata do GamePad, **854 × 480 px**. Para
  isso o Sandro precisa enviar as capturas de referência (só o logo foi enviado
  até agora). A página nova deve ser feita já para o WebKit antigo: sem `flex`,
  `gap` nem JS moderno, e com a página rolando normalmente (sem `div` de 480px
  com rolagem interna). Fica para depois das Etapas 1 a 5.
- **Logo do cabeçalho** (à esquerda do título "Posta-Imagens Wii U"): o Sandro tem a imagem original (dois quadrados laranja
  sobrepostos com uma seta para cima e para a direita). Usá-la como `<img>` em
  `static/`, no lugar do SVG desenhado à mão. Conferir se o fundo é transparente;
  se for branco, aparece uma caixa branca sobre o fundo cinza `#f4f4f4`.
- **SVGs**: revisar os ícones (logo do cabeçalho, ícone do botão Publicar, logo
  Nintendo) e os emojis (podem aparecer como quadrado no Wii U).
- **JS**: trocar template literals e `const` por concatenação e `var`.
- **Envio real**: `<form enctype="multipart/form-data">`, `name` no input de
  arquivo e botão submit; evitar esconder o `<input type="file">` no primeiro teste.
- **Login**: a tela "Entrar no Twitter/Facebook/Tumblr" contradiz a regra "sem
  login"; pode virar a tela de escolher o jogo (Etapa 6).
- **3DS (layout)**: o layout atual é fixo em 854 × 480 (Wii U). A tela do 3DS é de
  320 × 240 (baixo) e 400 × 240 (cima), então precisa de uma versão fluida ou
  estreita, escolhida pelo User-Agent (`Nintendo 3DS`). Fica para a Etapa 5.2.
- **Texto**: escolher entre português do Brasil e de Portugal ("ecrã" vs. "tela").
- **`<label>`** de "Selecione uma imagem" sem `for`.
- No Flask, `style.css` e `script.js` vão para a pasta `static/`.

## 13. Estado atual

- **Código das Etapas 4–8 escrito e testado sem console** (`python testes.py`, com imagens sintéticas e as
  amostras do ImageShare). Arquivos: `server.py` (rotas `/`, `/enviar`, `/publicado`, `/jogos`, `/galeria`,
  `/arquivo/...`), `jogos.py` (detecta o jogo e grava o EXIF), `armazenamento.py` (pasta por jogo, SHA-256
  contra duplicatas, `uploads/indice.json`), `layout-estatico/3ds.css` (tela de 320 px do 3DS).
- **Falta validar em hardware real:** que o Wii U manda `WiiU_screenshot_(TV|GamePad)_XXXXX.jpg` e que o 3DS
  manda o EXIF com `Software` = código do jogo. Se não mandarem, o log (`logs/envios.jsonl`) mostra o que veio;
  o campo "Nome do jogo" do formulário só vale quando o jogo não é reconhecido.
- Teste dos consoles: rodar `python server.py`, abrir `http://<IP-do-computador>:3000` no Wii U e no 3DS,
  enviar uma screenshot de cada e conferir `uploads/` e `logs/`.

### Histórico anterior

- Sistema em uso agora: **Ubuntu**.
- Etapa 1 concluída no Ubuntu (projeto em `~/VS_Projects/wiiu-upload`, Flask 3.1.3).
  O Mac fica como pendência (seção 5). Etapa 2 concluída no Ubuntu: `server.py`
  serve o `layout-estatico/` na porta 3000 e imprime o User-Agent de cada acesso.
  Próximo passo: Etapa 3 (abrir no navegador do Wii U e anotar o User-Agent).
- O VS Code já foi baixado.
- Próxima sessão: **sexta-feira, no MacBook** (roteiro na seção 14).

## 13b. App Android (pasta `android/`)

O celular faz o papel do computador: o app liga um servidor na porta 3000 (NanoHTTPD) com as mesmas páginas
(`layout-estatico/`) e as mesmas tabelas (`dados/`), detecta o jogo, grava o EXIF e salva em
`Fotos > WiiU-Upload > <jogo>`. Android 10 ou mais novo. Compila sozinho no GitHub (aba Actions, artefato
`WiiU-Upload-apk`) ou local: `cd android && ./gradlew assembleDebug`.
Para instalar o APK: permitir "instalar apps desconhecidos" no celular. Logs: abrir `http://<IP>:3000/log`.
**Ainda não testado em aparelho real.**

## 14. Retomada na sexta-feira (MacBook)

**Antes de sentar:** avisar ao Claude "estou no Mac". Ele começa por esta seção.

**Passo 1 — conferir o que o Mac tem:**

```bash
python3 --version
git --version
```

Se o macOS abrir uma janela pedindo as "Command Line Developer Tools", aceitar (instala
Python e Git da Apple). O Python do Mac costuma ser o **3.9**: serve, porque o
`requirements.txt` agora é solto (`Flask>=3.1,<4`) e o `pip` escolhe as versões que
cabem no Python da máquina. (Com versões fixas, o `click 8.5.1` exige Python 3.10 e
o `pip install` falhava.)

**Passo 2 — baixar o projeto** (repositório privado: usuário `smacena`, senha = token
de acesso do GitHub; o Mac guarda no Chaveiro, então só pede uma vez). O `-b main` é
necessário enquanto a branch padrão do GitHub não for trocada de `layout` para `main`:

```bash
cd ~/VS_Projects 2>/dev/null || mkdir -p ~/VS_Projects && cd ~/VS_Projects
git clone -b main https://github.com/smacena/wiiu-upload.git
cd wiiu-upload
```

**Passo 3 — ambiente virtual (cada máquina cria o seu `.venv`):**

```bash
python3 -m venv .venv
source .venv/bin/activate
pip install -r requirements.txt
pip show flask
```

Esperado: `Version: 3.1.x`. O terminal mostra `(.venv)` no começo da linha.

**Passo 4 — rodar o servidor e achar o IP do Mac:**

```bash
python server.py
```

Na primeira vez, o macOS pergunta se o Python pode aceitar conexões de entrada:
clicar em **Permitir**. Em outro terminal, o IP:

```bash
ipconfig getifaddr en0
```

(Se não imprimir nada, tentar `en1`.) Porta 3000 (a 5000 é do AirPlay no Mac).
Se a porta 3000 estiver ocupada por outro programa: `lsof -i :3000`.

**Passo 5 — a Etapa 3, a que ficou pendente:**

1. Abrir `http://<IP>:3000` no navegador do próprio Mac.
2. Abrir o mesmo endereço no navegador do **Wii U** e no do **3DS**.
3. Trazer ao Claude as duas linhas `User-Agent:` que o terminal imprimir e como a
   página apareceu em cada console.

**No fim da sessão:** `git add .`, `git commit -m "..."`, `git push`. No Ubuntu, o
primeiro comando passa a ser `git pull`.

**Pendências que não dependem do Mac:**
- GitHub > Settings > General > Default branch > trocar `layout` por `main`.
- No Ubuntu, rodar `git pull` para trazer `dados/`, o README e este roteiro.
- Atualizar o quadro da seção 5 (Mac: Python, Flask, firewall, repositório).

