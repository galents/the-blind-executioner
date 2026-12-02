const panelIA = document.getElementById('panel-ia');
const estadoEntrenamiento = document.getElementById('resultado-entrenamiento');
const porcentaje = x => x == null ? '—' : (x * 100).toFixed(2) + '%';

function texto(padre, tag, valor) {
  const nodo = document.createElement(tag);
  nodo.textContent = valor;
  padre.append(nodo);
  return nodo;
}

function tabla(padre, cabecera, filas) {
  const cuadrilla = texto(padre, 'table', '');
  const encabezado = cuadrilla.createTHead().insertRow();
  cabecera.forEach(celda => texto(encabezado, 'th', celda));
  const cuerpo = cuadrilla.createTBody();
  filas.forEach(fila => {
    const renglon = cuerpo.insertRow();
    fila.forEach(celda => texto(renglon, 'td', celda));
  });
}

async function obtener(url, opciones) {
  const respuesta = await fetch(url, opciones);
  const datos = await respuesta.json();
  if (!respuesta.ok) throw new Error(datos.detail || 'Error de API');
  return datos;
}

async function cargarMetricas() {
  const m = await obtener('/metricas');
  const destino = document.getElementById('metricas-ia');
  destino.replaceChildren();
  const exactitud = m.sentencias_imitacion_regla?.mlp.accuracy;
  document.getElementById('precision-test').textContent = 'Exactitud de sentencias: ' + porcentaje(exactitud);
  if (!m.test_origen) {
    texto(destino, 'p', 'Aún no hay métricas generadas.');
    return;
  }
  texto(destino, 'p', 'Test de comportamiento: ' + m.test_origen + ' · ' + m.rondas_test +
    ' rondas · rondas reales en entrenamiento: ' + m.rondas_reales_train);
  const titulos = {
    supervivencia: 'Supervivencia por ventana',
    perfil: 'Perfil frente a etiquetas simuladas',
    sentencias_imitacion_regla: 'Sentencias frente a etiquetas de la regla'
  };
  for (const [clave, titulo] of Object.entries(titulos)) {
    if (!m[clave]) continue;
    texto(destino, 'h3', titulo);
    const modelos = Object.entries(m[clave]);
    tabla(destino, ['Modelo', 'Exactitud test', 'F1 macro test', 'F1 macro validación', 'F1 macro CV'],
      modelos.map(([nombre, d]) => [nombre, porcentaje(d.accuracy), porcentaje(d.f1_macro),
        porcentaje(d.validacion?.f1_macro), d.cv_f1_macro?.map(porcentaje).join(' · ') || '—']));
    for (const [nombre, d] of modelos) {
      const detalle = texto(destino, 'details', '');
      texto(detalle, 'summary', 'Matriz y métricas por clase · ' + nombre);
      const clases = d.clases.map(c => clave === 'sentencias_imitacion_regla'
        ? (red?.nombres_salida[c] || String(c)) : String(c));
      const matriz = texto(detalle, 'div', '');
      matriz.className = 'matrix';
      tabla(matriz, ['Real / predicha', ...clases], d.matriz.map((fila, i) => [clases[i], ...fila]));
      tabla(detalle, ['Clase', 'Precisión', 'Recall', 'F1', 'Soporte'], d.clases.map((c, i) => {
        const key = typeof c === 'boolean' ? (c ? 'True' : 'False') : String(c);
        const v = d.por_clase[key] || {};
        return [clases[i], porcentaje(v.precision), porcentaje(v.recall), porcentaje(v['f1-score']), v.support ?? '—'];
      }));
      if (d.importancia) {
        tabla(detalle, ['Variable', 'Caída de F1 macro al permutar'], Object.entries(d.importancia)
          .sort((a, b) => b[1] - a[1]).map(([k, v]) => [k, porcentaje(v)]));
      }
      if (d.desacuerdos_test != null) texto(detalle, 'p', 'Desacuerdos con la regla: ' + d.desacuerdos_test);
      if (d.fuera_de_rango) texto(detalle, 'pre', JSON.stringify(d.fuera_de_rango, null, 2));
    }
  }
}

async function cargarActividad() {
  const actividad = await obtener('/actividad');
  const p = actividad.predicciones[0];
  document.getElementById('prediccion-viva').textContent = p
    ? 'Jugador ' + p.jugador + ' · ' + p.perfil + ' · supervivencia ' + porcentaje(p.p_supervivencia)
    : 'Esperando una ventana de Minecraft';
  const lista = document.getElementById('decisiones-ia');
  lista.replaceChildren();
  actividad.decisiones.slice(0, 12).forEach(d => texto(lista, 'li', d.hora + ' · ' + d.mensaje));
}

const mostrarError = e => { estadoEntrenamiento.textContent = e.message; };
document.getElementById('abrir-panel').onclick = () => {
  panelIA.showModal();
  Promise.all([cargarMetricas(), cargarActividad()]).catch(mostrarError);
};
document.getElementById('reentrenar').onclick = async e => {
  const boton = e.currentTarget;
  boton.disabled = true;
  estadoEntrenamiento.textContent = 'Entrenando con las rondas disponibles…';
  try {
    const r = await obtener('/reentrenar', {method: 'POST'});
    estadoEntrenamiento.textContent = (r.aceptado ? 'Versión activada' : 'Versión anterior conservada') +
      ' · F1 supervivencia ' + porcentaje(r.antes) + ' → ' + porcentaje(r.despues) +
      ' · F1 perfil ' + porcentaje(r.perfil_antes) + ' → ' + porcentaje(r.perfil_despues);
    await cargarMetricas();
  } catch (e) {
    mostrarError(e);
  } finally {
    boton.disabled = false;
  }
};
cargarMetricas().catch(mostrarError);
setInterval(() => { if (panelIA.open) cargarActividad().catch(mostrarError); }, 1500);
