// SPDX-License-Identifier: AGPL-3.0-only
function initializeCoreMod() {
    var ASMAPI = Java.type('net.neoforged.coremod.api.ASMAPI');
    var Opcodes = Java.type('org.objectweb.asm.Opcodes');
    var MethodInsnNode = Java.type('org.objectweb.asm.tree.MethodInsnNode');

    return {
        'timescalelib_emf_entity_guard': {
            'target': {'type': 'CLASS', 'name': 'com.xm666.timescalelib.mixin.entity_model_features.TickDeltaMixin'},
            'transformer': function (node) {
                if (ASMAPI.getSystemPropertyFlag('zinzincfix.disabled.visuals.timeScaleEmf') ||
                    !ASMAPI.getSystemPropertyFlag('zinzincfix.mod.timescalelib') ||
                    !ASMAPI.getSystemPropertyFlag('zinzincfix.mod.entity_model_features')) return node;
                var replacements = 0;
                for (var i = 0; i < node.methods.size(); i++) {
                    var method = node.methods.get(i);
                    if (method.name !== 'wrapPartialTick') continue;
                    var instructions = method.instructions.toArray();
                    for (var j = 0; j < instructions.length; j++) {
                        var insn = instructions[j];
                        if (insn.getOpcode() !== Opcodes.CHECKCAST || insn.desc !== 'net/minecraft/world/entity/Entity') continue;
                        var previous = insn.getPrevious();
                        if (previous == null || previous.getOpcode() !== Opcodes.INVOKESTATIC ||
                            previous.owner !== node.name || previous.name !== 'emfEntity' ||
                            previous.desc !== '()Ltraben/entity_model_features/utils/EMFEntity;') continue;
                        method.instructions.set(insn, new MethodInsnNode(Opcodes.INVOKESTATIC,
                            'com/zinzinc/chorefix/client/TimeScaleEmfCompat', 'entityOrNull',
                            '(Ljava/lang/Object;)Lnet/minecraft/world/entity/Entity;', false));
                        replacements++;
                    }
                }
                if (replacements > 0)
                    ASMAPI.log('INFO', 'ZinZincFix: guarded TimeScaleLib EMF block-entity partial ticks');
                return node;
            }
        }
    };
}
