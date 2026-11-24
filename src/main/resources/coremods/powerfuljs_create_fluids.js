// SPDX-License-Identifier: AGPL-3.0-only
function initializeCoreMod() {
    var ASMAPI = Java.type('net.neoforged.coremod.api.ASMAPI');
    var Opcodes = Java.type('org.objectweb.asm.Opcodes');
    var MethodInsnNode = Java.type('org.objectweb.asm.tree.MethodInsnNode');
    var oldFluid = 'com/simibubi/create/foundation/fluid/FluidIngredient';
    var sizedFluid = 'net/neoforged/neoforge/fluids/crafting/SizedFluidIngredient';
    var fluid = 'net/neoforged/neoforge/fluids/crafting/FluidIngredient';
    var filling = 'com/simibubi/create/content/fluids/transfer/FillingRecipe';
    var testDesc = '(Lnet/neoforged/neoforge/fluids/FluidStack;)Z';

    return {
        'powerfuljs_spout_fluid_api': {
            'target': {'type': 'CLASS', 'name': 'moe.wolfgirl.powerfuljs.mixin.create.SpoutMixin'},
            'transformer': function (node) {
                if (!ASMAPI.getSystemPropertyFlag('zinzincfix.mod.create') ||
                    !ASMAPI.getSystemPropertyFlag('zinzincfix.mod.powerfuljs') ||
                    !ASMAPI.getSystemPropertyFlag('zinzincfix.compat.createSizedFluids')) return node;
                var getters = [];
                var tests = [];
                for (var i = 0; i < node.methods.size(); i++) {
                    var method = node.methods.get(i);
                    var instructions = method.instructions.toArray();
                    for (var j = 0; j < instructions.length; j++) {
                        var insn = instructions[j];
                        if (insn.getOpcode() !== Opcodes.INVOKEVIRTUAL) continue;
                        if (insn.owner === filling && insn.name === 'getRequiredFluid' && insn.desc === '()L' + oldFluid + ';')
                            getters.push({method: method, insn: insn});
                        if (insn.owner === oldFluid && insn.name === 'test' && insn.desc === testDesc)
                            tests.push({method: method, insn: insn});
                    }
                }
                // No old API left: upstream already migrated, or this transformer ran before.
                if (getters.length === 0 && tests.length === 0) return node;
                if (getters.length !== 1 || tests.length !== 1 || getters[0].method !== tests[0].method)
                    throw new Error('ZinZincFix: unsupported PowerfulJS SpoutMixin fluid lookup structure');

                var getter = getters[0];
                getter.insn.desc = '()L' + sizedFluid + ';';
                // The old Create test ignored quantity. SizedFluidIngredient.test includes it,
                // so unwrap the predicate to preserve running-recipe lookup for a partial tank.
                getter.method.instructions.insert(getter.insn, new MethodInsnNode(Opcodes.INVOKEVIRTUAL,
                    sizedFluid, 'ingredient', '()L' + fluid + ';', false));
                tests[0].insn.owner = fluid;
                ASMAPI.log('INFO', 'ZinZincFix: adapted PowerfulJS spout recipe lookup to Create sized fluid ingredients');
                return node;
            }
        }
    };
}
