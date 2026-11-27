# SPDX-License-Identifier: AGPL-3.0-only
"""Synchronize the Xaero workaround before NeoForge reads fml.toml."""
import argparse
from datetime import datetime, timezone
import os
from pathlib import Path
import shutil
import tempfile
import tomllib
import zipfile

import tomlkit

TARGET = "xaeros_playerposition"
DEPENDENCY = "xaerominimap"
OVERRIDES = [f"-{DEPENDENCY}", f"+{DEPENDENCY}"]


def active_mod_ids(mods):
    """Read IDs from enabled top-level mod jars; disabled files never qualify."""
    if not mods.is_dir():
        raise ValueError(f"Missing mods directory: {mods}")
    ids = set()
    for path in mods.iterdir():
        if not path.is_file() or path.suffix.lower() != ".jar":
            continue
        with zipfile.ZipFile(path) as jar:
            for name in ("META-INF/neoforge.mods.toml", "META-INF/mods.toml"):
                if name in jar.namelist():
                    metadata = tomllib.loads(jar.read(name).decode("utf-8-sig"))
                    ids.update(mod["modId"] for mod in metadata.get("mods", []))
                    break
    return ids


def synchronize(document, ids):
    enabled = {TARGET, DEPENDENCY} <= ids
    table = document.get("dependencyOverrides")
    if table is None:
        if not enabled:
            return False
        table = tomlkit.table()
        document["dependencyOverrides"] = table
    existing = list(table.get(TARGET, []))
    if any(value not in OVERRIDES for value in existing):
        raise ValueError(f"Custom overrides for {TARGET}; merge them manually before synchronization")
    if enabled:
        if existing == OVERRIDES:
            return False
        table[TARGET] = OVERRIDES
    elif TARGET in table:
        del table[TARGET]
    else:
        return False
    return True


def sync_instance(instance, dry_run=False):
    config = instance / "config/fml.toml"
    original = config.read_bytes()
    bom = original.startswith(b"\xef\xbb\xbf")
    document = tomlkit.parse(original.decode("utf-8-sig"))
    switches = instance / "config/zinzincfix-patches.toml"
    if not switches.exists():
        switches = instance / document.get("defaultConfigPath", "defaultconfigs") / switches.name
    automatic = True
    if switches.exists():
        settings = tomllib.loads(switches.read_text(encoding="utf-8-sig"))
        automatic = settings.get("prelaunch", {}).get("xaeroDependency") is not False
    if not automatic and document.get("dependencyOverrides", {}).get(TARGET) != OVERRIDES:
        return
    ids = active_mod_ids(instance / "mods") if automatic else set()
    if not synchronize(document, ids):
        print("Xaero dependency overrides already match enabled mods")
        return
    action = "Enable" if {TARGET, DEPENDENCY} <= ids else "Remove"
    print(f"{action} Xaero dependency overrides: {config}")
    if dry_run:
        return
    output = tomlkit.dumps(document).encode("utf-8")
    if bom:
        output = b"\xef\xbb\xbf" + output
    # Validate serialized output before backing up or replacing the real config.
    tomllib.loads(output.decode("utf-8-sig"))
    stamp = datetime.now(timezone.utc).strftime("%Y%m%dT%H%M%S%fZ")
    backup = config.with_name(f"fml.toml.zinzincfix.{stamp}.bak")
    shutil.copy2(config, backup)
    temporary = None
    try:
        with tempfile.NamedTemporaryFile(dir=config.parent, delete=False) as stream:
            temporary = Path(stream.name)
            stream.write(output)
        os.replace(temporary, config)
    finally:
        if temporary is not None and temporary.exists():
            temporary.unlink()
    print(f"Backup: {backup}")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("instance", type=Path, help="Game instance containing mods/ and config/fml.toml")
    parser.add_argument("--dry-run", action="store_true", help="Show the required change without writing")
    args = parser.parse_args()
    sync_instance(args.instance.resolve(), args.dry_run)
