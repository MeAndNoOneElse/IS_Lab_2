#!/usr/bin/env python3
"""Opt-in smoke tests for THIS Compose DB only. Keeps uniquely named test data."""
from pathlib import Path
from http.cookiejar import CookieJar
import json
import os
import subprocess
import urllib.parse
import urllib.request
import uuid

ROOT = Path(__file__).resolve().parent.parent
BASE = os.environ.get("SMOKE_BASE_URL", "http://127.0.0.1:45630")
TAG = "Проба" + uuid.uuid4().hex[:8].translate(str.maketrans("0123456789", "ghijklmnop"))
CITY = TAG + " City"
RING = TAG + " Ring"


def client():
    return urllib.request.build_opener(urllib.request.HTTPCookieProcessor(CookieJar()))


def sql(query):
    result = subprocess.run(
        ["docker", "compose", "--env-file", "/dev/null", "exec", "-T", "db",
         "psql", "-U", "lab2", "-d", "is_labs", "-At", "-v", "ON_ERROR_STOP=1", "-c", query],
        cwd=ROOT, check=True, capture_output=True, text=True)
    return result.stdout.strip()


def creature(suffix, **extra):
    return dict(name=TAG + suffix, age=1, attackLevel=1, coordinates=dict(x=1, y=2), **extra)


browser = client()
assert browser.open(BASE + "/import", timeout=15).url.endswith("/login")
weak = client()
with weak.open(BASE + "/perform_login", urllib.parse.urlencode(
        dict(username="admin", password="admin")).encode(), timeout=15) as response:
    assert "/login?error" in response.url, "Default admin password must not work"
password = (ROOT / ".docker-secrets/admin-password").read_text().strip()
username = os.environ.get("APP_BOOTSTRAP_USERNAME", "admin")
with browser.open(BASE + "/perform_login", urllib.parse.urlencode(
        dict(username=username, password=password)).encode(), timeout=15) as response:
    assert "/login" not in response.url, "Configured administrator login failed"
print("PASS: protected page, default password rejected, configured admin authenticated")


def upload(suffix, rows, expected):
    boundary = "Smoke" + uuid.uuid4().hex
    filename = TAG + suffix + ".json"
    data = (
        f"--{boundary}\r\nContent-Disposition: form-data; name=\"file\"; filename=\"{filename}\"\r\n"
        "Content-Type: application/json\r\n\r\n" + json.dumps(rows, ensure_ascii=False)
        + f"\r\n--{boundary}--\r\n"
    ).encode()
    request = urllib.request.Request(BASE + "/import", data=data,
                                    headers={"Content-Type": "multipart/form-data; boundary=" + boundary})
    with browser.open(request, timeout=30) as response:
        assert response.status == 200
        page = response.read().decode()
        assert ("Импорт завершён успешно" in page) == (expected == "SUCCESS")
    actual = sql(f"SELECT status || ':' || imported_count FROM s465029.import_history WHERE filename='{filename}'")
    count = len(rows) if expected == "SUCCESS" else 0
    assert actual == f"{expected}:{count}", f"{suffix}: unexpected history state {actual}"
    print(f"PASS: {suffix}: {actual}")


upload("minimal", [creature("Minimal")], "SUCCESS")
upload("new-reuse", [
    creature("New", creatureLocation=dict(name=CITY, area=2, population=4, governor="ELF",
                                         capital=False, populationDensity=2, establishmentDate="2000-01-02"),
             ring=dict(name=RING, power=7)),
    creature("Reuse", creatureLocation=dict(name=CITY), ring=dict(name=RING))
], "SUCCESS")
assert sql(f"SELECT count(*) FROM s465029.magic_city WHERE name='{CITY}'") == "1"
assert sql(f"SELECT count(DISTINCT ring_id) FROM s465029.book_creature WHERE name IN ('{TAG}New','{TAG}Reuse')") == "1"
upload("rollback", [
    creature("RollbackA", creatureLocation=dict(name=CITY, population=99, establishmentDate=None),
             ring=dict(name=RING, power=None)),
    creature("RollbackB", creatureLocation=dict(name=CITY + " Missing"))
], "FAILED")
assert sql(f"SELECT population FROM s465029.magic_city WHERE name='{CITY}'") == "4"
assert sql(f"SELECT power FROM s465029.ring WHERE name='{RING}'") == "7"
assert sql(f"SELECT count(*) FROM s465029.book_creature WHERE name LIKE '{TAG}Rollback%'") == "0"
upload("null-optionals", [creature("Nulls", creatureType=None, defenseLevel=None,
                                 creatureLocation=dict(name=CITY, establishmentDate=None),
                                 ring=dict(name=RING, power=None))], "SUCCESS")
assert sql(f"SELECT establishment_date IS NULL FROM s465029.magic_city WHERE name='{CITY}'") == "t"
assert sql(f"SELECT power IS NULL FROM s465029.ring WHERE name='{RING}'") == "t"
upload("old-id", [creature("OldId", ringId=None)], "FAILED")
upload("missing-required", [dict(name=TAG + "Missing", age=1, attackLevel=1)], "FAILED")
upload("creation-date", [creature("Date", creationDate=None)], "FAILED")
assert sql(f"SELECT count(*) FROM s465029.book_creature WHERE name LIKE '{TAG}%'") == "4"
with browser.open(BASE + "/import/history", timeout=15) as response:
    assert TAG in response.read().decode()
print("PASS: DB rollback, optional clear, same-object reuse and rendered history")
print("Test rows retained in the Compose DB with prefix:", TAG)
