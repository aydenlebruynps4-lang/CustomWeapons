package com.custom.weapons;

import org.bukkit.plugin.java.JavaPlugin;

public final class CustomWeapons extends JavaPlugin {

    private WeaponManager weaponManager;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        this.weaponManager = new WeaponManager(this);

        WeaponCommand cmd = new WeaponCommand(this, weaponManager);
        getCommand("cweapons").setExecutor(cmd);
        getCommand("cweapons").setTabCompleter(cmd);

        getServer().getPluginManager().registerEvents(new WeaponListener(this, weaponManager), this);
        getServer().getPluginManager().registerEvents(new CombatListener(this, weaponManager), this);
    }

    public WeaponManager getWeaponManager() {
        return weaponManager;
    }
}
