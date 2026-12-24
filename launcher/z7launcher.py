import json, os, shutil, sys, subprocess, threading, urllib.request, datetime, hashlib, logging
import tkinter as tk
from tkinter import colorchooser, filedialog, messagebox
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

def install(jar):
    if not (DOTMC / "launcher_profiles.json").exists():
        raise RuntimeError("Abre el launcher oficial de Minecraft una vez primero.")
    info = json.loads(get(f"https://meta.fabricmc.net/v2/versions/loader/{MC}/{LOADER}/profile/json"))
    vdir = DOTMC / "versions" / info["id"]; vdir.mkdir(parents=True, exist_ok=True)
    (vdir / f"{info['id']}.json").write_text(json.dumps(info))
    mods = GAME / "mods"; mods.mkdir(parents=True, exist_ok=True)
    verified(f"https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/{API}/fabric-api-{API}.jar", mods / "fabric-api.jar")
    shutil.copy(jar, mods / "z7client.jar")
    pf = DOTMC / "launcher_profiles.json"
    shutil.copy(pf, pf.with_suffix(".json.bak"))
    data = json.loads(pf.read_text())
    now = datetime.datetime.utcnow().isoformat() + "Z"
    data.setdefault("profiles", {})["z7client"] = {"name": "z7Client", "type": "custom", "created": now,
        "lastUsed": now, "lastVersionId": info["id"], "gameDir": str(GAME), "icon": "Redstone_Block"}
    pf.write_text(json.dumps(data, indent=2))

root = tk.Tk(); root.title("z7Client Launcher"); root.geometry("420x520")
status = tk.StringVar(value="Listo")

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

def play():
    local = HERE / "z7client.jar"
    jar = str(local) if local.exists() else filedialog.askopenfilename(title="Elige el .jar de z7Client", filetypes=[("JAR", "*.jar")])
    if not jar: return
    status.set("Instalando...")
    def work():
        try:
            install(jar)
            root.after(0, done)
        except Exception as e:
            logging.exception("Fallo la instalacion")
            root.after(0, lambda m=str(e): (status.set("Error"), messagebox.showerror("z7Client", m)))
    threading.Thread(target=work, daemon=True).start()

def done():
    status.set("Instalado: elige el perfil z7Client y pulsa Jugar")
    try:
        if sys.platform == "win32": os.startfile("minecraft://")
        elif sys.platform == "darwin": subprocess.Popen(["open", "-a", "Minecraft"])
        else: subprocess.Popen(["minecraft-launcher"])
    except Exception:
        status.set("Instalado: abre el launcher de Minecraft")

logo = tk.PhotoImage(file=str(HERE / "logo.png")).subsample(2)
tk.Label(root, image=logo).pack(pady=15)
tk.Label(root, text="z7Client", font=("Arial", 24, "bold")).pack()
tk.Button(root, text="INSTALAR Y JUGAR", font=("Arial", 14, "bold"), command=play).pack(pady=20, ipadx=30, ipady=8)
for name, key in (("Color principal", "accent"), ("Color de fondo", "bg"), ("Color del texto", "text")):
    tk.Button(root, text=name, width=22, command=lambda k=key: pick(k)).pack(pady=3)
tk.Label(root, textvariable=status, wraplength=380).pack(pady=15)
paint(); root.mainloop()
