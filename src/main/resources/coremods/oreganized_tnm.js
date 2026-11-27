// SPDX-License-Identifier: AGPL-3.0-only
function initializeCoreMod() {
    var ASMAPI = Java.type('net.neoforged.coremod.api.ASMAPI');
    var Opcodes = Java.type('org.objectweb.asm.Opcodes');
    return {
        'oreganized_tnm_body_pose': {
            'target': {'type': 'CLASS', 'name': 'galena.oreganized.plumbum.mixin.client.HumanoidModelMixin'},
            'transformer': function (node) {
                if (ASMAPI.getSystemPropertyFlag('zinzincfix.disabled.visuals.leadTouchMotion') ||
                    !ASMAPI.getSystemPropertyFlag('zinzincfix.mod.touch_n_motion') ||
                    !ASMAPI.getSystemPropertyFlag('zinzincfix.mod.oreganized_plumbum')) return node;
                var replacements = 0;
                for (var i = 0; i < node.methods.size(); i++) {
                    var method = node.methods.get(i);
                    if (method.name !== 'poseRightArm' && method.name !== 'poseLeftArm') continue;
                    var instructions = method.instructions.toArray();
                    for (var j = 0; j < instructions.length; j++) {
                        var insn = instructions[j];
                        if (insn.getOpcode() !== Opcodes.INVOKESTATIC ||
                            insn.owner !== 'galena/oreganized/plumbum/world/block/PushableBlockEntity' ||
                            insn.name !== 'isPushing' || insn.desc !== '(Lnet/minecraft/world/entity/Entity;)Z') continue;
                        insn.owner = 'com/zinzinc/chorefix/compat/OreganizedAnimationCompat';
                        insn.name = 'shouldUsePushingPose';
                        replacements++;
                    }
                }
                if (replacements > 0) ASMAPI.log('INFO', 'ZinZincFix: yielded Oreganized body poses to Touch\'n Motion');
                return node;
            }
        }
    };
}
