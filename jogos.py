"""Descobre o jogo de uma imagem do Wii U ou do 3DS e grava os dados no EXIF.

- Wii U: o jogo vem no NOME do arquivo (WiiU_screenshot_TV_010ED.jpg).
- 3DS:   o jogo vem DENTRO da imagem, no EXIF "Software" (ex.: 00863).
As tabelas ficam em dados/*.json (ver dados/LEIA-ME.md).
"""
import json
import re
from datetime import datetime, timezone
from pathlib import Path

import piexif

DADOS = Path(__file__).parent / "dados"
TABELA_WIIU = json.loads((DADOS / "wiiu_titulos.json").read_text(encoding="utf-8"))
TABELA_3DS = json.loads((DADOS / "3ds_titulos.json").read_text(encoding="utf-8"))

# WiiU_screenshot_TV_010ED.jpg  ou  WiiU_screenshot_GamePad_010ED.jpg
PADRAO_WIIU = re.compile(r"^WiiU_screenshot_(TV|GamePad)_([0-9A-Fa-f]{5})\.", re.IGNORECASE)

# Código do 3DS que aparece em várias telas do menu HOME: tratar como "sem jogo".
CODIGO_3DS_IGNORADO = "0008f"


def _texto(valor):
    """Valor de tag EXIF (bytes) -> texto limpo."""
    if isinstance(valor, bytes):
        valor = valor.decode("utf-8", "replace")
    return str(valor).strip("\x00 ").strip()


def _ler_exif(caminho):
    """Lê o EXIF de um JPEG. Devolve dicionários vazios se não houver EXIF."""
    try:
        return piexif.load(str(caminho))
    except Exception:
        return {"0th": {}, "Exif": {}, "GPS": {}, "1st": {}, "thumbnail": None}


def detectar_jogo(nome_original, caminho):
    """Devolve um dicionário com console, codigo, titulo, regiao e tela.

    `nome_original` é o nome do arquivo COMO CHEGOU (antes de qualquer limpeza).
    `titulo` é None quando o jogo não foi reconhecido.
    """
    info = {"console": None, "codigo": None, "titulo": None, "regiao": None, "tela": None}

    achou = PADRAO_WIIU.match(nome_original or "")
    if achou:
        info["console"] = "Wii U"
        info["tela"] = achou.group(1)
        info["codigo"] = achou.group(2).upper()
        titulo = TABELA_WIIU.get(info["codigo"])
    else:
        zeroth = _ler_exif(caminho)["0th"]
        if _texto(zeroth.get(piexif.ImageIFD.Model, "")) != "Nintendo 3DS":
            return info  # nem Wii U nem 3DS: sem jogo
        info["console"] = "Nintendo 3DS"
        info["codigo"] = _texto(zeroth.get(piexif.ImageIFD.Software, "")).lower() or None
        titulo = None
        if info["codigo"] and info["codigo"] != CODIGO_3DS_IGNORADO:
            titulo = TABELA_3DS.get(info["codigo"])

    if titulo:
        info["titulo"], info["regiao"] = titulo[0], titulo[1]
    return info


def gravar_exif(caminho, info, nome_original, titulo_manual=None, user_agent=None):
    """Grava os dados no EXIF do JPEG, sem recomprimir a imagem.

    Não mexe no que a imagem já tem (no 3DS: Make, Model, Software, DateTime...).
    `titulo_manual` (o que o Sandro digitou no formulário) só vale se o jogo não foi reconhecido;
    o texto digitado sempre fica guardado no UserComment (campo `jogo_informado`).
    Devolve True se gravou, False se não era um JPEG.
    """
    caminho = str(caminho)
    if not caminho.lower().endswith((".jpg", ".jpeg")):
        return False
    exif = _ler_exif(caminho)
    zeroth, exif_ifd = exif["0th"], exif["Exif"]

    titulo = info.get("titulo") or titulo_manual
    if titulo:
        zeroth[piexif.ImageIFD.ImageDescription] = titulo.encode("utf-8")
        zeroth[piexif.ImageIFD.XPTitle] = titulo.encode("utf-16le")  # aceita japonês, etc.

    if info.get("console") == "Wii U":  # as screenshots do Wii U vêm sem EXIF nenhum
        zeroth.setdefault(piexif.ImageIFD.Make, b"Nintendo")
        zeroth.setdefault(piexif.ImageIFD.Model, b"Nintendo Wii U")

    # Dados do envio, em texto ASCII (acentos viram \uXXXX), no campo de comentário do EXIF
    comentario = {
        "console": info.get("console"),
        "codigo_jogo": info.get("codigo"),
        "regiao": info.get("regiao"),
        "tela": info.get("tela"),
        "arquivo_original": nome_original,
        "jogo_detectado": info.get("titulo"),
        "jogo_informado": titulo_manual,
        "enviado_em": datetime.now(timezone.utc).isoformat(timespec="seconds"),
        "user_agent": user_agent,
    }
    texto = json.dumps({k: v for k, v in comentario.items() if v}, ensure_ascii=True)
    exif_ifd[piexif.ExifIFD.UserComment] = b"ASCII\x00\x00\x00" + texto.encode("ascii")

    piexif.insert(piexif.dump(exif), caminho)  # só troca o bloco EXIF; os pixels não mudam
    return True
