// SPDX-License-Identifier: AGPL-3.0-only
function initializeCoreMod() {
    var ASMAPI = Java.type('net.neoforged.coremod.api.ASMAPI');
    var Opcodes = Java.type('org.objectweb.asm.Opcodes');
    var injectDesc = 'Lorg/spongepowered/asm/mixin/injection/Inject;';
    var quad = 'net/caffeinemc/mods/sodium/client/model/quad/ModelQuadView';
    var oldTexV = 'L' + quad + ';getTexV(I)F';
    var newTexV = 'L' + quad + ';sodium$getTexV(I)F';

    function countValue(value, expected) {
        if (value === null || value === undefined) return 0;
        if (value === expected) return 1;
        if (value instanceof Java.type('java.util.List')) {
            return countValues(value, expected);
        }
        // Nested @At is an AnnotationNode. Avoid naming that class in the
        // coremod sandbox; read its public values list instead.
        if (typeof value.values !== 'undefined' && value.values !== null) {
            return countValues(value.values, expected);
        }
        return 0;
    }

    function countValues(values, expected) {
        var count = 0;
        for (var i = 0; i < values.size(); i++) count += countValue(values.get(i), expected);
        return count;
    }

    function replaceValue(value, expected, replacement) {
        if (value === expected) return replacement;
        if (value instanceof Java.type('java.util.List')) {
            replaceValues(value, expected, replacement);
        } else if (typeof value.values !== 'undefined' && value.values !== null) {
            replaceValues(value.values, expected, replacement);
        }
        return value;
    }

    function replaceValues(values, expected, replacement) {
        for (var i = 0; i < values.size(); i++) {
            if (values.get(i) === expected) values.set(i, replacement);
            else replaceValue(values.get(i), expected, replacement);
        }
    }

    function injectAnnotations(method) {
        var annotations = [];
        var lists = [method.visibleAnnotations, method.invisibleAnnotations];
        for (var l = 0; l < lists.length; l++) {
            if (lists[l] === null) continue;
            for (var i = 0; i < lists[l].size(); i++) {
                if (lists[l].get(i).desc === injectDesc) annotations.push(lists[l].get(i));
            }
        }
        return annotations;
    }

    return {
        'veil_sodium_quad_api': {
            'target': {'type': 'CLASS', 'name': 'foundry.veil.forge.mixin.compat.sodium.DefaultFluidRendererMixin'},
            'transformer': function (node) {
                if (!ASMAPI.getSystemPropertyFlag('zinzincfix.mod.veil') ||
                    !ASMAPI.getSystemPropertyFlag('zinzincfix.compat.sodiumQuadRename')) return node;

                var method = null;
                for (var i = 0; i < node.methods.size(); i++) {
                    if (node.methods.get(i).name === 'bufferNormal') {
                        method = node.methods.get(i);
                        break;
                    }
                }
                if (method === null) return node;

                // Count first so a partially matching layout is never changed.
                var targetCount = 0;
                var annotations = injectAnnotations(method);
                for (var a = 0; a < annotations.length; a++) targetCount += countValues(annotations[a].values, oldTexV);
                var callbackCount = 0;
                var instructions = method.instructions.toArray();
                for (var j = 0; j < instructions.length; j++) {
                    var insn = instructions[j];
                    if (insn.getOpcode() === Opcodes.INVOKEINTERFACE && insn.owner === quad &&
                        insn.name === 'getFaceNormal' && insn.desc === '()I') callbackCount++;
                }
                if (targetCount !== 1 || callbackCount !== 1) {
                    ASMAPI.log('INFO', 'ZinZincFix: Veil Sodium quad signature changed; no compatible injection found');
                    return node;
                }

                for (var a = 0; a < annotations.length; a++) {
                    replaceValues(annotations[a].values, oldTexV, newTexV);
                }
                for (var j = 0; j < instructions.length; j++) {
                    var insn = instructions[j];
                    if (insn.getOpcode() === Opcodes.INVOKEINTERFACE && insn.owner === quad &&
                        insn.name === 'getFaceNormal' && insn.desc === '()I') {
                        insn.name = 'sodium$getFaceNormal';
                    }
                }
                ASMAPI.log('INFO', 'ZinZincFix: adapted Veil fluid normal injection to Sodium 0.8.14 ModelQuadView');
                return node;
            }
        }
    };
}
