"""Guarda as imagens recebidas: uma pasta por jogo, nome único e sem duplicatas."""
import hashlib
import io
import json
import re
import threading
import unicodedata
import uuid
from datetime import datetime, timezone
from pathlib import Path

from PIL import Image

import jogos

PASTA_UPLOADS = Path(__file__).parent / "uploads"
SEM_JOGO = "sem-jogo"
FORMATOS_JPEG = ("JPEG", "MPO")  # MPO = foto 3D do 3DS, que é um JPEG por dentro
_trava = threading.Lock()


def validar_imagem(dados):
    """Confere se `dados` é mesmo uma imagem JPEG ou PNG. Devolve 'JPEG' ou 'PNG'."""
    try:
        with Image.open(io.BytesIO(dados)) as imagem:
            formato = imagem.format
            imagem.verify()
    except Exception as erro:
        raise ValueError("O arquivo não é uma imagem válida.") from erro
    if formato in FORMATOS_JPEG:
        return "JPEG"
    if formato == "PNG":
        return "PNG"
    raise ValueError("Só são aceitas imagens JPEG ou PNG.")


def nome_de_pasta(titulo, codigo=None):
    """'Pokémon X' -> 'Pokemon-X'. Só letras, números, '-', '_' e '.', nunca '/' nem '..'.

    Sem título: 'jogo-<codigo>' se o console mandou um código, senão 'sem-jogo'.
    """
    limpo = unicodedata.normalize("NFKD", titulo or "").encode("ascii", "ignore").decode("ascii")
    limpo = re.sub(r"[^A-Za-z0-9._-]+", "-", limpo).strip("-._")[:60].strip("-._")
    if limpo:
        return limpo
    if codigo:
        return "jogo-" + re.sub(r"[^A-Za-z0-9]", "", codigo)[:10]
    return SEM_JOGO


def _arquivo_indice():
    return PASTA_UPLOADS / "indice.json"


def _carregar_indice():
    try:
        return json.loads(_arquivo_indice().read_text(encoding="utf-8"))
    except (OSError, ValueError):
        return {}


def _salvar_indice(indice):
    PASTA_UPLOADS.mkdir(parents=True, exist_ok=True)
    temporario = _arquivo_indice().with_suffix(".tmp")
    temporario.write_text(json.dumps(indice, ensure_ascii=False, indent=1), encoding="utf-8")
    temporario.replace(_arquivo_indice())


def guardar(dados, formato, nome_original, titulo_manual=None, user_agent=None):
    """Detecta o jogo, grava o EXIF e guarda a imagem em uploads/<jogo>/.

    A duplicata é detectada pelo SHA-256 da imagem ORIGINAL (antes de gravar o EXIF).
    Devolve um dicionário com 'duplicado', 'arquivo', 'pasta', 'titulo', 'console', 'codigo'.
    """
    sha = hashlib.sha256(dados).hexdigest()
    with _trava:
        indice = _carregar_indice()
        if sha in indice:
            return dict(indice[sha], duplicado=True)

        extensao = ".jpg" if formato == "JPEG" else ".png"
        pasta_tmp = PASTA_UPLOADS / ".tmp"
        pasta_tmp.mkdir(parents=True, exist_ok=True)
        temporario = pasta_tmp / (uuid.uuid4().hex + extensao)
        temporario.write_bytes(dados)
        try:
            info = jogos.detectar_jogo(nome_original, temporario)
            titulo = info["titulo"] or titulo_manual  # o jogo detectado manda; o texto digitado é só reserva
            codigo_util = None if info["codigo"] == jogos.CODIGO_3DS_IGNORADO else info["codigo"]
            pasta = nome_de_pasta(titulo, codigo_util)
            if formato == "JPEG":
                jogos.gravar_exif(temporario, info, nome_original, titulo_manual, user_agent)
            agora = datetime.now(timezone.utc)
            nome_final = "%s_%s%s" % (agora.strftime("%Y%m%d-%H%M%S"), sha[:8], extensao)
            (PASTA_UPLOADS / pasta).mkdir(parents=True, exist_ok=True)
            temporario.replace(PASTA_UPLOADS / pasta / nome_final)
        finally:
            temporario.unlink(missing_ok=True)

        registro = {
            "arquivo": pasta + "/" + nome_final,
            "pasta": pasta,
            "titulo": titulo,
            "console": info["console"],
            "codigo": info["codigo"],
            "enviado_em": agora.isoformat(timespec="seconds"),
        }
        indice[sha] = registro
        _salvar_indice(indice)
        return dict(registro, duplicado=False)
