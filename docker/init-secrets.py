#!/usr/bin/env python3
"""Create local Compose secrets once, without printing or replacing them."""
from pathlib import Path
import os
import secrets

root = Path(__file__).resolve().parent.parent / ".docker-secrets"
root.mkdir(mode=0o700, exist_ok=True)
root.chmod(0o700)
for name in ("db-password", "admin-password", "jwt-secret"):
    path = root / name
    try:
        fd = os.open(path, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600)
    except FileExistsError:
        print(f"{name}: existing file preserved")
        continue
    with os.fdopen(fd, "w") as stream:
        stream.write(secrets.token_urlsafe(48))
    print(f"{name}: created (value not displayed)")
# Compose file secrets are bind mounts; the non-root app must be able to read.
# Directory remains accessible only to its owner on the host.
for name in ("db-password", "admin-password", "jwt-secret"):
    (root / name).chmod(0o644)
