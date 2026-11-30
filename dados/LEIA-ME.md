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
