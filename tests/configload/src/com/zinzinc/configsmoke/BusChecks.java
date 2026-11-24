// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.configsmoke;

import java.util.ArrayList;
import java.util.List;

import com.zinzinc.chorefix.client.LoadingGuardEventBus;
import net.neoforged.bus.api.BusBuilder;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.bus.api.SubscribeEvent;

import static com.zinzinc.configsmoke.ClientChecks.check;

final class BusChecks {
    public static final class Cancellable extends Event implements ICancellableEvent {}
    public static final class Listener {
        int calls;
        @SubscribeEvent public void receive(Cancellable event) { calls++; }
    }

    static void healthy() {
        var bus = new LoadingGuardEventBus(BusBuilder.builder().startShutdown().allowPerPhasePost().build());
        var listener = new Listener();
        bus.register(listener);
        var event = new Cancellable();
        check(bus.post(event) == event && listener.calls == 0, "Stopped bus contract changed");
        bus.start();
        bus.post(event);
        check(listener.calls == 1, "Registered listener was not called");
        bus.unregister(listener);
        bus.post(event);
        check(listener.calls == 1, "Unregistered listener was still called");
        List<String> calls = new ArrayList<>();
        bus.addListener(EventPriority.HIGHEST, Cancellable.class, e -> { calls.add("cancel"); e.setCanceled(true); });
        bus.addListener(EventPriority.NORMAL, false, Cancellable.class, e -> calls.add("skipped"));
        bus.addListener(EventPriority.LOWEST, true, Cancellable.class, e -> calls.add("receiveCanceled"));
        check(bus.post(event) == event && event.isCanceled(), "Cancellation/result changed");
        check(calls.equals(List.of("cancel", "receiveCanceled")), "Priority/canceled dispatch changed");
        calls.clear();
        bus.post(EventPriority.LOWEST, new Cancellable());
        check(calls.equals(List.of("receiveCanceled")), "Per-phase post changed");
        var failure = new IllegalStateException("CONFIG SMOKE: healthy callback failure");
        var throwing = new LoadingGuardEventBus(BusBuilder.builder().build());
        throwing.addListener(Cancellable.class, e -> { throw failure; });
        try {
            throwing.post(new Cancellable());
            throw new AssertionError("Healthy callback failure was swallowed");
        } catch (IllegalStateException actual) { check(actual == failure, "Callback exception identity changed"); }
        bus.finishLoading();
        calls.clear();
        bus.post(new Cancellable());
        check(calls.equals(List.of("cancel", "receiveCanceled")), "Successful loading changed dispatch");
    }
}
