// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.client;

import java.util.function.Consumer;

import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModLoader;

/** Keeps a prematurely started game bus from dispatching into a failed client. */
public final class LoadingGuardEventBus implements IEventBus {
    private final IEventBus delegate;
    private volatile boolean loadingSucceeded;
    private volatile boolean loadingFailed;

    public LoadingGuardEventBus(IEventBus delegate) {
        this.delegate = delegate;
    }

    /** Called only at NeoForge's successful game-bus start, never by a mod's start(). */
    public void finishLoading() {
        if (!suppressEvents()) loadingSucceeded = true;
    }

    private boolean suppressEvents() {
        if (loadingFailed) return true;
        // Avoid scanning the loader's issues on every in-game event.
        if (loadingSucceeded || !ModLoader.hasErrors()) return false;
        recordFailure();
        return true;
    }

    private synchronized void recordFailure() {
        if (loadingFailed) return;
        loadingFailed = true;
        LogUtils.getLogger().warn("ZinZincFix: stopping game event dispatch after mod loading failed. "
                + "See the earlier mod loading error; configuration has not been replaced or loaded early.");
    }

    @Override public <T extends Event> T post(T event) {
        return suppressEvents() ? event : delegate.post(event);
    }

    @Override public <T extends Event> T post(EventPriority phase, T event) {
        return suppressEvents() ? event : delegate.post(phase, event);
    }

    // Preserve early custom registration/reload events while loading is healthy.
    // Placebo and other mods may intentionally start the bus before NeoForge does.
    @Override public void start() { delegate.start(); }
    @Override public void register(Object target) { delegate.register(target); }
    @Override public void unregister(Object target) { delegate.unregister(target); }
    @Override public <T extends Event> void addListener(Consumer<T> listener) { delegate.addListener(listener); }
    @Override public <T extends Event> void addListener(Class<T> type, Consumer<T> listener) { delegate.addListener(type, listener); }
    @Override public <T extends Event> void addListener(EventPriority priority, Consumer<T> listener) { delegate.addListener(priority, listener); }
    @Override public <T extends Event> void addListener(EventPriority priority, Class<T> type, Consumer<T> listener) { delegate.addListener(priority, type, listener); }
    @Override public <T extends Event> void addListener(EventPriority priority, boolean receiveCanceled, Consumer<T> listener) { delegate.addListener(priority, receiveCanceled, listener); }
    @Override public <T extends Event> void addListener(EventPriority priority, boolean receiveCanceled, Class<T> type, Consumer<T> listener) { delegate.addListener(priority, receiveCanceled, type, listener); }
    @Override public <T extends Event> void addListener(boolean receiveCanceled, Consumer<T> listener) { delegate.addListener(receiveCanceled, listener); }
    @Override public <T extends Event> void addListener(boolean receiveCanceled, Class<T> type, Consumer<T> listener) { delegate.addListener(receiveCanceled, type, listener); }
}
