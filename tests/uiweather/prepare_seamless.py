# SPDX-License-Identifier: AGPL-3.0-only
"""Adapt only a compiler-generated lambda selector for NeoForge's dev artifact.

The original production JAR targets a vanilla-compiled synthetic lambda. The
dev runtime recompiles that method with a different name and capture order.
All exit/capture bytecode and other JAR entries remain unchanged.
"""
import struct
import sys
import zipfile
from pathlib import Path

source, target = map(Path, sys.argv[1:])
entry = 'com/minenash/seamless_loading_screen/mixin/LevelLoadingScreenMixin.class'
old = b'lambda$renderChunks$0(ILnet/minecraft/client/gui/GuiGraphics;IIIIILnet/minecraft/server/level/progress/StoringChunkProgressListener;III)V'
new = b'lambda$renderChunks$1'


def adapt(data):
    count = struct.unpack_from('>H', data, 8)[0]
    cursor, index, matches = 10, 1, 0
    output = bytearray(data[:10])
    sizes = {3: 4, 4: 4, 5: 8, 6: 8, 7: 2, 8: 2, 9: 4, 10: 4, 11: 4,
             12: 4, 15: 3, 16: 2, 17: 4, 18: 4, 19: 2, 20: 2}
    while index < count:
        start = cursor
        tag = data[cursor]
        cursor += 1
        if tag == 1:
            length = struct.unpack_from('>H', data, cursor)[0]
            value = data[cursor + 2:cursor + 2 + length]
            cursor += 2 + length
            if value == old:
                output += bytes([tag]) + struct.pack('>H', len(new)) + new
                matches += 1
            else:
                output += data[start:cursor]
        else:
            cursor += sizes[tag]
            output += data[start:cursor]
            if tag in (5, 6): index += 1
        index += 1
    assert matches == 1, f'Unexpected lambda selector count: {matches}'
    return output + data[cursor:]


target.parent.mkdir(parents=True, exist_ok=True)
with zipfile.ZipFile(source) as src, zipfile.ZipFile(target, 'w') as dst:
    for info in src.infolist():
        data = src.read(info)
        dst.writestr(info, adapt(data) if info.filename == entry else data)
