// SPDX-License-Identifier: AGPL-3.0-only
function initializeCoreMod() {
    var ASMAPI = Java.type('net.neoforged.coremod.api.ASMAPI');
    var Opcodes = Java.type('org.objectweb.asm.Opcodes');
    var InsnList = Java.type('org.objectweb.asm.tree.InsnList');
    var VarInsnNode = Java.type('org.objectweb.asm.tree.VarInsnNode');
    var FieldInsnNode = Java.type('org.objectweb.asm.tree.FieldInsnNode');
    var MethodInsnNode = Java.type('org.objectweb.asm.tree.MethodInsnNode');
    var memory = 'me/cortex/voxy/common/util/MemoryBuffer';
    var helper = 'com/zinzinc/chorefix/compat/VoxyRequestBatches';

    function previousCode(instruction) {
        if (instruction === null) return null;
        do { instruction = instruction.getPrevious(); }
        while (instruction !== null && instruction.getOpcode() < 0);
        return instruction;
    }

    function codeAfter(instruction, count) {
        var result = [];
        while (result.length < count && (instruction = instruction.getNext()) !== null) {
            if (instruction.getOpcode() >= 0) result.push(instruction);
        }
        return result;
    }

    return {
        'voxy_request_batches': {
            'target': {
                'type': 'METHOD',
                'class': 'me.cortex.voxy.client.core.rendering.hierachical.AsyncNodeManager',
                'methodName': 'run',
                'methodDesc': '()V'
            },
            'transformer': function (method) {
                if (!ASMAPI.getSystemPropertyFlag('zinzincfix.compat.voxyRequestBatches')) return method;
                var instructions = method.instructions.toArray();
                var read = null;
                for (var i = 0; i < instructions.length; i++) {
                    var call = instructions[i];
                    if (call.getOpcode() === Opcodes.INVOKESTATIC && call.owner === helper) return method;
                    if (read === null && call.getOpcode() === Opcodes.INVOKESTATIC &&
                            call.owner === 'org/lwjgl/system/MemoryUtil' && call.name === 'memGetInt' &&
                            call.desc === '(J)I') read = call;
                }
                if (read === null) return method;
                var pointer = previousCode(read);
                var storePointer = previousCode(pointer);
                var address = previousCode(storePointer);
                var buffer = previousCode(address);
                if (buffer === null || buffer.getOpcode() !== Opcodes.ALOAD ||
                        address.getOpcode() !== Opcodes.GETFIELD || address.owner !== memory ||
                        address.name !== 'address' || address.desc !== 'J' ||
                        storePointer.getOpcode() !== Opcodes.LSTORE || pointer.getOpcode() !== Opcodes.LLOAD ||
                        storePointer.var !== pointer.var) return method;

                // Match the original count/length guard before changing any instruction.
                var tail = codeAfter(read, 21);
                var expected = [Opcodes.ISTORE, Opcodes.LLOAD, Opcodes.LDC, Opcodes.LADD, Opcodes.LSTORE,
                    Opcodes.ILOAD, Opcodes.IFLT, Opcodes.ALOAD, Opcodes.GETFIELD, Opcodes.ILOAD,
                    Opcodes.I2L, Opcodes.LDC, Opcodes.LMUL, Opcodes.LDC, Opcodes.LADD, Opcodes.LCMP,
                    Opcodes.IFGE, Opcodes.NEW, Opcodes.DUP, Opcodes.INVOKESPECIAL, Opcodes.ATHROW];
                if (tail.length !== expected.length) return method;
                for (var j = 0; j < expected.length; j++) {
                    if (tail[j].getOpcode() !== expected[j]) return method;
                }
                if (tail[1].var !== pointer.var || tail[4].var !== pointer.var ||
                        tail[5].var !== tail[0].var || tail[9].var !== tail[0].var ||
                        tail[7].var !== buffer.var || tail[8].owner !== memory ||
                        tail[8].name !== 'size' || tail[8].desc !== 'J' ||
                        Number(tail[2].cst) !== 8 || Number(tail[11].cst) !== 8 || Number(tail[13].cst) !== 8 ||
                        tail[17].desc !== 'java/lang/IllegalStateException' ||
                        tail[19].owner !== 'java/lang/IllegalStateException' ||
                        tail[19].name !== '<init>' || tail[19].desc !== '()V') return method;

                var check = new InsnList();
                check.add(new VarInsnNode(Opcodes.ALOAD, buffer.var));
                check.add(new FieldInsnNode(Opcodes.GETFIELD, memory, 'size', 'J'));
                check.add(new MethodInsnNode(Opcodes.INVOKESTATIC, helper, 'validatedCount', '(IJ)I', false));
                method.instructions.insert(read, check);
                method.maxStack += 2;
                ASMAPI.log('INFO', 'ZinZincFix: enabled Voxy malformed node request batch recovery');
                return method;
            }
        }
    };
}
