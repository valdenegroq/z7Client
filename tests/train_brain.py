"""Entrena la red del bot a imitar reglas de combate escritas a mano y exporta los pesos a Java."""
import numpy as np
rng = np.random.default_rng(7)
ACTIONS = ["ATTACK", "HEAL", "EAT", "XP", "RUN", "BUFF", "ANCHOR"]
# hp, durabilidad, distancia/16, hayCura, hayXp, hayManzana, hayAnchor, faltaBuff, vidaRival
def expert(x):
    hp, arm, d, heal, xp, apple, anchor, buff, thp = x
    d *= 16
    if hp < .55 and heal: return 1
    if hp < .55 and apple: return 2
    if hp < .3: return 4
    if arm < .25 and xp: return 3 if d > 4 else 4
    if buff and d > 4: return 5
    if anchor and 3 < d < 5 and hp > .65: return 6
    return 0
def sample(n):
    x = rng.random((n, 9))
    x[:, 3:8] = (x[:, 3:8] > .45)
    x[: n // 2, 2] *= .4
    return x, np.array([expert(r) for r in x])
X, Y = sample(60000)
w1 = rng.normal(0, .5, (9, 32)); b1 = np.zeros(32); w2 = rng.normal(0, .3, (32, 7)); b2 = np.zeros(7)
P = [w1, b1, w2, b2]; M = [0*p for p in P]; V = [0*p for p in P]
weight = (len(Y) / np.maximum(1, np.bincount(Y, minlength=7))) ** .35
for step in range(1, 6001):
    i = rng.integers(0, len(X), 256); x = X[i] * 2 - 1; y = Y[i]
    h = np.tanh(x @ w1 + b1); o = h @ w2 + b2
    p = np.exp(o - o.max(1, keepdims=True)); p /= p.sum(1, keepdims=True)
    p[np.arange(256), y] -= 1; p *= (weight[y] / weight[y].sum())[:, None]
    dh = (p @ w2.T) * (1 - h * h)
    G = [x.T @ dh, dh.sum(0), h.T @ p, p.sum(0)]
    for k in range(4):
        M[k] = .9*M[k] + .1*G[k]; V[k] = .999*V[k] + .001*G[k]**2
        P[k] -= (.01 if step < 4000 else .002) * (M[k]/(1-.9**step)) / (np.sqrt(V[k]/(1-.999**step)) + 1e-8)
tx, ty = sample(20000)
pred = (np.tanh((tx*2-1) @ w1 + b1) @ w2 + b2).argmax(1)
print("acierto frente a las reglas: %.1f%%" % (100*(pred == ty).mean()))
for a in range(7): print(" ", ACTIONS[a], "%.1f%%" % (100*(pred[ty == a] == a).mean()), int((ty == a).sum()))
def arr(a): return "{" + ",".join(f"{v:.5f}f" for v in a) + "}"
def mat(a): return "{\n        " + ",\n        ".join(arr(r) for r in a) + "}"
open("src/main/java/berny/client/Brain.java", "w").write(f"""package berny.client;

/** Red neuronal 9-32-7 generada por tests/train_brain.py. Corre en local, sin API. */
public final class Brain {{
    public enum Action {{ {", ".join(ACTIONS)} }}
    private static final float[][] W1 = {mat(w1.T)};
    private static final float[] B1 = {arr(b1)};
    private static final float[][] W2 = {mat(w2.T)};
    private static final float[] B2 = {arr(b2)};

    /** allowed[i] = false descarta acciones que el kit no permite. */
    public static Action decide(float[] in, boolean[] allowed, float[] learned) {{
        float[] h = new float[B1.length];
        for (int j = 0; j < h.length; j++) {{
            float s = B1[j];
            for (int i = 0; i < in.length; i++) s += W1[j][i] * (in[i] * 2 - 1);
            h[j] = (float) Math.tanh(s);
        }}
        int best = 0;
        float top = -Float.MAX_VALUE;
        for (int k = 0; k < B2.length; k++) {{
            float s = B2[k] + learned[k];
            for (int j = 0; j < h.length; j++) s += W2[k][j] * h[j];
            if (allowed[k] && s > top) {{ top = s; best = k; }}
        }}
        return Action.values()[best];
    }}
}}
""")
