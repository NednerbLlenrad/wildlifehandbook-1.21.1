package com.dookiemaster.wildlifehandbook.capability;

import net.minecraft.resources.ResourceLocation;

import java.util.Set;

/**
 * Stores which mobs the player has unlocked in the Wildlife Handbook.
 * Implementation is provided by {@link HandbookCapabilityImpl}.
 */
public interface HandbookCapability {

    /** @return an immutable snapshot (or live view) of all unlocked mob IDs */
    Set<ResourceLocation> getUnlockedMobs();

    /** Unlock a mob entry for the player. No-op if already unlocked. */
    void unlockMob(ResourceLocation id);

    /** @return true if the given mob ID has been unlocked */
    boolean isUnlocked(ResourceLocation id);
}
