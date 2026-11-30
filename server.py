from flask import Flask, request

# Serve a pasta layout-estatico/ direto na raiz do site (/style.css, /img/..., /enviar.html)
app = Flask(__name__, static_folder="layout-estatico", static_url_path="")


@app.before_request
def registrar():
    # Etapa 5.1 adiantada: mostra no terminal quem acessou e o que o navegador mandou
    print(request.remote_addr, request.method, request.path, flush=True)
    print("  User-Agent:", request.headers.get("User-Agent"), flush=True)


@app.route("/")
def inicio():
    return app.send_static_file("index.html")


if __name__ == "__main__":
    # 0.0.0.0 = aceita conexões de outros aparelhos (o Wii U). Nunca usar debug=True aqui.
    app.run(host="0.0.0.0", port=3000)
