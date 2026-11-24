# SPDX-License-Identifier: AGPL-3.0-only
import importlib.util
from pathlib import Path
import tempfile
import unittest
import zipfile

import tomlkit

spec = importlib.util.spec_from_file_location("xaero_sync", Path(__file__).parents[2] / "tools/sync_xaero_dependency.py")
sync = importlib.util.module_from_spec(spec)
spec.loader.exec_module(sync)


class XaeroDependencyTests(unittest.TestCase):
    def test_presence_combinations_and_config_formats(self):
        for source in (
            'dependencyOverrides = { xaeros_playerposition = ["-xaerominimap", "+xaerominimap"], other = ["+keep"] }\n',
            '[dependencyOverrides]\nxaeros_playerposition = ["-xaerominimap", "+xaerominimap"]\nother = ["+keep"]\n',
            'dependencyOverrides.xaeros_playerposition = ["-xaerominimap", "+xaerominimap"]\ndependencyOverrides.other = ["+keep"]\n',
        ):
            for ids in (set(), {sync.TARGET}, {sync.DEPENDENCY}, {sync.TARGET, sync.DEPENDENCY}):
                with self.subTest(source=source, ids=ids):
                    document = tomlkit.parse('# preserve me\nversionCheck = false\n' + source)
                    sync.synchronize(document, ids)
                    self.assertEqual(sync.TARGET in document['dependencyOverrides'], len(ids) == 2)
                    self.assertEqual(document['dependencyOverrides']['other'], ['+keep'])
                    self.assertFalse(document['versionCheck'])
                    self.assertIn('# preserve me', tomlkit.dumps(document))
                    self.assertFalse(sync.synchronize(document, ids))

    def test_enable_empty_config(self):
        for source in ('versionCheck = false\n', 'dependencyOverrides = {}\n'):
            document = tomlkit.parse(source)
            self.assertTrue(sync.synchronize(document, {sync.TARGET, sync.DEPENDENCY}))
            self.assertEqual(document['dependencyOverrides'][sync.TARGET], sync.OVERRIDES)

    def test_disabled_jar_and_metadata_id(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            for name, id in [('renamed.jar', sync.DEPENDENCY), ('player.jar.disabled', sync.TARGET), ('xaeros_playerposition.jar', 'unrelated')]:
                with zipfile.ZipFile(root / name, 'w') as jar:
                    jar.writestr('META-INF/neoforge.mods.toml', f'[[mods]]\nmodId="{id}"\n')
            self.assertEqual(sync.active_mod_ids(root), {sync.DEPENDENCY, 'unrelated'})

    def test_custom_target_overrides_are_preserved(self):
        document = tomlkit.parse('[dependencyOverrides]\nxaeros_playerposition=["+custom"]\n')
        original = tomlkit.dumps(document)
        with self.assertRaises(ValueError):
            sync.synchronize(document, set())
        self.assertEqual(tomlkit.dumps(document), original)


if __name__ == '__main__':
    unittest.main()
