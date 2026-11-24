// SPDX-License-Identifier: AGPL-3.0-only
function initializeCoreMod() {
    var ASMAPI = Java.type('net.neoforged.coremod.api.ASMAPI');
    var Opcodes = Java.type('org.objectweb.asm.Opcodes');
    var codec = 'Lcom/mojang/serialization/Codec;';

    function useCompatibleCodec(node, owner, oldField, newField) {
        if (!ASMAPI.getSystemPropertyFlag('zinzincfix.compat.kubejsCreateCodecs')) return node;
        var replacements = 0;
        for (var i = 0; i < node.methods.size(); i++) {
            var instructions = node.methods.get(i).instructions.toArray();
            for (var j = 0; j < instructions.length; j++) {
                var insn = instructions[j];
                if (insn.getOpcode() === Opcodes.GETSTATIC && insn.owner === owner &&
                    insn.name === oldField && insn.desc === codec) {
                    insn.name = newField;
                    replacements++;
                }
            }
        }
        if (replacements > 0)
            ASMAPI.log('INFO', 'ZinZincFix: KubeJS Create uses compatible ' + newField + ' codec (' + replacements + ' reference)');
        return node;
    }

    return {
        'kubejs_create_fluid_codec': {
            'target': {'type': 'CLASS', 'name': 'dev.latvian.mods.kubejs.create.recipe.CreateRecipeComponents'},
            'transformer': function (node) {
                // Create's full codec accepts its legacy fluid_tag/fluid_stack
                // input and writes the current NeoForge format on serialization.
                return useCompatibleCodec(node, 'com/simibubi/create/foundation/codec/CreateCodecs',
                    'FLAT_SIZED_FLUID_INGREDIENT_WITH_TYPE', 'SIZED_FLUID_INGREDIENT');
            }
        },
        'kubejs_create_output_codec': {
            'target': {'type': 'CLASS', 'name': 'dev.latvian.mods.kubejs.create.recipe.ProcessingOutputRecipeComponent'},
            'transformer': function (node) {
                // Native Create recipes also accept older item result objects.
                return useCompatibleCodec(node, 'com/simibubi/create/content/processing/recipe/ProcessingOutput',
                    'CODEC_NEW', 'CODEC');
            }
        }
    };
}
