# SPDX-License-Identifier: AGPL-3.0-only
from pathlib import Path
import shutil
import os
import importlib.util
import subprocess
import tempfile
import tomllib
import unittest
import zipfile


ROOT = Path(__file__).resolve().parents[2]
JAR = ROOT / "build/libs/zinzincfix-prelaunch.jar"
JAVA = os.environ.get("PRELAUNCH_TEST_JAVA") or (
    str(Path("C:/Program Files/Java/jdk-21/bin/java.exe"))
    if Path("C:/Program Files/Java/jdk-21/bin/java.exe").is_file() else shutil.which("java"))
TARGET = "xaeros_playerposition"
DEPENDENCY = "xaerominimap"


class PrelaunchTests(unittest.TestCase):
    def invoke(self, instance, expected=0):
        result = subprocess.run([JAVA, "-jar", str(JAR), str(instance), "--sync-only", "--no-dialog"],
                                capture_output=True, text=True, encoding="utf-8", errors="replace")
        self.assertEqual(result.returncode, expected, result.stdout + result.stderr)
        return result

    def jars(self, instance, ids):
        (instance / "mods").mkdir()
        for index, id in enumerate(ids):
            with zipfile.ZipFile(instance / "mods" / f"renamed-{index}.jar", "w") as jar:
                jar.writestr("META-INF/neoforge.mods.toml", f'[[mods]]\nmodId="{id}"\n')

    def test_presence_formats_backup_and_idempotence(self):
        for ids in ([], [TARGET], [DEPENDENCY], [TARGET, DEPENDENCY]):
            for source in (
                'dependencyOverrides={ other=["+keep"] }\n',
                '[dependencyOverrides]\nother=["+keep"]\n',
                'dependencyOverrides.other=["+keep"]\n',
            ):
                with self.subTest(ids=ids, source=source), tempfile.TemporaryDirectory() as directory:
                    instance = Path(directory)
                    self.jars(instance, ids)
                    (instance / "config").mkdir()
                    config = instance / "config/fml.toml"
                    original = ('# keep startup preferences\nversionCheck=false\nmaxThreads=-1\n' + source).encode()
                    config.write_bytes(original)
                    self.invoke(instance)
                    document = tomllib.loads(config.read_text())
                    self.assertEqual(document["dependencyOverrides"]["other"], ["+keep"])
                    self.assertFalse(document["versionCheck"])
                    self.assertEqual(document["maxThreads"], -1)
                    self.assertEqual(TARGET in document["dependencyOverrides"], len(ids) == 2)
                    if len(ids) == 2:
                        self.assertEqual(document["dependencyOverrides"][TARGET], ["-xaerominimap", "+xaerominimap"])
                        self.assertEqual(next((instance / "zinzincfix-backups/prelaunch").iterdir()).read_bytes(), original)
                        self.assertIn("# keep startup preferences", config.read_text())
                    after = config.read_bytes()
                    self.invoke(instance)
                    self.assertEqual(config.read_bytes(), after)

    def test_disable_reenable_and_bom(self):
        with tempfile.TemporaryDirectory() as directory:
            instance = Path(directory)
            self.jars(instance, [TARGET, DEPENDENCY])
            (instance / "config").mkdir()
            config = instance / "config/fml.toml"
            config.write_bytes(b'\xef\xbb\xbfversionCheck=false\r\ndependencyOverrides={}\r\n')
            self.invoke(instance)
            self.assertTrue(config.read_bytes().startswith(b"\xef\xbb\xbf"))
            player = instance / "mods/renamed-0.jar"
            disabled = player.with_suffix(".jar.disabled")
            player.rename(disabled)
            self.invoke(instance)
            self.assertNotIn(TARGET, tomllib.loads(config.read_text(encoding="utf-8-sig"))["dependencyOverrides"])
            disabled.rename(player)
            self.invoke(instance)
            self.assertIn(TARGET, tomllib.loads(config.read_text(encoding="utf-8-sig"))["dependencyOverrides"])

    def test_custom_and_invalid_config_are_not_overwritten(self):
        for content in ('dependencyOverrides={ xaeros_playerposition=["+custom"] }\n', 'invalid="unterminated'):
            with self.subTest(content=content), tempfile.TemporaryDirectory() as directory:
                instance = Path(directory)
                self.jars(instance, [TARGET, DEPENDENCY])
                (instance / "config").mkdir()
                config = instance / "config/fml.toml"
                config.write_text(content)
                self.invoke(instance, 1)
                self.assertEqual(config.read_text(), content)

    def test_xaero_switch_reversible_and_preserves_custom_override(self):
        with tempfile.TemporaryDirectory() as directory:
            instance = Path(directory)
            self.jars(instance, [TARGET, DEPENDENCY])
            config = instance / "config"
            config.mkdir()
            switches = config / "zinzincfix-patches.toml"
            fml = config / "fml.toml"
            self.invoke(instance)
            switches.write_text("[prelaunch]\nxaeroDependency=false\n")
            self.invoke(instance)
            self.assertNotIn(TARGET, tomllib.loads(fml.read_text())["dependencyOverrides"])
            fml.write_text('[dependencyOverrides]\nxaeros_playerposition=["+custom"]\n')
            original = fml.read_bytes()
            self.invoke(instance)
            self.assertEqual(fml.read_bytes(), original)
            fml.write_text("[dependencyOverrides]\n")
            switches.write_text("[prelaunch]\nxaeroDependency=true\n")
            self.invoke(instance)
            self.assertEqual(tomllib.loads(fml.read_text())["dependencyOverrides"][TARGET],
                             ["-xaerominimap", "+xaerominimap"])

    @unittest.skipUnless(os.environ.get("CSL_TEST_JAR"), "Set CSL_TEST_JAR to a CustomSkinLoader Universal jar")
    def test_skin_guard_off_on_off(self):
        with tempfile.TemporaryDirectory() as directory:
            instance = Path(directory)
            (instance / "mods").mkdir()
            (instance / "config").mkdir()
            jar = instance / "mods/skin.jar"
            shutil.copyfile(os.environ["CSL_TEST_JAR"], jar)
            service = "customskinloader/bootstrap/forge/v2/TransformationService.class"
            guard = "com/zinzinc/chorefix/bootstrap/CslStartupGuard.class"
            with zipfile.ZipFile(jar) as archive:
                upstream = {n: archive.read(n) for n in archive.namelist() if n not in (service, guard)}
            for enabled in (False, True, False, False, True):
                switches = instance / "config/zinzincfix-patches.toml"
                switches.write_text(f"[prelaunch]\nskinLoaderGuard={str(enabled).lower()}\n")
                result = subprocess.run([JAVA, "-jar", str(JAR), str(instance), "--no-dialog"],
                                        capture_output=True, text=True, errors="replace")
                self.assertEqual(result.returncode, 0, result.stderr)
                with zipfile.ZipFile(jar) as archive:
                    self.assertEqual(guard in archive.namelist(), enabled)
                    self.assertEqual(b"hasNeoForgeErrors" in archive.read(service), enabled)
                    self.assertEqual({n: archive.read(n) for n in archive.namelist() if n not in (service, guard)}, upstream)

    def test_installer_preserves_existing_command_and_is_idempotent(self):
        spec = importlib.util.spec_from_file_location("installer", ROOT / "tools/install_prelaunch.py")
        installer = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(installer)
        with tempfile.TemporaryDirectory() as directory:
            instance = Path(directory)
            (instance / "kubejs").mkdir()
            (instance / "PCL").mkdir()
            batch = instance / "kubejs/backup_modlist.bat"
            original = b'@echo off\r\nsetlocal\r\necho keep-backup-work\r\nendlocal\r\n'
            batch.write_bytes(original)
            setup = instance / "PCL/Setup.ini"
            setup.write_bytes(b'VersionAdvanceRun:"backup_modlist.bat"\r\nVersionAdvanceRunWait:False\r\nOther:keep\r\n')
            installer.install(instance, JAR, Path(JAVA))
            self.assertIn(b'echo keep-backup-work', batch.read_bytes())
            self.assertIn(b'Other:keep', setup.read_bytes())
            self.assertIn(b'VersionAdvanceRunWait:True', setup.read_bytes())
            self.assertIn(b'{java}java.exe', setup.read_bytes())
            before_batch, before_setup = batch.read_bytes(), setup.read_bytes()
            installer.install(instance, JAR, Path(JAVA))
            self.assertEqual(batch.read_bytes(), before_batch)
            self.assertEqual(setup.read_bytes(), before_setup)
            backups = list((instance / 'zinzincfix-backups/prelaunch').iterdir())
            self.assertEqual(len(backups), 1)
            self.assertEqual((backups[0] / 'backup_modlist.bat').read_bytes(), original)


if __name__ == "__main__":
    unittest.main()
