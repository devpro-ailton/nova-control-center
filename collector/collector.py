#!/usr/bin/env python3
"""Coletor local somente leitura. Sem dependências externas; exporta dados mínimos."""
import argparse
import csv
import datetime as dt
import json
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import time
import urllib.request

# Nomes exatos. Ausência de componentes opcionais não gera alarme.
SERVICES = {
    "nova-webui": True, "nova-n8n": True, "nova-postgres": True,
    "nova-searxng": True, "nova-geo": True,
    "nova-telegram": False, "nova-rag": False,
}
MAX_HTTP = 512 * 1024
DOCKER_PS_FORMAT = '{"Names":{{json .Names}},"State":{{json .State}},"Status":{{json .Status}}}'
DOCKER_STATS_FORMAT = '{"Name":{{json .Name}},"CPUPerc":{{json .CPUPerc}},"MemPerc":{{json .MemPerc}}}'

class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        return None

def run(args, timeout=10):
    try:
        result = subprocess.run(args, capture_output=True, text=True,
                                check=False, timeout=timeout,
                                env={"PATH": "/usr/sbin:/usr/bin:/sbin:/bin", "LANG": "C"})
        return result.stdout if result.returncode == 0 else None
    except (OSError, subprocess.TimeoutExpired, UnicodeError):
        return None

def read_cpu():
    fields = Path("/proc/stat").read_text().splitlines()[0].split()[1:9]
    values = [int(v) for v in fields]
    if len(values) != 8:
        raise ValueError("Formato CPU inesperado")
    return sum(values), values[3] + values[4]

def cpu_percent():
    try:
        total1, idle1 = read_cpu()
        time.sleep(0.3)
        total2, idle2 = read_cpu()
        delta = total2 - total1
        if delta <= 0:
            return None
        return round(max(0, min(100, 100 * (1 - (idle2 - idle1) / delta))), 1)
    except (OSError, ValueError, IndexError):
        return None

def memory_info():
    try:
        mem = {}
        for row in Path("/proc/meminfo").read_text().splitlines():
            key, value = row.split(":", 1)
            if key in ("MemTotal", "MemAvailable"):
                mem[key] = int(value.split()[0]) * 1024
        total = mem["MemTotal"]
        return total, max(0, min(total, total - mem["MemAvailable"]))
    except (OSError, ValueError, KeyError, IndexError):
        return None, None

def host_info():
    total, used = memory_info()
    try:
        disk = shutil.disk_usage("/")
        disk_total, disk_used = disk.total, disk.used
    except OSError:
        disk_total = disk_used = None
    try:
        uptime = int(float(Path("/proc/uptime").read_text().split()[0]))
    except (OSError, ValueError, IndexError):
        uptime = None
    try:
        load = round(os.getloadavg()[0], 2)
    except OSError:
        load = None
    return {"cpuPercent": cpu_percent(), "logicalCpus": os.cpu_count(),
            "memoryTotalBytes": total, "memoryUsedBytes": used,
            "diskTotalBytes": disk_total, "diskUsedBytes": disk_used,
            "uptimeSeconds": uptime, "load1": load}

def safe_number(text):
    try:
        value = float(text.strip().rstrip("%"))
        return value if 0 <= value < float("inf") else None
    except (AttributeError, ValueError):
        return None

def gpu_info():
    result = run(["nvidia-smi", "--query-gpu=index,name,utilization.gpu,memory.used,memory.total,temperature.gpu",
                  "--format=csv,noheader,nounits"], timeout=5)
    if result is None:
        return {"available": False, "devices": []}
    devices = []
    for row in csv.reader(result.splitlines(), skipinitialspace=True):
        if len(row) != 6:
            continue
        idx, name, usage, used, total, temp = row
        devices.append({"index": idx.strip()[:16], "name": name.strip()[:100],
                        "utilizationPercent": safe_number(usage), "memoryUsedMiB": safe_number(used),
                        "memoryTotalMiB": safe_number(total), "temperatureC": safe_number(temp)})
    return {"available": bool(devices), "devices": devices[:16]}

def decode_lines(result):
    items = []
    for line in result.splitlines():
        try:
            obj = json.loads(line)
            if isinstance(obj, dict):
                items.append(obj)
        except json.JSONDecodeError:
            continue
    return items

def docker_info():
    result = run(["docker", "ps", "-a", "--format", DOCKER_PS_FORMAT], timeout=8)
    if result is None:
        return {"available": False, "services": [
            {"name": n, "expected": expected, "status": "UNKNOWN", "health": "unknown",
             "cpuPercent": None, "memoryPercent": None} for n, expected in SERVICES.items()]}
    tracked = {r.get("Names"): r for r in decode_lines(result)
               if r.get("Names") in SERVICES}
    running = [n for n, r in tracked.items() if r.get("State") == "running"]
    stats = {}
    if running:
        raw = run(["docker", "stats", "--no-stream", "--format", DOCKER_STATS_FORMAT, *running], timeout=12)
        if raw is not None:
            stats = {r.get("Name"): r for r in decode_lines(raw) if r.get("Name") in SERVICES}
    services = []
    for name, expected in SERVICES.items():
        item = tracked.get(name)
        health = "none"
        if not item:
            status = "NOT_FOUND"
        else:
            state = item.get("State")
            status = "RUNNING" if state == "running" else "STOPPED"
            desc = str(item.get("Status", "")).lower()
            if "(unhealthy)" in desc: health = "unhealthy"
            elif "(healthy)" in desc: health = "healthy"
            elif "health: starting" in desc: health = "starting"
            if status != "RUNNING": health = "none"
        s = stats.get(name, {})
        services.append({"name": name, "expected": expected, "status": status, "health": health,
                         "cpuPercent": safe_number(s.get("CPUPerc")),
                         "memoryPercent": safe_number(s.get("MemPerc"))})
    return {"available": True, "services": services}

def ollama_result(path):
    try:
        # Ignora proxies do ambiente. URL fixa, sem dados enviados ao serviço.
        opener = urllib.request.build_opener(urllib.request.ProxyHandler({}), NoRedirect())
        with opener.open("http://127.0.0.1:11434" + path, timeout=3) as f:
            raw = f.read(MAX_HTTP + 1)
        if len(raw) > MAX_HTTP:
            return None
        obj = json.loads(raw)
        if not isinstance(obj, dict) or not isinstance(obj.get("models"), list):
            return None
        return obj["models"]
    except (OSError, ValueError, TypeError):
        return None

def ollama_info():
    tags = ollama_result("/api/tags")
    if tags is None:
        return {"available": False, "installedCount": None, "loadedCount": None, "loadedModels": []}
    loaded = ollama_result("/api/ps")
    names = []
    if loaded is not None:
        for item in loaded[:30]:
            if isinstance(item, dict):
                name = item.get("name") or item.get("model")
                if isinstance(name, str):
                    names.append(name[:120])
    return {"available": True, "installedCount": len(tags),
            "loadedCount": len(loaded) if loaded is not None else None, "loadedModels": names}

def now():
    return dt.datetime.now(dt.timezone.utc).isoformat(timespec="seconds").replace("+00:00", "Z")

def collect():
    host = host_info()
    gpu = gpu_info()
    docker = docker_info()
    ollama = ollama_info()
    return {"schemaVersion": 1, "collectedAt": now(), "mode": "LIVE",
            "host": host, "gpu": gpu, "docker": docker, "ollama": ollama}

def demo():
    gib = 1024 ** 3
    return {"schemaVersion": 1, "collectedAt": now(), "mode": "DEMO",
            "host": {"cpuPercent": 28.4, "logicalCpus": 32, "memoryTotalBytes": 64*gib,
                     "memoryUsedBytes": 29*gib, "diskTotalBytes": 1000*gib,
                     "diskUsedBytes": 416*gib, "uptimeSeconds": 79200, "load1": 2.15},
            "gpu": {"available": True, "devices": [{"index": "0", "name": "NVIDIA GeForce RTX 3060",
                        "utilizationPercent": 64, "memoryUsedMiB": 7964, "memoryTotalMiB": 12288,
                        "temperatureC": 62}]},
            "docker": {"available": True, "services": [
                {"name": n, "expected": expected, "status": "RUNNING" if expected else "NOT_FOUND",
                 "health": "healthy" if n in ("nova-webui", "nova-postgres") else "none",
                 "cpuPercent": 2.3 if expected else None, "memoryPercent": 1.5 if expected else None}
                for n, expected in SERVICES.items()]},
            "ollama": {"available": True, "installedCount": 5, "loadedCount": 1,
                       "loadedModels": ["qwen3:8b"]}}

def atomic_write(path, data):
    path = Path(path)
    path.parent.mkdir(parents=True, exist_ok=True)
    fd, tmp = tempfile.mkstemp(prefix=".metrics-", dir=path.parent)
    try:
        with os.fdopen(fd, "w", encoding="utf-8") as output:
            json.dump(data, output, ensure_ascii=False, allow_nan=False, separators=(",", ":"))
            output.write("\n")
            output.flush()
            os.fsync(output.fileno())
        os.chmod(tmp, 0o644)
        os.replace(tmp, path)
    finally:
        if os.path.exists(tmp):
            os.unlink(tmp)

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--output", required=True)
    parser.add_argument("--demo", action="store_true")
    args = parser.parse_args()
    atomic_write(args.output, demo() if args.demo else collect())

if __name__ == "__main__":
    main()
