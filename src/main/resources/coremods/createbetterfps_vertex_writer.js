// SPDX-License-Identifier: AGPL-3.0-only
function initializeCoreMod() {
    var ASMAPI = Java.type('net.neoforged.coremod.api.ASMAPI');
    var Opcodes = Java.type('org.objectweb.asm.Opcodes');
    var writer = 'net/caffeinemc/mods/sodium/api/vertex/buffer/VertexBufferWriter';
    var format = 'Lcom/mojang/blaze3d/vertex/VertexFormat;';
    return {
        'createbetterfps_vertex_writer': {
            'target': {
                'type': 'METHOD',
                'class': 'com.moepus.createbetterfps.renderer.SodiumByteBuffer',
                'methodName': 'flush',
                'methodDesc': '(L' + writer + ';Z' + format + ')V'
            },
            'transformer': function (method) {
                if (!ASMAPI.getSystemPropertyFlag('zinzincfix.compat.createBetterFpsWriter')) return method;
                var instructions = method.instructions.toArray();
                for (var i = 0; i < instructions.length; i++) {
                    var call = instructions[i];
                    if (call.getOpcode() === Opcodes.INVOKEINTERFACE && call.owner === writer &&
                            call.name === 'push' && call.desc === '(Lorg/lwjgl/system/MemoryStack;JI' + format + ')V') {
                        call.name = 'sodium$push';
                    }
                }
                return method;
            }
        }
    };
}
