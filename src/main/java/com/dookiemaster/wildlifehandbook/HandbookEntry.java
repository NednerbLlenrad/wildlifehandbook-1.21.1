package com.dookiemaster.wildlifehandbook;

import net.minecraft.world.item.ItemStack;

import java.util.Collections;
import java.util.List;

public class HandbookEntry {

    private boolean unlocked = false;
    private String name = "???";
    private String hostility = "";
    private String type = "";
    private float health = 0f;
    private List<ItemStack> drops = Collections.emptyList();

    // Constructor for locked entry
    public HandbookEntry() {
        // default locked entry
    }

    // Constructor for unlocked entry
    public HandbookEntry(String name, String hostility, String type, float health, List<ItemStack> drops) {
        this.unlocked = true;
        this.name = name;
        this.hostility = hostility;
        this.type = type;
        this.health = health;
        this.drops = drops;
    }

    // Getters
    public boolean isUnlocked() {
        return unlocked;
    }

    public String getName() {
        return name;
    }

    public String getHostility() {
        return hostility;
    }

    public String getType() {
        return type;
    }

    public float getHealth() {
        return health;
    }

    public List<ItemStack> getDrops() {
        return drops;
    }

    // Unlock this entry with full data
    public void unlock(String name, String hostility, String type, float health, List<ItemStack> drops) {
        this.unlocked = true;
        this.name = name;
        this.hostility = hostility;
        this.type = type;
        this.health = health;
        this.drops = drops;
    }
}
