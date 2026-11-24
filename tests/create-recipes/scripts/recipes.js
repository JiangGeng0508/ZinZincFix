// SPDX-License-Identifier: AGPL-3.0-only
ServerEvents.recipes(event => {
    // The first fixture reproduces the exact nested filling failure, including
    // its legacy fluid tag. Ingredient replacement forces the parent to write.
    event.replaceInput({ id: 'create:sequenced_assembly/sturdy_sheet' }, '#c:dusts/obsidian', 'minecraft:obsidian')

    event.custom({
        type: 'create:filling',
        ingredients: [{ item: 'minecraft:stone' }, { type: 'fluid_tag', amount: 500, fluid_tag: 'c:lava' }],
        results: [{ id: 'minecraft:obsidian' }]
    }).id('recipe_smoke:legacy_tag')

    event.custom({
        type: 'create:filling',
        ingredients: [{ item: 'minecraft:stone' }, { type: 'fluid_stack', amount: 100, fluid: 'minecraft:water' }],
        results: [{ item: { id: 'minecraft:clay_ball' }, count: 3, chance: 0.5 }]
    }).id('recipe_smoke:legacy_stack_output')

    event.recipes.create.filling('minecraft:obsidian', ['minecraft:stone', Fluid.of('minecraft:lava', 250)])
        .id('recipe_smoke:script_fluid')

    event.custom({
        type: 'create:filling',
        ingredients: [{ item: 'minecraft:stone' }, { type: 'neoforge:single', amount: 125, fluid: 'minecraft:water' }],
        results: [{ id: 'minecraft:clay_ball', count: 2 }]
    }).id('recipe_smoke:modern')
})
