# SPDX-License-Identifier: AGPL-3.0-only
"""Install the prelaunch helper into a PCL instance's existing backup launch command."""
import argparse
from datetime import datetime, timezone
from pathlib import Path
import shutil
import os
import tempfile


BEGIN = b"rem BEGIN ZINZINCFIX PRELAUNCH"
END = b"rem END ZINZINCFIX PRELAUNCH"


def replace(path, content):
    with tempfile.NamedTemporaryFile(dir=path.parent, delete=False) as stream:
        temporary = Path(stream.name)
        stream.write(content)
    try:
        os.replace(temporary, path)
    finally:
        temporary.unlink(missing_ok=True)


def install(instance, jar, fallback_java):
    instance = instance.resolve()
    batch = instance / "kubejs/backup_modlist.bat"
    setup = instance / "PCL/Setup.ini"
    original_batch, original_setup = batch.read_bytes(), setup.read_bytes()
    lines = original_setup.splitlines(keepends=True)
    command = next((line for line in lines if line.startswith(b"VersionAdvanceRun:")), None)
    if command is None or b"backup_modlist.bat" not in command:
        raise ValueError("PCL's active version launch command does not reference backup_modlist.bat")
    if not jar.is_file() or not fallback_java.is_file():
        raise ValueError("Missing compiled helper or fallback Java executable")
    directory = instance / "kubejs/zinzincfix"
    directory.mkdir(parents=True, exist_ok=True)
    (instance / "logs").mkdir(exist_ok=True)
    target = directory / "zinzincfix-prelaunch.jar"
    body = original_batch
    if BEGIN in body:
        begin, end = body.index(BEGIN), body.index(END) + len(END)
        while body[end:end + 1] in (b"\r", b"\n"):
            end += 1
        body = body[:begin] + body[end:]
    newline = b"\r\n" if b"\r\n" in body else b"\n"
    # This command is added to the existing batch, preserving its backup work.
    block = newline.join([
        BEGIN,
        b'set "zinzincfixJava=%~1"',
        b'if not exist "%zinzincfixJava%" set "zinzincfixJava=' + str(fallback_java.resolve()).encode("utf-8") + b'"',
        b'"%zinzincfixJava%" -Dfile.encoding=UTF-8 -jar "%~dp0zinzincfix\\zinzincfix-prelaunch.jar" "%~dp0.." > "%~dp0..\\logs\\zinzincfix-prelaunch.log" 2>&1',
        b'if errorlevel 1 exit /b 1',
        END,
        b"",
    ])
    position = body.lower().rfind(b"endlocal")
    if position < 0:
        position = len(body)
        if not body.endswith(newline):
            body += newline
            position = len(body)
    output_batch = body[:position] + block + body[position:]
    for index, line in enumerate(lines):
        ending = b"\r\n" if line.endswith(b"\r\n") else b"\n"
        if line.startswith(b"VersionAdvanceRun:") and b"{java}java.exe" not in line:
            lines[index] = line.rstrip(b"\r\n") + b' "{java}java.exe"' + ending
        elif line.startswith(b"VersionAdvanceRunWait:"):
            lines[index] = b"VersionAdvanceRunWait:True" + ending
    if not any(line.startswith(b"VersionAdvanceRunWait:") for line in lines):
        lines.append(b"VersionAdvanceRunWait:True\r\n")
    output_setup = b"".join(lines)
    changed = output_batch != original_batch or output_setup != original_setup or not target.is_file() or target.read_bytes() != jar.read_bytes()
    if not changed:
        print("Prelaunch helper is already installed")
        return
    backup = instance / "zinzincfix-backups/prelaunch" / datetime.now(timezone.utc).strftime("install-%Y%m%dT%H%M%S%fZ")
    backup.mkdir(parents=True)
    shutil.copy2(batch, backup / batch.name)
    shutil.copy2(setup, backup / setup.name)
    if target.is_file():
        shutil.copy2(target, backup / target.name)
    replace(target, jar.read_bytes())
    replace(batch, output_batch)
    replace(setup, output_setup)
    print(f"Installed: {target}\nBackup: {backup}")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("instance", type=Path)
    parser.add_argument("--jar", type=Path, default=Path(__file__).resolve().parents[1] / "build/libs/zinzincfix-prelaunch.jar")
    parser.add_argument("--java", type=Path, required=True, help="Fallback Java 21+; PCL normally supplies its selected Java")
    args = parser.parse_args()
    install(args.instance, args.jar, args.java)
