#!/usr/bin/env python3
"""Demo of the terminal's web administration panel, with made-up data, no phone needed.

Serves the real panel files (phase5/src/main/assets/web) and answers its API with fictitious people, events and
device readings. Plain HTTP on 127.0.0.1 only; the real terminal serves the same panel over HTTPS.

    python3 examples/demo-panel/demo_server.py      # then open http://127.0.0.1:8765  (password: demo-1234)
"""
import datetime, http.server, json, os, urllib.parse

WEB = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "phase5", "src", "main", "assets", "web")
PASSWORD = "demo-1234"
TODAY = datetime.date.today().isoformat()

state = {
    "logged": False, "mode": "COMBINED", "kiosk": "ON",
    "users": [
        {"id": "u1", "name": "Ana Martínez", "code": "E07", "dept": "Administración", "active": True, "access": True, "days": "LMXJV", "from": "07:00", "to": "19:00", "pin": True, "templates": 5, "created": 1},
        {"id": "u2", "name": "Luis Peña", "code": "E12", "dept": "Almacén", "active": True, "access": False, "days": "LMXJVS", "from": "08:00", "to": "18:00", "pin": False, "templates": 5, "created": 1},
        {"id": "u3", "name": "Carmen Díaz", "code": "E15", "dept": "Ventas", "active": False, "access": False, "days": "LMXJV", "from": "08:00", "to": "18:00", "pin": False, "templates": 5, "created": 1},
    ],
    "settings": {"interval_s": 60, "doubt": 0.97, "require_pin": True, "sound": True, "show_metrics": False, "lab_passive": True, "lab_active": True,
                 "lab_identity": True, "standby_s": 60, "dim": 3, "bright": 0, "charge_on": True, "charge_low": 45, "charge_high": 50, "charge_temp": 42},
    "sip": {"on": True, "server": "192.168.1.10", "port": 5060, "transport": "UDP", "user": "700", "target": "200", "max_s": 120,
            "has_password": True, "has_code": True, "state": "registrado"},
}
EVENTS = [
    {"id": 6, "time": TODAY + " 08:14:03", "kind": "ACCESS", "mode": "COMBINED", "ok": True, "result": "", "user": "Ana Martínez", "code": "E07"},
    {"id": 5, "time": TODAY + " 08:14:01", "kind": "ENTRY", "mode": "COMBINED", "ok": True, "result": "", "user": "Ana Martínez", "code": "E07"},
    {"id": 4, "time": TODAY + " 08:05:02", "kind": "ENTRY", "mode": "COMBINED", "ok": True, "result": "", "user": "Luis Peña", "code": "E12"},
    {"id": 3, "time": TODAY + " 07:40:00", "kind": "DENIED", "mode": "COMBINED", "ok": False, "result": "persona no registrada", "user": "", "code": ""},
    {"id": 2, "time": TODAY + " 07:31:12", "kind": "DOOR", "mode": "COMBINED", "ok": True, "result": "simulada", "user": "", "code": ""},
]
DEVICE = {"plugged": True, "battery": 50, "temp_c": 31.6, "thermal": 0, "free_mb": 1480, "low_memory": False, "last_error": "ninguno", "audit_ok": True, "audit_count": 24,
          "health": {"source": "cargador de pared", "status": "sin cargar (enchufado)", "battery_health": "buena", "voltage_mv": 3871, "current_ma": 0,
                     "wifi": True, "wifi_dbm": -54, "wifi_mbps": 72, "ip": "192.168.1.50", "ram_total_mb": 2788, "ram_free_mb": 1480, "app_mb": 61,
                     "cores": 8, "app_cpu_pct": 14, "cpu_pct": 27, "cpu_temp_c": 44.5, "storage_free_mb": 38210, "storage_total_mb": 57000,
                     "uptime_h": 76.2, "app_uptime_h": 20.5, "charge_limit": True, "charge_low": 45, "charge_high": 50, "charge_agent": True,
                     "sip": "registrado", "in_call": False, "standby_s": 60, "last_event": TODAY + " 08:14:03", "camera_ok": True}}
AUDIT = [{"n": 3, "time": TODAY + " 07:02:11", "action": "web_modo", "target": "", "detail": "asistencia → asistencia + acceso · desde 192.168.1.20"},
         {"n": 2, "time": TODAY + " 07:01:40", "action": "web_usuario_editado", "target": "Ana Martínez", "detail": "acceso: no→sí; PIN creado · desde 192.168.1.20"},
         {"n": 1, "time": TODAY + " 07:00:02", "action": "web_entrada", "target": "", "detail": "desde 192.168.1.20"}]
DIAG = "Versión: demo\nModo: asistencia + acceso\nUsuarios: 3\nAuditoría: 24 (cadena íntegra)\nÚltimo error: ninguno"


class Handler(http.server.BaseHTTPRequestHandler):
    def log_message(self, *a): pass

    def send(self, code, body, ctype="application/json"):
        b = body if isinstance(body, bytes) else json.dumps(body).encode()
        self.send_response(code); self.send_header("Content-Type", ctype); self.send_header("Content-Length", str(len(b)))
        self.send_header("Content-Security-Policy", "default-src 'none'; script-src 'self'; style-src 'self'; connect-src 'self'; form-action 'self'")
        self.end_headers(); self.wfile.write(b)

    def do_GET(self):
        p = self.path.split("?")[0]
        files = {"/": ("index.html", "text/html; charset=utf-8"), "/app.js": ("app.js", "text/javascript"), "/app.css": ("app.css", "text/css")}
        if p in files:
            name, ctype = files[p]
            with open(os.path.join(WEB, name), "rb") as f: return self.send(200, f.read(), ctype)
        if not state["logged"]: return self.send(401, {"error": "sin_sesion"})
        s = state
        if p == "/api/state":
            return self.send(200, {"csrf": "demo", "version": "demo", "lab": False, "mode": s["mode"], "users": len(s["users"]), "kiosk": s["kiosk"], "kiosk_owner": True,
                                   "kiosk_locked": s["kiosk"] == "ON", "package": "lab.gate", "diag": DIAG, "settings": s["settings"], "sip": s["sip"],
                                   "charge": {"fresh": "1", "level": "50", "plugged": "1", "temp": "316", "reason": "limite_alcanzado", "call": "0"}})
        if p == "/api/summary":
            dev = dict(DEVICE, kiosk=s["kiosk"], locked=s["kiosk"] == "ON", mode=s["mode"])
            return self.send(200, {"time": TODAY + " 08:20:00", "users": len(s["users"]), "events_total": 128,
                                   "today": {"entries": 9, "exits": 2, "access": 4, "denied": 1, "hours": [0] * 6 + [1, 6, 4, 1] + [0] * 14},
                                   "present": [{"name": "Ana Martínez", "code": "E07", "dept": "Administración", "since": "08:14"},
                                               {"name": "Luis Peña", "code": "E12", "dept": "Almacén", "since": "08:05"}],
                                   "recent": EVENTS, "device": dev})
        if p == "/api/users": return self.send(200, {"users": s["users"]})
        if p == "/api/events": return self.send(200, {"count": len(EVENTS), "events": EVENTS})
        if p == "/api/audit": return self.send(200, {"count": len(AUDIT), "broken_at": None, "entries": AUDIT})
        self.send(404, {"error": "no_existe"})

    def do_POST(self):
        n = int(self.headers.get("Content-Length", 0)); f = dict(urllib.parse.parse_qsl(self.rfile.read(n).decode(), keep_blank_values=True)); p = self.path
        if p == "/api/login":
            if f.get("password") == PASSWORD: state["logged"] = True; return self.send(200, {"csrf": "demo"})
            return self.send(401, {"error": "incorrecta"})
        if not state["logged"]: return self.send(401, {"error": "sin_sesion"})
        if p == "/api/logout": state["logged"] = False
        elif p == "/api/mode": state["mode"] = f.get("mode", state["mode"])
        elif p == "/api/kiosk": state["kiosk"] = "ON" if f.get("on") == "1" else "OFF"; return self.send(200, {"kiosk": state["kiosk"]})
        elif p == "/api/user/delete": state["users"] = [u for u in state["users"] if u["id"] != f.get("id")]
        return self.send(200, {})  # other changes are accepted and not kept: this is a demo


if __name__ == "__main__":
    print("Panel de demostración en http://127.0.0.1:8765  (contraseña: %s)" % PASSWORD)
    http.server.ThreadingHTTPServer(("127.0.0.1", 8765), Handler).serve_forever()
