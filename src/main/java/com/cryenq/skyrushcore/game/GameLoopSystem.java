package com.cryenq.skyrushcore.game;

import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.component.system.tick.TickingSystem;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

import javax.annotation.Nonnull;

/**
 * System that runs every server tick and updates all active game arenas.
 * Registered in SkyrushCorePlugin via
 * getEntityStoreRegistry().registerSystem().
 */
public class GameLoopSystem extends TickingSystem<EntityStore> {

    public GameLoopSystem() {
    }

    @Override
    public void tick(float delta, int tickCount, @Nonnull Store<EntityStore> store) {
        GameManager.get().tickAllArenas(store);
    }
}
