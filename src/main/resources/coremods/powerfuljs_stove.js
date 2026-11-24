// SPDX-License-Identifier: AGPL-3.0-only
function initializeCoreMod() {
    var ASMAPI = Java.type('net.neoforged.coremod.api.ASMAPI');
    var Opcodes = Java.type('org.objectweb.asm.Opcodes');
    var InsnList = Java.type('org.objectweb.asm.tree.InsnList');
    var VarInsnNode = Java.type('org.objectweb.asm.tree.VarInsnNode');
    var TypeInsnNode = Java.type('org.objectweb.asm.tree.TypeInsnNode');
    var MethodInsnNode = Java.type('org.objectweb.asm.tree.MethodInsnNode');
    var accessor = 'com/zinzinc/chorefix/mixin/farmersdelight/AbstractStoveAccessor';
    var handler = 'net/neoforged/neoforge/items/ItemStackHandler';
    var fields = {
        cookingTimes: ['[I', 'zinzincfix$getCookingProgress'],
        cookingTimesTotal: ['[I', 'zinzincfix$getCookingTime'],
        inventory: ['L' + handler + ';', 'zinzincfix$getItems'],
        quickCheck: ['Lnet/minecraft/world/item/crafting/RecipeManager$CachedCheck;', 'zinzincfix$getQuickRecipeLookup']
    };
    return {
        'powerfuljs_stove_inherited_state': {
            'target': {'type': 'CLASS', 'name': 'moe.wolfgirl.powerfuljs.mixin.farmers_delight.StoveMixin'},
            'transformer': function (node) {
                if (!ASMAPI.getSystemPropertyFlag('zinzincfix.compat.abstractStove')) return node;
                var shadows = [];
                for (var i = 0; i < node.fields.size(); i++) {
                    var field = node.fields.get(i);
                    if (field.name === 'INVENTORY_SLOT_COUNT' || fields[field.name]) shadows.push(field);
                }
                if (shadows.length === 0) return node; // Upstream has migrated already.
                if (shadows.length !== 5) throw new Error('ZinZincFix: unsupported PowerfulJS StoveMixin shadow layout');
                for (var i = 0; i < node.methods.size(); i++) {
                    var method = node.methods.get(i);
                    var instructions = method.instructions.toArray();
                    for (var j = 0; j < instructions.length; j++) {
                        var insn = instructions[j];
                        if (insn.getOpcode() !== Opcodes.GETFIELD && insn.getOpcode() !== Opcodes.GETSTATIC) continue;
                        if (insn.owner !== node.name) continue;
                        var slotCount = insn.name === 'INVENTORY_SLOT_COUNT';
                        var mapping = fields[insn.name];
                        if (!slotCount && !mapping) continue;
                        if (slotCount ? insn.getOpcode() !== Opcodes.GETSTATIC || insn.desc !== 'I'
                                      : insn.getOpcode() !== Opcodes.GETFIELD || insn.desc !== mapping[0])
                            throw new Error('ZinZincFix: unexpected PowerfulJS stove field access: ' + insn.name);
                        var replacement = new InsnList();
                        if (slotCount) replacement.add(new VarInsnNode(Opcodes.ALOAD, 0));
                        replacement.add(new TypeInsnNode(Opcodes.CHECKCAST, accessor));
                        replacement.add(new MethodInsnNode(Opcodes.INVOKEINTERFACE, accessor,
                            slotCount ? 'zinzincfix$getItems' : mapping[1],
                            '()' + (slotCount ? 'L' + handler + ';' : mapping[0]), true));
                        if (slotCount) replacement.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, handler, 'getSlots', '()I', false));
                        method.instructions.insertBefore(insn, replacement);
                        method.instructions.remove(insn);
                    }
                }
                for (var i = 0; i < shadows.length; i++) node.fields.remove(shadows[i]);
                ASMAPI.log('INFO', 'ZinZincFix: adapted PowerfulJS stove access to Farmer\'s Delight inherited cooking state');
                return node;
            }
        }
    };
}
