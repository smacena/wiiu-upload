# dados/wiiu_titulos.json

Tabela "código de 5 caracteres -> [nome do jogo, região]" para descobrir o jogo
pelo nome do arquivo que o navegador do Wii U envia
(`WiiU_screenshot_TV_010ED.jpg` -> `010ED` -> MARIO KART 8).

- O código são os 5 caracteres entre o 1º e o 6º dígito da parte final do Title ID
  (Title ID `00050000-1010ED00` -> `010ED`).
- Só jogos (prefixo `00050000`); DLC (`0005000C`) e atualizações (`0005000E`) ficam de fora.
- Origem: título-base da base de dados do WiiUBrew
  (https://wiiubrew.org/wiki/Title_database), na forma convertida para JSON pelo
  projeto https://github.com/corbindavenport/imageshare (GPL-3.0).
  Uso pessoal, em repositório privado. Se o repositório for tornado público,
  conferir a licença dos dados antes.

# dados/3ds_titulos.json

Mesma ideia para o Nintendo 3DS: "código de 5 caracteres -> [nome, região]".

- **Diferença importante:** no 3DS o código **não vem no nome do arquivo** (as fotos
  se chamam `HNI_0048.JPG`). Ele vem **dentro da imagem**, no campo EXIF `Software`
  (por exemplo `00863`), junto com `Model = Nintendo 3DS`.
- O código usa a mesma regra do Wii U: caracteres 2 a 6 da parte final do Title ID
  (`0004000000086300` -> `00863`).
- Só o jogo-base (`00040000`). Quando a base de dados só tem a atualização
  (`0004000E`), usa o nome dela sem o sufixo "Update Ver. x.y" (33 casos, entre eles
  Animal Crossing: New Leaf).
- `00204` = câmera do 3DS (`Nintendo 3DS Camera`).
- `0008f` (menu HOME) **não entra na tabela de propósito**: casa com vários jogos e
  screenshots do menu; tratar como "sem jogo".
- Origem: 3dsdb de hax0kartik (https://github.com/hax0kartik/3dsdb), via o projeto
  corbindavenport/imageshare (GPL-3.0). Uso pessoal, repositório privado.
- Conferido com as 5 fotos reais de teste desse projeto: Animal Crossing New Leaf (2x),
  Smash Bros 3DS, Pokémon X e Super Mario 3D Land.
