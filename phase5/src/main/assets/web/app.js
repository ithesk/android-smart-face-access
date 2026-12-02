"use strict";
// Administration console. Every value from the terminal is placed as text (textContent); nothing is parsed as HTML.
var csrf = "", state = null, page = "home", timer = null, cache = {};
var ERR = { sin_sesion: "La sesión se cerró", prohibido: "Petición rechazada", incorrecta: "Contraseña incorrecta", bloqueado: "Demasiados intentos. Espera 5 minutos.",
  sin_configurar: "Primero crea la contraseña de administrador en el terminal", pin_no_valido: "PIN no válido: de 4 a 8 dígitos, no repetidos ni consecutivos",
  horario_no_valido: "Horario no válido", dias_no_validos: "Días no válidos", texto_demasiado_largo: "Texto demasiado largo", usuario_desconocido: "Esa persona ya no existe",
  valores_no_validos: "Valores no válidos", fuera_de_rango: "Fuera de rango: intervalo de 10 a 86400 s; umbral 0 o entre 0,915 y 1", modo_no_valido: "Modo no válido", sip_no_valido: "Datos del intercomunicador no válidos: revisa servidor, puerto, extensiones y código (solo dígitos, hasta 8)", sip_sin_clave: "Falta la contraseña de la extensión", fuera_de_rango_energia: "Fuera de rango: reposo 0 o 10–3600 s; brillos 1–100 %; carga entre 20 y 100 % con al menos 3 puntos de diferencia; corte de 35 a 50 °C", error_interno: "Error interno del terminal" };
var MODES = { ATTENDANCE: "Asistencia", ACCESS: "Acceso", COMBINED: "Asistencia + acceso", LAB: "Laboratorio" };
var KIND = { DOOR: ["Puerta (simulada)", "warn"], ENTRY: ["Entrada", "ok"], EXIT: ["Salida", "acc"], ACCESS: ["Acceso", "ok"], DENIED: ["Rechazo", "bad"] };
var ICON = { home: "M3 11l9-8 9 8v9a1 1 0 0 1-1 1h-5v-6H9v6H4a1 1 0 0 1-1-1z", people: "M16 19v-1a4 4 0 0 0-4-4H7a4 4 0 0 0-4 4v1M9.5 10a3.5 3.5 0 1 0 0-7 3.5 3.5 0 0 0 0 7zM21 19v-1a4 4 0 0 0-3-3.87M15.5 3.13a3.5 3.5 0 0 1 0 6.75",
  events: "M8 6h13M8 12h13M8 18h13M3 6h.01M3 12h.01M3 18h.01", config: "M4 6h10M18 6h2M4 12h4M12 12h8M4 18h12M14 4v4M8 10v4M16 16v4", audit: "M12 3l8 3v6c0 4.5-3.2 8-8 9-4.8-1-8-4.5-8-9V6zM9 12l2 2 4-4",
  device: "M3 12h4l3-8 4 16 3-8h4", logout: "M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4M16 17l5-5-5-5M21 12H9", search: "M11 19a8 8 0 1 0 0-16 8 8 0 0 0 0 16zM21 21l-4.3-4.3", x: "M6 6l12 12M18 6L6 18",
  down: "M12 3v12M7 10l5 5 5-5M4 21h16", face: "M4 8V6a2 2 0 0 1 2-2h2M16 4h2a2 2 0 0 1 2 2v2M20 16v2a2 2 0 0 1-2 2h-2M8 20H6a2 2 0 0 1-2-2v-2M9 10v1M15 10v1M9 15c1.8 1.4 4.2 1.4 6 0" };
var PAGES = [["home", "Resumen", "home"], ["people", "Personas", "people"], ["events", "Eventos", "events"], ["config", "Configuración", "config"], ["audit", "Auditoría", "audit"], ["device", "Dispositivo", "device"]];

function $(id) { return document.getElementById(id); }
// h("div.card", {onclick: fn}, child, "text", [more]) -> element
function h(spec, attrs) {
  var parts = spec.split("."), e = document.createElement(parts[0] || "div"), i;
  if (parts.length > 1) e.className = parts.slice(1).join(" ");
  var start = 1;
  if (attrs && typeof attrs === "object" && !(attrs instanceof Node) && !Array.isArray(attrs)) {
    start = 2;
    Object.keys(attrs).forEach(function (k) { var v = attrs[k]; if (v === false || v === null || v === undefined) return; if (k.slice(0, 2) === "on") e[k] = v; else if (k === "style") e.style.cssText = v; else if (k === "checked" || k === "disabled" || k === "value" || k === "hidden") e[k] = v; else e.setAttribute(k, v === true ? "" : v); });
  }
  for (i = start; i < arguments.length; i++) add(e, arguments[i]);
  return e;
}
function add(e, c) { if (c === null || c === undefined || c === false) return; if (Array.isArray(c)) c.forEach(function (x) { add(e, x); }); else e.appendChild(c instanceof Node ? c : document.createTextNode(String(c))); }
function icon(name) { var s = document.createElementNS("http://www.w3.org/2000/svg", "svg"), p = document.createElementNS("http://www.w3.org/2000/svg", "path"); s.setAttribute("viewBox", "0 0 24 24"); s.setAttribute("aria-hidden", "true"); p.setAttribute("d", ICON[name]); s.appendChild(p); return s; }
function toast(text, bad) { var t = h("div.toast" + (bad ? ".bad" : ""), text); $("toasts").appendChild(t); setTimeout(function () { t.remove(); }, bad ? 6000 : 3200); }
function fail(e) { if (e && e.message && e.message !== ERR.sin_sesion) toast(e.message, true); }
function initials(n) { var p = String(n).trim().split(/\s+/); return ((p[0] || "?").charAt(0) + (p.length > 1 ? p[p.length - 1].charAt(0) : "")).toUpperCase(); }
function who(name, sub) { return h("div.who", h("span.av", initials(name || "?")), h("div", h("b", name || "Desconocido"), sub ? h("small", sub) : null)); }
function badge(text, cls) { return h("span.badge" + (cls ? "." + cls : ""), text); }

function api(method, path, data) {
  var opt = { method: method, credentials: "same-origin", headers: {} };
  if (method === "POST") { opt.headers["Content-Type"] = "application/x-www-form-urlencoded"; opt.headers["X-CSRF"] = csrf; opt.body = new URLSearchParams(data || {}).toString(); }
  return fetch(path, opt).then(function (r) {
    return r.json().catch(function () { return {}; }).then(function (j) {
      if (r.status === 401 && path !== "/api/login") { showLogin(); throw new Error(ERR.sin_sesion); }
      if (!r.ok) throw new Error(ERR[j.error] || j.error || ("Error " + r.status));
      return j;
    });
  }, function () { throw new Error("Sin conexión con el terminal"); });
}
function confirmBox(title, text, action, danger) {
  return new Promise(function (ok) {
    var veil = h("div.veil.center"), yes = h("button.btn" + (danger ? ".danger.solid" : ".primary"), { onclick: function () { veil.remove(); ok(true); } }, action);
    veil.appendChild(h("div.modal", { role: "dialog", "aria-modal": "true" }, h("h2", title), h("p", text), h("div.row", h("button.btn", { onclick: function () { veil.remove(); ok(false); } }, "Cancelar"), yes)));
    document.body.appendChild(veil); yes.focus();
  });
}

// ---- shell ----
function showLogin() { clearInterval(timer); $("app").hidden = true; $("login").hidden = false; $("password").value = ""; $("password").focus(); }
function boot() { return api("GET", "/api/state").then(function (s) { state = s; csrf = s.csrf; $("login").hidden = true; $("app").hidden = false; $("ver").textContent = "v" + s.version + (s.lab ? " · laboratorio" : ""); nav(); go(page); }); }
function nav() {
  var n = $("nav"); n.textContent = "";
  PAGES.forEach(function (p) { n.appendChild(h("button.nav" + (page === p[0] ? ".on" : ""), { onclick: function () { go(p[0]); } }, icon(p[2]), p[1])); });
}
function pills(d) {
  var p = $("pills"); p.textContent = ""; if (!d) return;
  p.appendChild(h("span.pill", "Modo ", h("b", MODES[d.mode] || d.mode)));
  p.appendChild(h("span.pill", h("i.dot" + (d.kiosk === "ON" && d.locked ? ".ok" : d.kiosk === "ON" ? ".warn" : "")), d.kiosk === "ON" ? (d.locked ? "Quiosco activo" : "Quiosco sin bloquear") : "Quiosco apagado"));
  if (d.battery !== null) p.appendChild(h("span.pill", h("i.dot" + (d.plugged ? ".ok" : d.battery < 25 ? ".bad" : ".warn")), d.battery + " %", d.plugged ? "" : " · sin alimentación"));
}
function go(p) {
  page = p; clearInterval(timer); nav(); $("title").textContent = PAGES.filter(function (x) { return x[0] === p; })[0][1];
  if (p !== "home") api("GET", "/api/summary").then(function (x) { pills(x.device); }).catch(function () {});
  var v = $("view"); v.textContent = ""; ({ home: home, people: people, events: events, config: config, audit: audit, device: device })[p](v);
}

// ---- Estado del equipo (en Resumen) ----
function healthCard(d) {
  var x = d.health || {}, THERMAL = ["normal", "ligero", "moderado", "severo", "crítico", "emergencia", "apagado"];
  function tile(label, value, detail, level) { return h("div.tile" + (level ? "." + level : ""), h("span", label), h("b", value), detail ? h("em", detail) : null); }
  function num(n, unit) { return n === null || n === undefined || n < 0 ? "—" : n + unit; }
  var bl = d.plugged ? (d.battery !== null && d.battery < 15 ? "warn" : "") : (d.battery !== null && d.battery < 20 ? "bad" : "warn");
  var tl = d.temp_c >= 45 || d.thermal >= 3 ? "bad" : d.temp_c >= 40 || d.thermal >= 1 ? "warn" : "";
  var hasDbm = x.wifi_dbm !== null && x.wifi_dbm !== undefined, wl = !x.wifi ? "bad" : hasDbm && x.wifi_dbm < -75 ? "warn" : "";
  var cpu = x.cpu_pct !== null && x.cpu_pct !== undefined ? x.cpu_pct : null, appCpu = x.app_cpu_pct !== null && x.app_cpu_pct !== undefined ? x.app_cpu_pct : null, shown = cpu !== null ? cpu : appCpu;
  var cl = shown !== null && shown >= 90 ? "bad" : shown !== null && shown >= 70 ? "warn" : "";
  var ramUsed = x.ram_total_mb > 0 ? Math.round((x.ram_total_mb - x.ram_free_mb) / x.ram_total_mb * 100) : null, rl = d.low_memory ? "bad" : ramUsed !== null && ramUsed >= 90 ? "warn" : "";
  var sl = /^registrado/.test(x.sip) ? "" : x.sip === "apagado" ? "" : "bad";
  var stl = x.storage_free_mb >= 0 && x.storage_free_mb < 500 ? "bad" : x.storage_free_mb >= 0 && x.storage_free_mb < 1500 ? "warn" : "";
  var limit = x.charge_limit ? x.charge_low + "–" + x.charge_high + " %" : "Apagado";
  var problems = [];
  if (!d.plugged) problems.push("sin alimentación");
  if (tl === "bad") problems.push("temperatura alta");
  if (wl === "bad") problems.push("sin Wi-Fi");
  if (sl === "bad") problems.push("intercomunicador sin registrar");
  if (x.charge_limit && !x.charge_agent) problems.push("el límite de carga no se está aplicando");
  if (!x.camera_ok) problems.push("cámara no disponible");
  if (d.low_memory) problems.push("memoria baja");
  return h("div.card", h("header", h("h2", "Estado del equipo"), problems.length ? badge(problems.length === 1 ? "1 aviso" : problems.length + " avisos", "warn") : badge("Todo en orden", "ok")),
    problems.length ? h("div.body", { style: "padding-bottom:0" }, h("div.banner.warn", { style: "margin:0" }, "Revisar: " + problems.join(" · ") + ".")) : null,
    h("div.tiles",
      tile("Batería", num(d.battery, " %"), x.status + " · salud " + x.battery_health, bl),
      tile("Cargador", d.plugged ? "Conectado" : "Desconectado", x.source + (x.voltage_mv ? " · " + (x.voltage_mv / 1000).toFixed(2) + " V" : "") + (x.current_ma !== null && x.current_ma !== undefined ? " · " + x.current_ma + " mA" : ""), d.plugged ? "" : "bad"),
      tile("Temperatura", d.temp_c === null ? "—" : d.temp_c.toFixed(1) + " °C", "estado térmico " + (THERMAL[d.thermal] || d.thermal), tl),
      tile("Límite de carga", limit, x.charge_limit ? (x.charge_agent ? "aplicándose" : "sin respuesta del servicio") : "la batería carga al 100 %", x.charge_limit && !x.charge_agent ? "bad" : ""),
      tile("Wi-Fi", !x.wifi ? "Sin conexión" : hasDbm ? x.wifi_dbm + " dBm" : "Conectado", (x.ip || "sin dirección") + (x.wifi_mbps ? " · " + x.wifi_mbps + " Mb/s" : ""), wl),
      tile("Procesador", shown === null ? "Midiendo…" : shown + " %", (cpu !== null ? "todo el equipo" : "solo la app") + " · " + x.cores + " núcleos" + (cpu !== null && appCpu !== null ? " · app " + appCpu + " %" : "") + (x.cpu_temp_c !== null && x.cpu_temp_c !== undefined ? " · " + x.cpu_temp_c + " °C" : ""), cl),
      tile("Memoria RAM", ramUsed === null ? "—" : ramUsed + " % en uso", ramUsed === null ? "" : (x.ram_free_mb / 1024).toFixed(1) + " GB libres de " + (x.ram_total_mb / 1024).toFixed(1) + " GB · app " + x.app_mb + " MB", rl),
      tile("Intercomunicador", x.in_call ? "En llamada" : /^registrado/.test(x.sip) ? "Registrado" : x.sip === "apagado" ? "Apagado" : "Sin registrar", x.sip, sl),
      tile("Almacenamiento", x.storage_free_mb >= 0 ? (x.storage_free_mb / 1024).toFixed(1) + " GB libres" : "—", x.storage_total_mb > 0 ? "de " + (x.storage_total_mb / 1024).toFixed(0) + " GB" : "", stl),
      tile("Encendido", x.uptime_h >= 48 ? Math.floor(x.uptime_h / 24) + " días" : x.uptime_h.toFixed(1) + " h", "app " + (x.app_uptime_h >= 48 ? Math.floor(x.app_uptime_h / 24) + " días" : x.app_uptime_h.toFixed(1) + " h") + (x.last_event ? " · última marca " + x.last_event.slice(5, 16) : ""), "")));
}

// ---- Resumen ----
function home(v) {
  function draw() {
    api("GET", "/api/summary").then(function (s) {
      if (page !== "home") return; cache.summary = s; pills(s.device); v.textContent = "";
      var d = s.device, t = s.today;
      if (!d.audit_ok) v.appendChild(h("div.banner.bad", "El historial de auditoría fue alterado. Revísalo en Auditoría."));
      if (d.last_error && d.last_error !== "ninguno") v.appendChild(h("div.banner.warn", "Último error del terminal: " + d.last_error));
      v.appendChild(h("div.grid.g4",
        h("div.card.stat", h("span", "Entradas hoy"), h("b", t.entries)), h("div.card.stat", h("span", "Salidas hoy"), h("b", t.exits)),
        h("div.card.stat", h("span", "Presentes ahora"), h("b", s.present.length), h("em", "de " + s.users + " registrados")),
        h("div.card.stat", h("span", "Rechazos hoy"), h("b", t.denied), t.access ? h("em", t.access + " accesos válidos") : null)));
      v.appendChild(healthCard(d));
      var max = Math.max.apply(null, t.hours.concat([1]));
      var chart = h("div.card", h("header", h("h2", "Marcas aceptadas por hora"), h("span", "hoy")),
        h("div.bars", t.hours.map(function (n, i) { return h("i" + (n ? "" : ".z"), { style: "height:" + (n ? Math.max(8, Math.round(n / max * 100)) : 3) + "%", title: i + ":00 · " + n }); })),
        h("div.axis", t.hours.map(function (_, i) { return h("span", i % 3 === 0 ? i : ""); })));
      var pres = h("div.card", h("header", h("h2", "Presentes ahora"), h("span", s.present.length)),
        s.present.length ? h("ul.list", s.present.map(function (p) { return h("li", who(p.name, [p.code, p.dept].filter(Boolean).join(" · ")), h("span.grow"), h("time", "desde " + p.since)); }))
          : h("div.empty", h("b", "Nadie ha marcado entrada"), "Aparecerán aquí al marcar en el terminal."));
      var rec = h("div.card", h("header", h("h2", "Actividad reciente"), h("button.btn.ghost", { onclick: function () { go("events"); } }, "Ver todo")),
        s.recent.length ? h("ul.list", s.recent.map(function (e) { var k = KIND[e.kind] || [e.kind, ""]; return h("li", badge(k[0], k[1]), h("div.grow", h("b", e.user || "Desconocido"), e.result ? h("div.muted", e.result) : null), h("time", e.time.slice(11, 16))); }))
          : h("div.empty", h("b", "Sin actividad todavía")));
      v.appendChild(h("div.grid.g2", h("div.grid", { style: "margin:0" }, chart, pres), rec));
    }).catch(fail);
  }
  draw(); timer = setInterval(draw, 10000);
}

// ---- Personas ----
function people(v) {
  var filter = "all", q = "";
  var box = h("div"), search = h("input", { type: "search", placeholder: "Buscar por nombre, código o departamento", "aria-label": "Buscar", oninput: function () { q = this.value.toLowerCase(); draw(); } });
  var seg = h("div.seg");
  [["all", "Todas"], ["active", "Activas"], ["inactive", "Inactivas"], ["nopin", "Sin PIN"], ["access", "Con acceso"]].forEach(function (f) { seg.appendChild(h("button" + (f[0] === filter ? ".on" : ""), { "data-f": f[0], onclick: function () { filter = f[0]; Array.prototype.forEach.call(seg.children, function (b) { b.className = b.getAttribute("data-f") === filter ? "on" : ""; }); draw(); } }, f[1])); });
  v.appendChild(h("div.tools", h("div.search", icon("search"), search), seg)); v.appendChild(box);
  function draw() {
    var list = (cache.users || []).filter(function (u) {
      if (filter === "active" && !u.active) return false; if (filter === "inactive" && u.active) return false; if (filter === "nopin" && u.pin) return false; if (filter === "access" && !u.access) return false;
      return !q || (u.name + " " + u.code + " " + u.dept).toLowerCase().indexOf(q) >= 0;
    });
    box.textContent = "";
    if (!(cache.users || []).length) { box.appendChild(h("div.card", h("div.empty", h("b", "Todavía no hay personas registradas"), "El alta facial se hace en el terminal, con la persona delante: ⚙ → Registrar usuario."))); return; }
    if (!list.length) { box.appendChild(h("div.card", h("div.empty", h("b", "Sin resultados"), "Prueba con otro filtro o búsqueda."))); return; }
    var tb = h("tbody");
    list.forEach(function (u) {
      tb.appendChild(h("tr.click", { tabindex: "0", onclick: function () { edit(u); }, onkeydown: function (e) { if (e.key === "Enter") edit(u); } },
        h("td", who(u.name, u.code || "sin código")), h("td.hide-sm", u.dept || h("span.muted", "—")), h("td", badge(u.active ? "Activa" : "Inactiva", u.active ? "ok" : "bad")),
        h("td", u.access ? badge("Permitido", "acc") : badge("Sin acceso")), h("td.hide-sm.nowrap", u.access ? (u.days || "ningún día") + " · " + u.from + "–" + u.to : h("span.muted", "—")),
        h("td", u.pin ? badge("Con PIN") : badge("Sin PIN", u.access ? "warn" : ""))));
    });
    box.appendChild(h("div.card.scroll", h("table", h("thead", h("tr", h("th", "Persona"), h("th.hide-sm", "Departamento"), h("th", "Estado"), h("th", "Acceso"), h("th.hide-sm", "Horario de acceso"), h("th", "Segundo factor"))), tb)));
    box.appendChild(h("p.hint", list.length + " de " + cache.users.length + " personas. El alta facial se hace en el terminal: ⚙ → Registrar usuario."));
  }
  function load() { return api("GET", "/api/users").then(function (j) { cache.users = j.users; if (page === "people") draw(); }).catch(fail); }
  function edit(u) {
    var veil = h("div.veil"), dirty = false;
    function close() { veil.remove(); document.removeEventListener("keydown", esc); }
    function esc(e) { if (e.key === "Escape") tryClose(); }
    function tryClose() { if (!dirty) return close(); confirmBox("¿Descartar los cambios?", "Hay cambios sin guardar en " + u.name + ".", "Descartar", true).then(function (y) { if (y) close(); }); }
    var code = h("input", { type: "text", value: u.code, maxlength: "64" }), dept = h("input", { type: "text", value: u.dept, maxlength: "64" });
    var active = h("input", { type: "checkbox", checked: u.active }), access = h("input", { type: "checkbox", checked: u.access });
    var boxes = "LMXJVSD".split("").map(function (c) { return h("input", { type: "checkbox", checked: u.days.indexOf(c) >= 0, "data-day": c, "aria-label": c }); });
    var from = h("input", { type: "time", value: u.from }), all = h("input", { type: "checkbox", checked: u.to === "24:00" }), to = h("input", { type: "time", value: u.to === "24:00" ? "23:59" : u.to, disabled: u.to === "24:00" });
    var pin = h("input", { type: "password", inputmode: "numeric", autocomplete: "new-password", maxlength: "8", placeholder: u.pin ? "Dejar vacío para conservar el actual" : "De 4 a 8 dígitos" }), rm = h("input", { type: "checkbox" });
    var schedule = h("div", { hidden: !u.access }, h("label", "Días"), h("div.days", boxes.map(function (b) { return h("label", b, h("span", b.getAttribute("data-day"))); })),
      h("div.field-row", h("div", h("label", "Desde"), from), h("div", h("label", "Hasta"), to)), h("label.switch", { style: "border:0;padding-bottom:0" }, all, h("span", h("b", "Hasta el final del día"), h("span", "Equivale a las 24:00"))));
    access.onchange = function () { schedule.hidden = !access.checked; }; all.onchange = function () { to.disabled = all.checked; };
    var save = h("button.btn.primary", "Guardar cambios");
    var form = h("form.drawer", { role: "dialog", "aria-modal": "true", oninput: function () { dirty = true; }, onchange: function () { dirty = true; } },
      h("header", who(u.name, "Registrada con " + u.templates + " muestras faciales"), h("button.btn.ghost.icon", { type: "button", "aria-label": "Cerrar", onclick: tryClose }, icon("x"))),
      h("div.scrolly",
        h("h3", "Identidad"), h("div.field-row", h("div", h("label", "Código de empleado"), code), h("div", h("label", "Departamento"), dept)),
        h("label.switch", { style: "margin-top:14px" }, active, h("span", h("b", "Persona activa"), h("span", "Si se desactiva no puede marcar asistencia ni acceder."))),
        h("h3", "Control de acceso"), h("label.switch", access, h("span", h("b", "Permiso de acceso"), h("span", "Además de la biometría, el modo acceso exige este permiso, horario y PIN."))), schedule,
        h("h3", "Segundo factor"), h("label", u.pin ? "Cambiar PIN" : "PIN"), pin, h("p.hint", "No se muestra ni se guarda en claro. Sin PIN la persona no puede usar el modo acceso."),
        u.pin ? h("label.switch", { style: "border:0" }, rm, h("span", h("b", "Quitar el PIN actual"))) : null,
        h("h3", "Zona de riesgo"), h("p.hint", { style: "margin:8px 0 10px" }, "Eliminar borra sus plantillas faciales y su PIN. Los eventos ya registrados se conservan sin su nombre."),
        h("button.btn.danger", { type: "button", onclick: function () { confirmBox("¿Eliminar a " + u.name + "?", "Se borran sus plantillas faciales y su PIN. No se puede deshacer; para volver a darla de alta hay que registrarla en el terminal.", "Eliminar", true).then(function (y) { if (!y) return; api("POST", "/api/user/delete", { id: u.id }).then(function () { close(); toast(u.name + " eliminada"); load(); }).catch(fail); }); } }, "Eliminar persona")),
      h("footer", h("span.grow"), h("button.btn", { type: "button", onclick: tryClose }, "Cancelar"), save));
    form.onsubmit = function (ev) {
      ev.preventDefault();
      var data = { id: u.id, code: code.value, dept: dept.value, days: boxes.filter(function (b) { return b.checked; }).map(function (b) { return b.getAttribute("data-day"); }).join(""), from: from.value || u.from, to: all.checked ? "24:00" : (to.value || u.to), pin: pin.value };
      if (active.checked) data.active = "1"; if (access.checked) data.access = "1"; if (rm.checked) data.remove_pin = "1";
      if (access.checked && !u.pin && !pin.value) toast("Recuerda: sin PIN no podrá usar el modo acceso");
      pin.value = ""; save.disabled = true;
      api("POST", "/api/user", data).then(function () { close(); toast("Cambios guardados"); load(); }).catch(function (e) { save.disabled = false; fail(e); });
    };
    veil.onclick = function (e) { if (e.target === veil) tryClose(); }; veil.appendChild(form); document.body.appendChild(veil); document.addEventListener("keydown", esc); code.focus();
  }
  draw(); load();
}

// ---- Eventos ----
function events(v) {
  var kind = "all", q = "", range = "today", rows = [], total = 0, box = h("div");
  function segment(opts, get, set) { var s = h("div.seg"); opts.forEach(function (o) { s.appendChild(h("button" + (o[0] === get() ? ".on" : ""), { "data-v": o[0], onclick: function () { set(o[0]); Array.prototype.forEach.call(s.children, function (b) { b.className = b.getAttribute("data-v") === get() ? "on" : ""; }); draw(); } }, o[1])); }); return s; }
  v.appendChild(h("div.tools", h("div.search", icon("search"), h("input", { type: "search", placeholder: "Buscar persona o código", "aria-label": "Buscar", oninput: function () { q = this.value.toLowerCase(); draw(); } })),
    segment([["today", "Hoy"], ["week", "7 días"], ["all", "Todo"]], function () { return range; }, function (x) { range = x; }),
    segment([["all", "Todos"], ["ENTRY", "Entradas"], ["EXIT", "Salidas"], ["ACCESS", "Accesos"], ["DENIED", "Rechazos"]], function () { return kind; }, function (x) { kind = x; }),
    h("span.grow"),
    [["csv", "CSV"], ["json", "JSON"], ["odoo", "Odoo"]].map(function (k) { return h("a.btn", { href: "/api/export?kind=" + k[0], title: "Descargar todos los eventos en formato " + k[1] }, icon("down"), k[1]); })));
  v.appendChild(box);
  function day(off) { var d = new Date(Date.now() - off * 864e5); return d.getFullYear() + "-" + ("0" + (d.getMonth() + 1)).slice(-2) + "-" + ("0" + d.getDate()).slice(-2); }
  function draw() {
    var min = range === "today" ? day(0) : range === "week" ? day(6) : "";
    var list = rows.filter(function (e) { return (kind === "all" || e.kind === kind) && (!min || e.time.slice(0, 10) >= min) && (!q || (e.user + " " + e.code).toLowerCase().indexOf(q) >= 0); });
    box.textContent = "";
    if (!list.length) { box.appendChild(h("div.card", h("div.empty", h("b", rows.length ? "Sin eventos con estos filtros" : "Sin eventos todavía"), rows.length ? "Amplía el periodo o cambia el tipo." : "Se registran al marcar en el terminal."))); return; }
    var tb = h("tbody");
    list.forEach(function (e) { var k = KIND[e.kind] || [e.kind, ""]; tb.appendChild(h("tr", h("td.nowrap", e.time.slice(0, 10), " ", h("b", e.time.slice(11))), h("td", badge(k[0], k[1])), h("td", e.user ? who(e.user, e.code) : h("span.muted", "Desconocido")), h("td.hide-sm", MODES[e.mode] || e.mode), h("td", e.ok ? h("span.muted", "Correcto") : e.result))); });
    box.appendChild(h("div.card.scroll", h("table", h("thead", h("tr", h("th", "Fecha y hora"), h("th", "Tipo"), h("th", "Persona"), h("th.hide-sm", "Modo"), h("th", "Resultado"))), tb)));
    box.appendChild(h("p.hint", list.length + " mostrados · " + total + " eventos en el terminal" + (total > rows.length ? " (se cargan los últimos " + rows.length + ")" : "") + ". Las descargas incluyen todos, con códigos e identificadores pero sin nombres ni datos biométricos."));
  }
  api("GET", "/api/events").then(function (j) { rows = j.events; total = j.count; if (page === "events") draw(); }).catch(fail);
}

// ---- Configuración ----
function config(v) {
  api("GET", "/api/state").then(function (st) {
    if (page !== "config") return; state = st; var s = st.settings, stack = h("div.stack"); v.appendChild(stack);
    // mode
    var modes = [["ATTENDANCE", "Asistencia", "Marca entrada y salida con biometría y prueba de vida."], ["ACCESS", "Acceso (piloto)", "Añade gestos, permiso, horario y PIN. No abre ninguna puerta todavía."], ["COMBINED", "Asistencia + acceso", "Una sola pasada: todos marcan asistencia; quien tiene permiso de acceso en horario pasa además gestos y PIN. No abre ninguna puerta todavía."]];
    if (st.lab) modes.push(["LAB", "Laboratorio", "Compara capas biométricas. No registra ni autoriza."]);
    var mopts = h("div.opts"), mbtn = h("button.btn.primary", { disabled: true }, "Aplicar modo"), chosen = st.mode;
    modes.forEach(function (m) { var r = h("input", { type: "radio", name: "mode", value: m[0], checked: st.mode === m[0] }); var o = h("label.opt" + (st.mode === m[0] ? ".on" : ""), r, h("span", h("b", m[1]), h("span", m[2]))); r.onchange = function () { chosen = m[0]; Array.prototype.forEach.call(mopts.children, function (c) { c.className = "opt"; }); o.className = "opt on"; mbtn.disabled = chosen === st.mode; }; mopts.appendChild(o); });
    mbtn.onclick = function () { api("POST", "/api/mode", { mode: chosen }).then(function () { toast("Modo cambiado a " + MODES[chosen]); go("config"); }).catch(fail); };
    stack.appendChild(h("div.card", h("header", h("h2", "Modo de funcionamiento"), h("span", "Actual: " + MODES[st.mode])), h("div.body", mopts), h("div.actions", mbtn)));
    // kiosk
    var on = st.kiosk === "ON", kb;
    if (!st.kiosk_owner) kb = h("div.body", h("div.banner.warn", "No disponible: la app no es propietaria del dispositivo."), h("p.hint", "Se concede una sola vez por cable:"), h("p.mono", { style: "margin-top:6px" }, "adb shell dpm set-device-owner " + st.package + "/lab.gate.KioskAdmin"));
    else kb = [h("div.body", h("div.banner." + (on && st.kiosk_locked ? "ok" : on ? "warn" : "warn"), on ? (st.kiosk_locked ? "Activo: el terminal está bloqueado en pantalla." : "Activo, pero la pantalla no está bloqueada ahora mismo.") : "Apagado: cualquiera puede salir de la app con los botones del teléfono."),
        h("p.muted", "Con el quiosco activo, Inicio, Recientes, Atrás y la barra de estado no sacan de la app, y la app pasa a ser la pantalla de inicio del teléfono.")),
      h("div.actions", h("button.btn" + (on ? ".danger" : ".primary"), { onclick: function () { (on ? confirmBox("¿Desactivar el quiosco?", "Cualquiera con el teléfono en la mano podrá salir de la app.", "Desactivar", true) : Promise.resolve(true)).then(function (y) { if (!y) return; api("POST", "/api/kiosk", { on: on ? "0" : "1" }).then(function () { toast(on ? "Quiosco desactivado" : "Quiosco activado"); setTimeout(function () { go("config"); }, 700); }).catch(fail); }); } }, on ? "Desactivar quiosco" : "Activar quiosco"))];
    stack.appendChild(h("div.card", h("header", h("h2", "Modo quiosco"), h("span", on ? "Activo" : "Apagado")), kb));
    // settings
    var interval = h("input", { type: "number", min: "10", max: "86400", value: s.interval_s }), doubt = h("input", { type: "text", inputmode: "decimal", value: s.doubt });
    function sw(key, title, text) { var i = h("input", { type: "checkbox", checked: s[key], "data-k": key }); return [i, h("label.switch", i, h("span", h("b", title), h("span", text)))]; }
    var pinS = sw("require_pin", "Exigir PIN en modo acceso", "Obligatorio durante el piloto. Sin él, el acceso depende solo de la biometría."), snd = sw("sound", "Señales sonoras", "Un tono breve al aceptar o rechazar.");
    var lab = st.lab ? [sw("show_metrics", "Mostrar métricas en la pantalla del terminal", "FPS, tiempos y puntuaciones. Solo para diagnóstico."), sw("lab_passive", "Laboratorio: vida pasiva", "Capa evaluada en modo laboratorio."), sw("lab_active", "Laboratorio: gestos", "Capa evaluada en modo laboratorio."), sw("lab_identity", "Laboratorio: identidad", "Capa evaluada en modo laboratorio.")] : [];
    var sbtn = h("button.btn.primary", { disabled: true }, "Guardar ajustes"), note = h("span.muted.grow");
    var form = h("form.card", { oninput: function () { sbtn.disabled = false; note.textContent = "Cambios sin guardar"; }, onchange: function () { sbtn.disabled = false; note.textContent = "Cambios sin guardar"; } },
      h("header", h("h2", "Ajustes del terminal")),
      h("div.body", h("div.field-row", h("div", h("label", "Intervalo mínimo entre marcas (segundos)"), interval, h("p.hint", "Una segunda marca antes de ese tiempo no se registra.")),
        h("div", h("label", "Pedir un gesto si la vida pasiva queda bajo"), doubt, h("p.hint", "Entre 0,915 y 1. Con 0 nunca se pide en asistencia."))),
        h("div", { style: "margin-top:16px" }, pinS[1], snd[1], lab.map(function (x) { return x[1]; }))),
      h("div.actions", note, sbtn));
    form.onsubmit = function (ev) { ev.preventDefault(); var d = { interval_s: interval.value, doubt: doubt.value }; [pinS, snd].concat(lab).forEach(function (x) { if (x[0].checked) d[x[0].getAttribute("data-k")] = "1"; });
      api("POST", "/api/settings", d).then(function () { toast("Ajustes guardados"); go("config"); }).catch(fail); };
    stack.appendChild(form);
    // screen, standby and battery
    var sb = h("input", { type: "number", min: "0", max: "3600", value: s.standby_s }), dim = h("input", { type: "number", min: "1", max: "100", value: s.dim }), bright = h("input", { type: "number", min: "0", max: "100", value: s.bright });
    var con = h("input", { type: "checkbox", checked: s.charge_on }), low = h("input", { type: "number", min: "20", max: "90", value: s.charge_low }), high = h("input", { type: "number", min: "23", max: "100", value: s.charge_high }), maxt = h("input", { type: "number", min: "35", max: "50", value: s.charge_temp });
    var ch = st.charge || {}, fresh = ch.fresh === "1", REASON = { desactivado: "Límite desactivado: carga normal", sin_alimentacion: "Sin alimentación: el teléfono está gastando batería", limite_alcanzado: "Carga detenida: se alcanzó el límite", en_reposo: "Carga detenida: batería en reposo", cargando: "Cargando hasta el límite", temperatura: "Carga detenida por temperatura", enfriando: "Carga detenida hasta que se enfríe", limites_no_validos: "Límites no válidos: carga normal" };
    var cstat = !fresh ? h("div.banner.warn", "El controlador de carga no está respondiendo en el teléfono. Los límites se guardan, pero no se aplican hasta instalarlo (necesita root; ver scripts/charge-limit.sh).")
      : h("div.banner." + (ch.plugged === "1" ? "ok" : "warn"), (REASON[ch.reason] || ch.reason) + " · " + ch.level + " % · " + (ch.temp / 10).toFixed(1) + " °C");
    var pbtn = h("button.btn.primary", { disabled: true }, "Guardar"), pnote = h("span.muted.grow");
    var pform = h("form.card", { oninput: function () { pbtn.disabled = false; pnote.textContent = "Cambios sin guardar"; }, onchange: function () { pbtn.disabled = false; pnote.textContent = "Cambios sin guardar"; } },
      h("header", h("h2", "Pantalla, reposo y batería")),
      h("div.body",
        h("div.field-row", h("div", h("label", "Pasar a reposo tras (segundos sin nadie delante)"), sb, h("p.hint", "La pantalla se oscurece y muestra solo la hora; se activa al detectar un rostro o al tocarla. 0 = nunca.")),
          h("div", h("label", "Brillo en reposo (%)"), dim, h("p.hint", "Cuanto más bajo, menos calor y desgaste de pantalla."))),
        h("div.field-row", h("div", h("label", "Brillo en uso (%)"), bright, h("p.hint", "0 = el brillo que tenga el teléfono.")), h("div")),
        h("div", { style: "margin-top:18px" }, cstat),
        h("label.switch", con, h("span", h("b", "Limitar la carga de la batería"), h("span", "Para un terminal siempre enchufado: mantenerla a media carga alarga mucho su vida. Con el límite alcanzado el teléfono se alimenta del cargador y la batería queda en reposo."))),
        h("div.field-row", h("div", h("label", "Reanudar la carga al bajar de (%)"), low), h("div", h("label", "Detener la carga al llegar a (%)"), high)),
        h("div.field-row", h("div", h("label", "Detener la carga si la batería supera (°C)"), maxt, h("p.hint", "Protección por calor, a cualquier nivel.")), h("div"))),
      h("div.actions", pnote, pbtn));
    pform.onsubmit = function (ev) { ev.preventDefault(); var d = { standby_s: sb.value, dim: dim.value, bright: bright.value, charge_low: low.value, charge_high: high.value, charge_temp: maxt.value }; if (con.checked) d.charge_on = "1";
      api("POST", "/api/power", d).then(function () { toast("Guardado"); go("config"); }).catch(fail); };
    stack.appendChild(pform);
    // intercom
    var sp = st.sip || {}, son = h("input", { type: "checkbox", checked: sp.on }), srv = h("input", { type: "text", value: sp.server, placeholder: "192.168.1.10 o pbx.empresa.lan" }), port = h("input", { type: "number", min: "1", max: "65535", value: sp.port }),
      tr = h("div.seg"), trv = sp.transport || "UDP", usr = h("input", { type: "text", value: sp.user, placeholder: "700" }), pw = h("input", { type: "password", autocomplete: "new-password", placeholder: sp.has_password ? "Dejar vacío para conservar la actual" : "Secret de la extensión" }),
      tgt = h("input", { type: "text", inputmode: "tel", value: sp.target, placeholder: "200" }), dc = h("input", { type: "password", inputmode: "numeric", autocomplete: "new-password", maxlength: "8", placeholder: sp.has_code ? "Dejar vacío para conservar el actual" : "Sin código no se abre la puerta" }), clr = h("input", { type: "checkbox" }), mx = h("input", { type: "number", min: "15", max: "600", value: sp.max_s });
    ["UDP", "TCP", "TLS"].forEach(function (x) { tr.appendChild(h("button" + (x === trv ? ".on" : ""), { type: "button", onclick: function () { trv = x; Array.prototype.forEach.call(tr.children, function (b) { b.className = b.textContent === trv ? "on" : ""; }); ibtn.disabled = false; } }, x)); });
    var ibtn = h("button.btn.primary", { disabled: true }, "Guardar"), inote = h("span.muted.grow"), reg = sp.state === "registrado";
    var iform = h("form.card", { oninput: function () { ibtn.disabled = false; inote.textContent = "Cambios sin guardar"; }, onchange: function () { ibtn.disabled = false; inote.textContent = "Cambios sin guardar"; } },
      h("header", h("h2", "Intercomunicador (SIP)"), h("span", h("i.dot" + (reg ? ".ok" : sp.on ? ".bad" : "")), " ", sp.on ? sp.state : "Apagado")),
      h("div.body",
        h("label.switch", son, h("span", h("b", "Activar el intercomunicador"), h("span", "Muestra el botón «Llamar» en el terminal cuando la extensión está registrada. Durante la llamada solo se envía audio: la cámara sigue con el reconocimiento facial y se pueden marcar entradas y salidas."))),
        h("div.field-row", h("div", h("label", "Centralita (FreePBX / Asterisk)"), srv), h("div", h("label", "Puerto"), port)),
        h("label", "Transporte"), tr,
        h("div.field-row", h("div", h("label", "Extensión de este terminal"), usr), h("div", h("label", "Contraseña de la extensión"), pw)),
        h("div.field-row", h("div", h("label", "Extensión a la que llama el botón"), tgt), h("div", h("label", "Duración máxima de la llamada (s)"), mx)),
        h("div.banner.warn", { style: "margin:18px 0 0" }, "Abrir la puerta: todavía no hay ningún mecanismo conectado. Al teclear el código durante la llamada, el terminal solo registra la orden como «puerta simulada»."),
        h("label", "Código de apertura (se teclea en el teléfono que contesta)"), dc, h("p.hint", "De 1 a 8 dígitos. Solo vale en llamadas hechas por el terminal a la extensión indicada; demasiados intentos lo bloquean hasta colgar."),
        sp.has_code ? h("label.switch", { style: "border:0" }, clr, h("span", h("b", "Quitar el código de apertura"))) : null),
      h("div.actions", inote, ibtn));
    iform.onsubmit = function (ev) { ev.preventDefault(); var d = { server: srv.value.trim(), port: port.value, transport: trv, user: usr.value.trim(), password: pw.value, target: tgt.value.trim(), door_code: dc.value, max_s: mx.value }; if (son.checked) d.sip_on = "1"; if (clr.checked) d.clear_code = "1"; pw.value = ""; dc.value = "";
      api("POST", "/api/sip", d).then(function () { toast("Intercomunicador guardado"); setTimeout(function () { go("config"); }, 1500); }).catch(fail); };
    stack.appendChild(iform);
  }).catch(fail);
}

// ---- Auditoría ----
function audit(v) {
  api("GET", "/api/audit").then(function (j) {
    if (page !== "audit") return; var q = "", box = h("div");
    v.appendChild(h("div.banner." + (j.broken_at ? "bad" : "ok"), j.broken_at ? "Historial alterado a partir de la entrada n.º " + j.broken_at + ". Alguien modificó, borró o reordenó registros." : "Historial íntegro: " + j.count + " entradas encadenadas, sin alteraciones."));
    v.appendChild(h("div.tools", h("div.search", icon("search"), h("input", { type: "search", placeholder: "Buscar acción, persona o detalle", "aria-label": "Buscar", oninput: function () { q = this.value.toLowerCase(); draw(); } })))); v.appendChild(box);
    function draw() { var list = j.entries.filter(function (e) { return !q || (e.action + " " + e.target + " " + e.detail).toLowerCase().indexOf(q) >= 0; }); box.textContent = "";
      if (!list.length) { box.appendChild(h("div.card", h("div.empty", h("b", "Sin entradas")))); return; }
      var tb = h("tbody"); list.forEach(function (e) { var web = e.action.indexOf("web_") === 0; tb.appendChild(h("tr", h("td.muted", e.n), h("td.nowrap", e.time), h("td", h("b", e.action.replace(/^web_/, "").replace(/_/g, " ")), " ", badge(web ? "Web" : "Terminal", web ? "acc" : "")), h("td", e.target || h("span.muted", "—")), h("td.muted", e.detail))); });
      box.appendChild(h("div.card.scroll", h("table", h("thead", h("tr", h("th", "N.º"), h("th", "Fecha y hora"), h("th", "Acción"), h("th", "Sobre"), h("th", "Detalle"))), tb))); }
    draw();
  }).catch(fail);
}

// ---- Dispositivo ----
function device(v) {
  api("GET", "/api/state").then(function (st) {
    if (page !== "device") return; var dl = h("dl.kv");
    st.diag.split("\n").forEach(function (line) { var i = line.indexOf(": "); if (i < 0) return; dl.appendChild(h("dt", line.slice(0, i))); dl.appendChild(h("dd", line.slice(i + 2))); });
    v.appendChild(h("div.stack", h("div.card", h("header", h("h2", "Estado del terminal"), h("button.btn.ghost", { onclick: function () { go("device"); } }, "Actualizar")), dl),
      h("p.hint", "El alta facial y la contraseña de administrador solo se gestionan en el propio terminal.")));
  }).catch(fail);
}

$("logo1").appendChild(icon("face")); $("logo2").appendChild(icon("face"));
$("logout").appendChild(icon("logout")); $("logout").appendChild(document.createTextNode("Cerrar sesión"));
$("logout").onclick = function () { api("POST", "/api/logout").then(showLogin, showLogin); };
$("loginForm").onsubmit = function (ev) { ev.preventDefault(); var p = $("password").value; $("password").value = ""; $("loginMsg").textContent = "";
  api("POST", "/api/login", { password: p }).then(function (j) { csrf = j.csrf; return boot(); }).catch(function (e) { $("loginMsg").textContent = e.message; }); };
boot().catch(showLogin);
