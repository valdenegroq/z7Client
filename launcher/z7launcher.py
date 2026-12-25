import json, os, shutil, sys, subprocess, threading, urllib.request, datetime, hashlib, logging
import tkinter as tk
import webbrowser, keyring
from http.server import BaseHTTPRequestHandler, HTTPServer
from tkinter import colorchooser, filedialog, messagebox, simpledialog
import minecraft_launcher_lib as mll
from minecraft_launcher_lib import microsoft_account as ms
from pathlib import Path

MC, LOADER, API = "1.21.4", "0.16.10", "0.119.2+1.21.4"
HERE = Path(__file__).parent
BASE = Path(os.environ["APPDATA"]) if sys.platform == "win32" else (
    Path.home() / "Library/Application Support" if sys.platform == "darwin" else Path.home())
DOTMC = BASE / ("minecraft" if sys.platform == "darwin" else ".minecraft")
GAME = BASE / ".z7client"
THEME = GAME / "z7client.properties"

GAME.mkdir(parents=True, exist_ok=True)
logging.basicConfig(filename=GAME / "launcher.log", level=logging.INFO, format="%(asctime)s %(levelname)s %(message)s")

def verified(url, dest):
    """Descarga y compara con el SHA-256 publicado junto al archivo; sin hash valido no instala."""
    expected = get(url + ".sha256").decode().split()[0].lower()
    if dest.exists() and hashlib.sha256(dest.read_bytes()).hexdigest() == expected:
        logging.info("Ya instalado: %s", dest.name)
        return
    data = get(url)
    if hashlib.sha256(data).hexdigest() != expected:
        raise RuntimeError(f"El hash de {dest.name} no coincide")
    tmp = dest.with_suffix(".tmp"); tmp.write_bytes(data); tmp.replace(dest)
    logging.info("Descargado y verificado: %s", dest.name)

def read():
    if not THEME.exists(): return {"accent": "E11D2E", "bg": "0C0A0C", "text": "F5F5F5"}
    return dict(l.split("=", 1) for l in THEME.read_text().splitlines() if "=" in l and not l.startswith("#"))

def write(cfg):
    GAME.mkdir(parents=True, exist_ok=True)
    THEME.write_text("".join(f"{k}={v}\n" for k, v in cfg.items()))

def get(url, dest=None):
    req = urllib.request.Request(url, headers={"User-Agent": "z7Client"})
    data = urllib.request.urlopen(req, timeout=60).read()
    if dest: dest.write_bytes(data)
    return data

MCDIR = GAME / "mc"
REDIRECT = "http://localhost:8765/callback"
ID_FILE = GAME / "client_id.txt"
SERVICE = "z7Client"
session = {}

def client_id():
    for f in (ID_FILE, HERE / "client_id.txt"):
        if f.exists() and f.read_text().strip():
            return f.read_text().strip()

# El token se guarda en el Administrador de credenciales, partido porque Windows limita el tamano.
def save_token(token):
    forget_token()
    for i in range(0, len(token), 1000):
        keyring.set_password(SERVICE, f"refresh{i // 1000}", token[i:i + 1000])

def load_token():
    parts = []
    while (p := keyring.get_password(SERVICE, f"refresh{len(parts)}")):
        parts.append(p)
    return "".join(parts)

def forget_token():
    i = 0
    while keyring.get_password(SERVICE, f"refresh{i}"):
        keyring.delete_password(SERVICE, f"refresh{i}")
        i += 1

def browser_login(cid):
    """Login oficial de Microsoft en el navegador; la contrasena nunca pasa por este programa."""
    url, state, verifier = ms.get_secure_login_data(cid, REDIRECT)
    got = {}
    class Handler(BaseHTTPRequestHandler):
        def do_GET(self):
            if self.path.startswith("/callback"):
                got["url"] = "http://localhost:8765" + self.path
            self.send_response(200); self.end_headers()
            self.wfile.write(b"Listo. Vuelve a z7Client.")
        def log_message(self, *a): pass
    with HTTPServer(("localhost", 8765), Handler) as server:
        server.timeout = 1
        webbrowser.open(url)
        end = datetime.datetime.now() + datetime.timedelta(minutes=5)
        while "url" not in got and datetime.datetime.now() < end:
            server.handle_request()
    if "url" not in got:
        raise RuntimeError("No se completo el inicio de sesion")
    code = ms.parse_auth_code_url(got["url"], state)
    return ms.complete_login(cid, None, REDIRECT, code, verifier)

def install(jar):
    info = json.loads(get(f"https://meta.fabricmc.net/v2/versions/loader/{MC}/{LOADER}/profile/json"))
    vdir = MCDIR / "versions" / info["id"]; vdir.mkdir(parents=True, exist_ok=True)
    (vdir / f"{info['id']}.json").write_text(json.dumps(info))
    mll.install.install_minecraft_version(info["id"], str(MCDIR))  # juego, librerias y Java
    mods = GAME / "mods"; mods.mkdir(parents=True, exist_ok=True)
    verified(f"https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/{API}/fabric-api-{API}.jar", mods / "fabric-api.jar")
    shutil.copy(jar, mods / "z7client.jar")
    return info["id"]

root = tk.Tk(); root.title("z7Client Launcher"); root.geometry("420x600")
status = tk.StringVar(value="Inicia sesion para jugar")

def say(text):
    root.after(0, status.set, text)

def run(work):
    def safe():
        try:
            work()
        except mll.exceptions.AzureAppNotPermitted:
            say("Tu app de Azure aun no esta aprobada por Mojang")
        except Exception as e:
            # Sin traza: podria contener datos de la sesion
            logging.error("Error: %s", type(e).__name__)
            say(f"Error: {type(e).__name__}: {e}"[:200])
    threading.Thread(target=safe, daemon=True).start()

def logged(data):
    save_token(data["refresh_token"])
    session.update(username=data["name"], uuid=data["id"], token=data["access_token"])
    say(f"Sesion iniciada: {data['name']}")

def login():
    cid = client_id()
    if not cid:
        cid = simpledialog.askstring("z7Client", "Pega el Client ID de tu app de Azure:")
        if not cid: return
        GAME.mkdir(parents=True, exist_ok=True); ID_FILE.write_text(cid.strip())
        cid = cid.strip()
    status.set("Completa el inicio de sesion en el navegador...")
    run(lambda: logged(browser_login(cid)))

def restore():
    try:
        token, cid = load_token(), client_id()
    except keyring.errors.KeyringError:
        return
    if not token or not cid: return
    def work():
        try:
            logged(ms.complete_refresh(cid, None, REDIRECT, token))
        except mll.exceptions.InvalidRefreshToken:
            forget_token(); say("La sesion caduco, vuelve a iniciar sesion")
    run(work)

def logout():
    forget_token(); session.clear(); status.set("Sesion cerrada")

running = threading.Event()

def play():
    if not session:
        status.set("Primero inicia sesion"); return
    local = HERE / "z7client.jar"
    jar = str(local) if local.exists() else filedialog.askopenfilename(title="Elige el .jar de z7Client", filetypes=[("JAR", "*.jar")])
    if not jar or running.is_set(): return
    running.set()
    def work():
        try:
            say("Descargando e instalando (la primera vez tarda)...")
            version = install(jar)
            options = dict(session, gameDirectory=str(GAME), launcherName="z7Client")
            java = mll.runtime.get_executable_path("java-runtime-delta", str(MCDIR))
            if java: options["executablePath"] = java
            command = mll.command.get_minecraft_command(version, str(MCDIR), options)
            say("Jugando...")
            flags = getattr(subprocess, "CREATE_NO_WINDOW", 0)
            with open(GAME / "game.log", "w") as out:
                subprocess.run(command, cwd=GAME, stdout=out, stderr=subprocess.STDOUT, creationflags=flags)
            say("Juego cerrado")
        finally:
            running.clear()
    run(work)

def paint():
    c = read(); bg, ac, tx = ("#" + c.get(k, d) for k, d in (("bg", "0C0A0C"), ("accent", "E11D2E"), ("text", "F5F5F5")))
    root.config(bg=bg)
    for w in root.winfo_children():
        if isinstance(w, tk.Button): w.config(bg=ac, fg=tx, activebackground=tx, relief="flat")
        else: w.config(bg=bg)
        if isinstance(w, tk.Label): w.config(fg=tx)

def pick(key):
    color = colorchooser.askcolor()[1]
    if color:
        c = read(); c[key] = color[1:].upper(); write(c); paint()

logo = tk.PhotoImage(file=str(HERE / "logo.png")).subsample(2)
accent = "#" + read().get("accent", "E11D2E")
for x in range(logo.width()):
    for y in range(logo.height()):
        r, g, b = logo.get(x, y)
        if r > 150 and g < 90 and b < 90 and not logo.transparency_get(x, y):
            logo.put(accent, (x, y))
tk.Label(root, image=logo).pack(pady=15)
tk.Label(root, text="z7Client", font=("Arial", 24, "bold")).pack()
tk.Button(root, text="Iniciar sesion con Microsoft", command=login).pack(pady=(14, 0), ipadx=10, ipady=4)
tk.Button(root, text="Cerrar sesion", command=logout).pack(pady=4)
tk.Button(root, text="JUGAR", font=("Arial", 14, "bold"), command=play).pack(pady=10, ipadx=30, ipady=8)
for name, key in (("Color principal", "accent"), ("Color de fondo", "bg"), ("Color del texto", "text")):
    tk.Button(root, text=name, width=22, command=lambda k=key: pick(k)).pack(pady=3)
tk.Label(root, textvariable=status, wraplength=380).pack(pady=15)
paint()
root.after(300, restore)
root.mainloop()
