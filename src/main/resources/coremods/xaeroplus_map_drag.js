// SPDX-License-Identifier: AGPL-3.0-only
function initializeCoreMod() {
    var ASMAPI = Java.type('net.neoforged.coremod.api.ASMAPI');
    var injectDesc = 'Lorg/spongepowered/asm/mixin/injection/Inject;';

    function injection(method, target) {
        var lists = [method.visibleAnnotations, method.invisibleAnnotations];
        for (var l = 0; l < lists.length; l++) {
            if (lists[l] === null) continue;
            for (var i = 0; i < lists[l].size(); i++) {
                var a = lists[l].get(i);
                if (a.desc !== injectDesc || a.values === null) continue;
                for (var j = 0; j < a.values.size(); j += 2) {
                    if (a.values.get(j) !== 'method') continue;
                    var targets = a.values.get(j + 1);
                    return targets.size() === 1 && targets.get(0) === target;
                }
            }
        }
        return false;
    }

    return {
        'xaeroplus_native_map_drag': {
            'target': {'type': 'CLASS', 'name': 'xaeroplus.mixin.client.MixinGuiMap'},
            'transformer': function (node) {
                if (ASMAPI.getSystemPropertyFlag('zinzincfix.disabled.gameplay.xaeroMapDrag') ||
                    !ASMAPI.getSystemPropertyFlag('zinzincfix.mod.xaeroplus') ||
                    !ASMAPI.getSystemPropertyFlag('zinzincfix.mod.xaeroworldmap')) return node;
                var click = null;
                var render = null;
                for (var i = 0; i < node.methods.size(); i++) {
                    var method = node.methods.get(i);
                    if (method.name === 'panMouseButtonClick' &&
                        method.desc === '(Lcom/mojang/blaze3d/platform/InputConstants$Type;ILorg/spongepowered/asm/mixin/injection/callback/CallbackInfoReturnable;)V' &&
                        injection(method, 'onInputPress')) click = method;
                    if (method.name === 'panMapOnRender' &&
                        method.desc === '(Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfo;F)V' &&
                        injection(method, 'render')) render = method;
                }
                if (click === null || render === null) return node;

                // Remove only the two injected auto-pan callbacks before Mixin
                // prepares them. Xaero's own drag code is left untouched.
                // panMouseButtonRelease also handles drawing Esc/Enter: keep it.
                node.methods.remove(click);
                node.methods.remove(render);
                ASMAPI.log('INFO', 'ZinZincFix: restored native Xaero dragging by removing XaeroPlus middle-button auto-pan');
                return node;
            }
        }
    };
}
