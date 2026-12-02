from datetime import datetime
from pathlib import Path
from collections import deque
import json
from threading import Lock
from uuid import uuid4
import joblib
import numpy as np
import pandas as pd
from fastapi import FastAPI, HTTPException
from fastapi.responses import FileResponse, HTMLResponse
from pydantic import BaseModel
from telemetria import Ventana, router as router_telemetria
from entrenar_comportamiento import COLUMNAS, COLUMNAS_PERFIL, entrenar, medir, particiones
from simular import simular

app = FastAPI(title="API El Verdugo Ciego", version="2.0")
app.include_router(router_telemetria)

DIRECTORIO = Path(__file__).resolve().parent
modelo = joblib.load(DIRECTORIO / "modelo_verdugo.joblib")
RUTA_COMPORTAMIENTO = DIRECTORIO / "modelo_comportamiento.joblib"
RUTA_METRICAS = DIRECTORIO / "metrics.json"
VERSIONES = DIRECTORIO / "versiones_ia"
ACTIVA = VERSIONES / "activa.json"
reentrenamiento = Lock()


def cargar_version_activa():
    if ACTIVA.exists():
        datos = json.loads(ACTIVA.read_text(encoding="utf-8"))
        return joblib.load(VERSIONES / (datos["version"] + ".joblib"))
    if RUTA_COMPORTAMIENTO.exists():
        return {
            "paquete": joblib.load(RUTA_COMPORTAMIENTO),
            "metricas": json.loads(RUTA_METRICAS.read_text(encoding="utf-8")) if RUTA_METRICAS.exists() else {},
        }
    return {"paquete": None, "metricas": {}}


estado_comportamiento = cargar_version_activa()
predicciones = deque(maxlen=60)
decisiones = deque(maxlen=60)

COLUMNAS_ENTRADA = [
    "sangre",
    "codicia",
    "cobardia",
    "es_noche",
    "en_cueva",
    "reincidencias",
    "obstruccion",
]

SENTENCIAS = {
    0: "SIN_JUICIO",
    1: "MARCA_DEL_CARNICERO",
    2: "JUICIO_DE_SANGRE",
    3: "SENTENCIA_DE_SANGRE",
    4: "PEAJE",
    5: "JUICIO_DE_CODICIA",
    6: "EMBARGO",
    7: "SUSTO",
    8: "JUICIO_DE_VALOR",
    9: "DUELO",
    10: "EJECUCION",
}

ultimo_estado = {
    "entradas": [0] * 7,
    "clase_id": -1,
    "sentencia": "Esperando consulta",
    "confianza": 0.0,
    "probabilidades": [0.0] * 11,
    "timestamp": "—",
    "pulso_id": 0,
    "origen": "Esperando acción",
}

historial = []


class EstadoJugador(BaseModel):
    sangre: int
    codicia: int
    cobardia: int
    es_noche: int
    en_cueva: int
    reincidencias: int
    obstruccion: int
    origen: str = "Juicio"


@app.post("/juzgar")
def juzgar(datos: EstadoJugador):
    entrada = pd.DataFrame([datos.model_dump()])[COLUMNAS_ENTRADA]
    clase = int(modelo.predict(entrada)[0])
    probabilidades = modelo.predict_proba(entrada)[0]
    confianza = round(float(probabilidades[clase]), 4)
    hora = datetime.now().strftime("%H:%M:%S")

    ultimo_estado["entradas"] = [
        datos.sangre, datos.codicia, datos.cobardia,
        datos.es_noche, datos.en_cueva, datos.reincidencias, datos.obstruccion
    ]
    ultimo_estado["clase_id"] = clase
    ultimo_estado["sentencia"] = SENTENCIAS[clase]
    ultimo_estado["confianza"] = confianza
    ultimo_estado["probabilidades"] = [round(float(p), 4) for p in probabilidades]
    ultimo_estado["timestamp"] = hora
    ultimo_estado["origen"] = datos.origen
    ultimo_estado["pulso_id"] += 1

    historial.insert(0, {
        "hora": hora,
        "sentencia": SENTENCIAS[clase],
        "confianza": round(confianza * 100, 1),
        "resumen": f"S:{datos.sangre} C:{datos.codicia} Cb:{datos.cobardia} | N:{datos.es_noche} Cv:{datos.en_cueva} R:{datos.reincidencias} Ob:{datos.obstruccion}",
        "origen": datos.origen,
    })
    del historial[6:]

    return {
        "clase_id": clase,
        "sentencia": SENTENCIAS[clase],
        "confianza": confianza,
        "probabilidades": probabilidades.tolist(),
    }


class ContextoArena(Ventana):
    acumulado: dict[str, float]


@app.post("/predecir")
def predecir(datos: ContextoArena):
    paquete = estado_comportamiento["paquete"]
    if paquete is None:
        raise HTTPException(503, "Falta entrenar el modelo de comportamiento")
    x = pd.DataFrame([datos.model_dump()])[COLUMNAS]
    perfil = pd.DataFrame([datos.acumulado])[COLUMNAS_PERFIL]
    p = float(paquete["modelo"].predict_proba(x)[0, 1])
    grupo = int(paquete["perfil"].predict(perfil)[0])
    salida = {"jugador": datos.jugador, "ronda": datos.ronda,
              "p_supervivencia": p, "perfil": str(paquete["nombres"][grupo])}
    predicciones.appendleft(salida)
    return salida


class DecisionRegistrada(BaseModel):
    mensaje: str


@app.post("/decision")
def registrar_decision(datos: DecisionRegistrada):
    decisiones.appendleft({"hora": datetime.now().isoformat(timespec="seconds"), "mensaje": datos.mensaje})
    return {"guardado": True}


@app.post("/reentrenar")
def reentrenar():
    global estado_comportamiento
    if not reentrenamiento.acquire(blocking=False):
        raise HTTPException(409, "Ya hay un reentrenamiento en curso")
    try:
        candidato, metricas = entrenar()
        actual = estado_comportamiento["paquete"]
        _, _, test = particiones(simular())
        previo = None if actual is None else medir(
            test.sobrevivio, actual["modelo"].predict(test[COLUMNAS]), [False, True])["f1_macro"]
        nuevo = metricas["supervivencia"]["mlp"]["f1_macro"]
        perfil_previo = estado_comportamiento["metricas"].get("perfil", {}).get("kmeans", {}).get("f1_macro")
        perfil_nuevo = metricas["perfil"]["kmeans"]["f1_macro"]
        aceptar = (previo is None or nuevo >= previo) and (perfil_previo is None or perfil_nuevo >= perfil_previo)
        version = uuid4().hex
        registro = {
            "fecha": datetime.now().isoformat(timespec="seconds"), "version": version,
            "aceptado": aceptar, "origen_test": "simulado", "antes": previo, "despues": nuevo,
            "perfil_antes": perfil_previo, "perfil_despues": perfil_nuevo,
        }
        VERSIONES.mkdir(exist_ok=True)
        (VERSIONES / (version + ".json")).write_text(json.dumps(registro, indent=2), encoding="utf-8")
        if aceptar:
            antiguas = estado_comportamiento["metricas"]
            if "sentencias_imitacion_regla" in antiguas:
                metricas["sentencias_imitacion_regla"] = antiguas["sentencias_imitacion_regla"]
            estado_nuevo = {"paquete": candidato, "metricas": metricas}
            joblib.dump(estado_nuevo, VERSIONES / (version + ".joblib"))
            temporal = VERSIONES / "activa.tmp"
            temporal.write_text(json.dumps({"version": version}), encoding="utf-8")
            temporal.replace(ACTIVA)
            estado_comportamiento = estado_nuevo
        return registro
    finally:
        reentrenamiento.release()


@app.get("/red-data")
def red_data():
    scaler = modelo.named_steps["standardscaler"]
    mlp = modelo.named_steps["mlpclassifier"]

    x = pd.DataFrame([ultimo_estado["entradas"]], columns=COLUMNAS_ENTRADA)
    a0 = scaler.transform(x)[0]

    z1 = a0 @ mlp.coefs_[0] + mlp.intercepts_[0]
    a1 = np.maximum(0, z1)

    z2 = a1 @ mlp.coefs_[1] + mlp.intercepts_[1]
    a2 = np.maximum(0, z2)

    return {
        "arquitectura": [7, 64, 32, 11],
        "nombres_entrada": COLUMNAS_ENTRADA,
        "nombres_salida": [SENTENCIAS[i] for i in range(11)],
        "pesos_0_1": mlp.coefs_[0].tolist(),
        "pesos_1_2": mlp.coefs_[1].tolist(),
        "pesos_2_3": mlp.coefs_[2].tolist(),
        "bias_1": mlp.intercepts_[0].tolist(),
        "bias_2": mlp.intercepts_[1].tolist(),
        "bias_3": mlp.intercepts_[2].tolist(),
        "a0_norm": a0.tolist(),
        "act_1": a1.tolist(),
        "act_2": a2.tolist(),
        "ultimo": ultimo_estado,
        "historial": historial,
    }


@app.get("/metricas")
def metricas_panel():
    return estado_comportamiento["metricas"]


@app.get("/actividad")
def actividad():
    return {"predicciones": list(predicciones.copy()), "decisiones": list(decisiones.copy())}


@app.get("/panel.js", include_in_schema=False)
def panel_js():
    return FileResponse(DIRECTORIO / "panel.js", media_type="text/javascript")


@app.get("/", response_class=HTMLResponse)
def vista_red():
    return """<!DOCTYPE html>
<html lang="es">
<head>
<meta charset="UTF-8">
<title>Red Neuronal — El Verdugo Ciego</title>
<style>
  :root {
    --bg: #090d16;
    --panel: rgba(17, 24, 39, 0.86);
    --card: rgba(10, 15, 28, 0.78);
    --border: rgba(148, 163, 184, 0.16);
    --text: #f1f5f9;
    --muted: #94a3b8;
    --accent: #38bdf8;
    --danger: #fb7185;
    --success: #34d399;
  }
  * { box-sizing: border-box; }
  body {
    margin: 0; background: radial-gradient(circle at 30% 20%, #111b33 0%, var(--bg) 65%);
    color: var(--text); font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
    display: flex; flex-direction: column; height: 100vh; overflow: hidden;
  }
  header {
    padding: 12px 24px; background: rgba(13, 19, 34, 0.9); backdrop-filter: blur(12px);
    border-bottom: 1px solid var(--border); display: flex; justify-content: space-between; align-items: center;
  }
  .title-wrap { display: flex; align-items: center; gap: 12px; }
  h1 { font-size: 15px; font-weight: 600; margin: 0; letter-spacing: 0.2px; }
  .pill {
    font-size: 11px; padding: 3px 10px; border-radius: 999px;
    background: rgba(56, 189, 248, 0.12); color: var(--accent); border: 1px solid rgba(56, 189, 248, 0.35);
  }
  .pill.live {
    background: rgba(52, 211, 153, 0.12); color: var(--success); border-color: rgba(52, 211, 153, 0.35);
    display: flex; align-items: center; gap: 6px;
  }
  .dot { width: 7px; height: 7px; border-radius: 50%; background: var(--success); box-shadow: 0 0 8px var(--success); }
  .workspace { display: flex; flex: 1; overflow: hidden; position: relative; }
  .canvas-area { flex: 1; position: relative; }
  canvas { width: 100%; height: 100%; display: block; cursor: crosshair; }
  #tooltip {
    position: absolute; pointer-events: none; display: none;
    background: rgba(15, 23, 42, 0.95); border: 1px solid rgba(56, 189, 248, 0.45);
    border-radius: 8px; padding: 8px 11px; font-size: 12px; line-height: 1.45;
    box-shadow: 0 10px 25px rgba(0,0,0,0.5); z-index: 10;
  }
  .hud-bottom {
    position: absolute; bottom: 14px; left: 18px; display: flex; gap: 16px;
    background: var(--panel); backdrop-filter: blur(10px); border: 1px solid var(--border);
    padding: 8px 14px; border-radius: 10px; font-size: 11px; color: var(--muted);
  }
  .sidebar {
    width: 340px; background: var(--panel); backdrop-filter: blur(14px);
    border-left: 1px solid var(--border); padding: 16px; overflow-y: auto;
    display: flex; flex-direction: column; gap: 14px;
  }
  .card {
    background: var(--card); border: 1px solid var(--border); border-radius: 10px; padding: 12px;
  }
  .card-title {
    font-size: 11px; text-transform: uppercase; letter-spacing: 0.7px; color: var(--muted);
    margin-bottom: 10px; display: flex; justify-content: space-between; align-items: center;
  }
  .verdict { font-size: 17px; font-weight: 700; color: var(--danger); letter-spacing: 0.3px; }
  .sub-verdict { font-size: 12px; color: var(--muted); margin-top: 3px; }
  .presets { display: grid; grid-template-columns: 1fr 1fr; gap: 6px; margin-bottom: 10px; }
  button {
    background: rgba(30, 41, 59, 0.8); color: var(--text); border: 1px solid var(--border);
    border-radius: 6px; padding: 6px 8px; font-size: 11px; cursor: pointer; transition: 0.15s;
  }
  button:hover { border-color: var(--accent); background: rgba(56, 189, 248, 0.14); }
  .control { margin-bottom: 8px; }
  .control label { display: flex; justify-content: space-between; font-size: 12px; color: var(--muted); margin-bottom: 2px; }
  .control label span:last-child { color: var(--text); font-weight: 600; }
  input[type=range] { width: 100%; accent-color: var(--accent); cursor: pointer; }
  .prob-row { display: flex; align-items: center; gap: 8px; font-size: 11px; margin-bottom: 5px; }
  .prob-name { width: 128px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; color: var(--muted); }
  .prob-name.active { color: var(--danger); font-weight: 600; }
  .prob-bar-bg { flex: 1; height: 6px; background: rgba(148, 163, 184, 0.12); border-radius: 4px; overflow: hidden; }
  .prob-bar-fill { height: 100%; background: var(--accent); border-radius: 4px; transition: width 0.25s; }
  .prob-bar-fill.active { background: var(--danger); }
  .prob-val { width: 38px; text-align: right; color: var(--muted); font-variant-numeric: tabular-nums; }
  .log-item { font-size: 11px; padding: 6px 0; border-bottom: 1px solid rgba(148,163,184,0.08); }
  dialog { width: min(860px, 94vw); max-height: 88vh; background: var(--bg); color: var(--text);
           border: 1px solid var(--border); border-radius: 12px; padding: 24px; }
  dialog::backdrop { background: rgba(0,0,0,.65); }
  dialog h2 { margin-top: 0; }
  dialog table { width: 100%; border-collapse: collapse; text-align: right; font-variant-numeric: tabular-nums; }
  dialog th, dialog td { padding: 5px 7px; border-bottom: 1px solid var(--border); }
  dialog th:first-child, dialog td:first-child { text-align: left; }
  dialog summary { cursor: pointer; color: var(--accent); margin-top: 10px; }
  dialog .matrix { overflow-x: auto; }
  .log-item:last-child { border-bottom: none; }
</style>
</head>
<body>
<header>
  <div class="title-wrap">
    <h1>Red Neuronal Multicapa (MLP) — El Verdugo Ciego</h1>
    <span class="pill">Arquitectura: 7 &rarr; 64 &rarr; 32 &rarr; 11</span>
    <span class="pill" id="precision-test">Exactitud de sentencias: —</span>
  </div>
  <button id="abrir-panel">Métricas y actividad</button>
</header>
<dialog id="panel-ia">
  <form method="dialog" style="float:right"><button>Cerrar</button></form>
  <h2>Modelos del Verdugo</h2>
  <button id="reentrenar" type="button">Reentrenar comportamiento</button>
  <p id="resultado-entrenamiento" role="status"></p>
  <h3>Predicción de arena</h3>
  <p id="prediccion-viva">Esperando una ventana de Minecraft</p>
  <h3>Decisiones del servidor</h3>
  <ul id="decisiones-ia"></ul>
  <section id="metricas-ia"></section>
</dialog>

<div class="workspace">
  <div class="canvas-area">
    <canvas id="canvas"></canvas>
    <div id="tooltip"></div>
    <div class="hud-bottom">
      <span><strong style="color:#34d399;">&#9473;</strong> Peso positivo (+)</span>
      <span><strong style="color:#fb7185;">&#9473;</strong> Peso negativo (&minus;)</span>
      <span><strong style="color:#38bdf8;">&#9679;</strong> Activación ReLU / Softmax</span>
      <span>Pasa el cursor sobre cualquier neurona para inspeccionarla</span>
    </div>
  </div>

  <div class="sidebar">
    <div class="card">
      <div class="card-title"><span>Estimación de la red</span><span id="lbl-hora">--:--:--</span></div>
      <div id="lbl-origen"></div>
      <div class="verdict" id="lbl-sentencia">—</div>
      <div class="sub-verdict" id="lbl-confianza">Confianza Softmax: —</div>
    </div>

    <div class="card">
      <div class="card-title"><span>Simulador de Entradas (7 Features)</span></div>
      <div class="presets">
        <button onclick="aplicarPreset([0,0,0,0,0,0,0])">Inocente</button>
        <button onclick="aplicarPreset([0,5,0,1,1,0,0])">Minero Codicioso</button>
        <button onclick="aplicarPreset([8,1,0,1,0,2,0])">Asesino Reincidente</button>
        <button onclick="aplicarPreset([1,3,0,0,0,0,1])">Obstrucción Testigo</button>
      </div>
      <div id="controles"></div>
    </div>

    <div class="card">
      <div class="card-title"><span>Distribución Softmax (11 Clases)</span></div>
      <div id="probs-container"></div>
    </div>

    <div class="card">
      <div class="card-title"><span>Últimas Consultas Recibidas</span></div>
      <div id="historial-container" style="color:var(--muted);font-size:11px;">Esperando eventos...</div>
    </div>
  </div>
</div>

<script>
const canvas = document.getElementById('canvas');
const ctx = canvas.getContext('2d');
const tooltip = document.getElementById('tooltip');

let red = null;
let interactuando = false;
let ultimoPulsoId = -1;
let pulsoProgreso = 1;
let nodosCache = [];
let hoverNodo = null;

const rangos = [
  { key: 'sangre', max: 12 },
  { key: 'codicia', max: 12 },
  { key: 'cobardia', max: 12 },
  { key: 'es_noche', max: 1 },
  { key: 'en_cueva', max: 1 },
  { key: 'reincidencias', max: 4 },
  { key: 'obstruccion', max: 1 },
];

const contDiv = document.getElementById('controles');
rangos.forEach(r => {
  const div = document.createElement('div');
  div.className = 'control';
  div.innerHTML = `<label><span>${r.key}</span><span id="val-${r.key}">0</span></label>
    <input type="range" id="inp-${r.key}" min="0" max="${r.max}" value="0">`;
  contDiv.appendChild(div);
  const inp = div.querySelector('input');
  inp.addEventListener('input', () => {
    interactuando = true;
    document.getElementById(`val-${r.key}`).textContent = inp.value;
    enviarPrueba();
  });
});

function aplicarPreset(vals) {
  interactuando = true;
  rangos.forEach((r, i) => {
    document.getElementById(`inp-${r.key}`).value = vals[i];
    document.getElementById(`val-${r.key}`).textContent = vals[i];
  });
  enviarPrueba();
}

async function enviarPrueba() {
  const body = {};
  rangos.forEach(r => body[r.key] = parseInt(document.getElementById(`inp-${r.key}`).value));
  await fetch('/juzgar', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body)
  });
  await cargarDatos(false);
  setTimeout(() => interactuando = false, 1800);
}

async function cargarDatos(actualizarSliders = true) {
  const res = await fetch('/red-data');
  red = await res.json();

  if (red.ultimo.pulso_id !== ultimoPulsoId) {
    ultimoPulsoId = red.ultimo.pulso_id;
    pulsoProgreso = 0;
  }

  if (actualizarSliders && !interactuando) {
    rangos.forEach((r, i) => {
      const v = red.ultimo.entradas[i];
      document.getElementById(`inp-${r.key}`).value = v;
      document.getElementById(`val-${r.key}`).textContent = v;
    });
  }

  document.getElementById('lbl-sentencia').textContent = red.ultimo.sentencia;
  document.getElementById('lbl-origen').textContent = red.ultimo.origen;
  document.getElementById('lbl-confianza').textContent = `Confianza Softmax: ${(red.ultimo.confianza * 100).toFixed(1)}%`;
  document.getElementById('lbl-hora').textContent = red.ultimo.timestamp;

  // Render probabilidades
  const probsDiv = document.getElementById('probs-container');
  probsDiv.innerHTML = red.nombres_salida.map((nombre, idx) => {
    const p = (red.ultimo.probabilidades[idx] || 0) * 100;
    const active = idx === red.ultimo.clase_id ? 'active' : '';
    return `<div class="prob-row">
      <span class="prob-name ${active}">${nombre}</span>
      <div class="prob-bar-bg"><div class="prob-bar-fill ${active}" style="width:${p}%"></div></div>
      <span class="prob-val">${p.toFixed(0)}%</span>
    </div>`;
  }).join('');

  // Render historial
  const histDiv = document.getElementById('historial-container');
  if (red.historial.length > 0) {
    histDiv.innerHTML = red.historial.map(h => `
      <div class="log-item">
        <div style="display:flex;justify-content:space-between;color:var(--text);">
          <strong>${h.sentencia}</strong><span>${h.hora} (${h.confianza}%)</span>
        </div>
        <div style="color:var(--muted);margin-top:2px;">${h.resumen}</div>
      </div>`).join('');
    Array.from(histDiv.children).forEach((fila, i) => {
      const origen = document.createElement('div');
      origen.textContent = red.historial[i].origen;
      fila.prepend(origen);
    });
  }
}

canvas.addEventListener('mousemove', (e) => {
  const rect = canvas.getBoundingClientRect();
  const mx = e.clientX - rect.left;
  const my = e.clientY - rect.top;
  hoverNodo = null;

  for (const capa of nodosCache) {
    for (const n of capa) {
      if (Math.hypot(mx - n.x, my - n.y) <= n.r + 4) {
        hoverNodo = n;
        break;
      }
    }
  }

  if (hoverNodo) {
    tooltip.style.display = 'block';
    tooltip.style.left = `${mx + 14}px`;
    tooltip.style.top = `${my + 14}px`;
    tooltip.innerHTML = `<strong>${hoverNodo.titulo}</strong><br>${hoverNodo.detalle}`;
  } else {
    tooltip.style.display = 'none';
  }
});

function animar() {
  if (pulsoProgreso < 1) {
    pulsoProgreso = Math.min(1, pulsoProgreso + 0.025);
  }
  dibujar();
  requestAnimationFrame(animar);
}

function dibujar() {
  if (!red) return;
  canvas.width = canvas.clientWidth;
  canvas.height = canvas.clientHeight;
  const W = canvas.width, H = canvas.height;
  ctx.clearRect(0, 0, W, H);

  const capasVisibles = [7, 24, 16, 11];
  const etiquetasCapa = ['Entrada (7)', 'Oculta 1 (muestra 24/64)', 'Oculta 2 (muestra 16/32)', 'Salida (11 · Softmax)'];
  const xPos = [150, W * 0.38, W * 0.61, W - 215];

  nodosCache = capasVisibles.map((count, cIdx) => {
    const arr = [];
    const margenY = 62;
    const altoUtil = H - margenY * 2 - 28;
    for (let i = 0; i < count; i++) {
      const y = count === 1 ? H / 2 : margenY + (altoUtil / (count - 1)) * i;
      let titulo = '', detalle = '', act = 0;

      if (cIdx === 0) {
        titulo = `Entrada: ${red.nombres_entrada[i]}`;
        detalle = `Valor crudo: ${red.ultimo.entradas[i]}<br>Normalizado (Z): ${red.a0_norm[i].toFixed(2)}`;
        act = Math.min(red.ultimo.entradas[i] / 5, 1);
      } else if (cIdx === 1) {
        titulo = `Oculta 1 — Neurona #${i + 1}`;
        detalle = `Activación ReLU: ${red.act_1[i].toFixed(3)}<br>Bias: ${red.bias_1[i].toFixed(3)}`;
        act = Math.min(red.act_1[i] / 2.5, 1);
      } else if (cIdx === 2) {
        titulo = `Oculta 2 — Neurona #${i + 1}`;
        detalle = `Activación ReLU: ${red.act_2[i].toFixed(3)}<br>Bias: ${red.bias_2[i].toFixed(3)}`;
        act = Math.min(red.act_2[i] / 2.5, 1);
      } else {
        titulo = `Salida: ${red.nombres_salida[i]}`;
        const prob = (red.ultimo.probabilidades[i] || 0) * 100;
        detalle = `Probabilidad Softmax: ${prob.toFixed(2)}%<br>Bias: ${red.bias_3[i].toFixed(3)}`;
        act = red.ultimo.probabilidades[i] || 0;
      }

      arr.push({ x: xPos[cIdx], y, r: (cIdx === 0 || cIdx === 3) ? 9 : 6, act, titulo, detalle, idx: i, capa: cIdx });
    }
    return arr;
  });

  // Aristas + partículas de forward pass
  const matrices = [red.pesos_0_1, red.pesos_1_2, red.pesos_2_3];
  for (let c = 0; c < 3; c++) {
    const Wmat = matrices[c];
    for (let i = 0; i < nodosCache[c].length; i++) {
      const n1 = nodosCache[c][i];
      for (let j = 0; j < nodosCache[c + 1].length; j++) {
        const n2 = nodosCache[c + 1][j];
        const peso = Wmat[i][j];
        const mag = Math.min(Math.abs(peso) / 1.4, 1);
        if (mag < 0.14) continue;

        const esActiva = n1.act > 0.25 && n2.act > 0.25;
        ctx.beginPath();
        ctx.moveTo(n1.x, n1.y);
        ctx.lineTo(n2.x, n2.y);
        ctx.strokeStyle = peso >= 0
          ? `rgba(52, 211, 153, ${esActiva ? 0.45 : mag * 0.16})`
          : `rgba(251, 113, 133, ${esActiva ? 0.45 : mag * 0.16})`;
        ctx.lineWidth = esActiva ? 1.6 : 0.8;
        ctx.stroke();

        // Partícula animada durante el forward pass
        if (pulsoProgreso < 1 && esActiva) {
          const faseCapa = c / 3;
          const localT = (pulsoProgreso - faseCapa) * 3;
          if (localT >= 0 && localT <= 1) {
            const px = n1.x + (n2.x - n1.x) * localT;
            const py = n1.y + (n2.y - n1.y) * localT;
            ctx.beginPath();
            ctx.arc(px, py, 2.3, 0, Math.PI * 2);
            ctx.fillStyle = '#e0f2fe';
            ctx.fill();
          }
        }
      }
    }
  }

  // Nodos y etiquetas
  nodosCache.forEach((capa, cIdx) => {
    ctx.fillStyle = '#94a3b8';
    ctx.font = '600 12px -apple-system, sans-serif';
    ctx.textAlign = 'center';
    ctx.fillText(etiquetasCapa[cIdx], xPos[cIdx], 28);

    capa.forEach((n, i) => {
      const esGanadora = cIdx === 3 && i === red.ultimo.clase_id;
      const esHover = hoverNodo === n;

      if (esGanadora || n.act > 0.4) {
        ctx.beginPath();
        ctx.arc(n.x, n.y, n.r + 5, 0, Math.PI * 2);
        ctx.fillStyle = esGanadora ? 'rgba(251, 113, 133, 0.22)' : 'rgba(56, 189, 248, 0.16)';
        ctx.fill();
      }

      ctx.beginPath();
      ctx.arc(n.x, n.y, esHover ? n.r + 2 : n.r, 0, Math.PI * 2);
      ctx.fillStyle = esGanadora
        ? '#fb7185'
        : `rgba(56, 189, 248, ${0.18 + n.act * 0.82})`;
      ctx.fill();
      ctx.strokeStyle = esHover ? '#ffffff' : '#cbd5e1';
      ctx.lineWidth = esHover ? 2 : 1;
      ctx.stroke();

      ctx.font = '12px -apple-system, sans-serif';
      if (cIdx === 0) {
        ctx.fillStyle = '#f1f5f9';
        ctx.textAlign = 'right';
        ctx.fillText(`${red.nombres_entrada[i]} (${red.ultimo.entradas[i]})`, n.x - 15, n.y + 4);
      }
      if (cIdx === 3) {
        ctx.fillStyle = esGanadora ? '#fb7185' : '#94a3b8';
        ctx.font = esGanadora ? '700 12px -apple-system, sans-serif' : '12px -apple-system, sans-serif';
        ctx.textAlign = 'left';
        ctx.fillText(red.nombres_salida[i], n.x + 15, n.y + 4);
      }
    });
  });
}

cargarDatos();
animar();
setInterval(() => cargarDatos(true), 1500);
</script>
<script src="/panel.js"></script>
</body>
</html>"""
