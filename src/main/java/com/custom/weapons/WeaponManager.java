package com.custom.weapons;

import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;
import java.util.Set;

public class WeaponManager {

    public static final Set<String> VALID_WEAPONS = Set.of(
            "dash_spear", "dash_sword", "dash_mace",
            "saturation_spear", "smash_mace", "grapple_hook",
            "vampire_dagger", "freeze_axe", "ghost_sword"
    );

    private final CustomWeapons plugin;
    private final NamespacedKey weaponKey;
    private final MiniMessage mm = MiniMessage.miniMessage();

    public WeaponManager(CustomWeapons plugin) {
        this.plugin = plugin;
        this.weaponKey = new NamespacedKey(plugin, "weapon_id");
    }

    public NamespacedKey getWeaponKey() {
        return weaponKey;
    }

    public String getWeaponId(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return null;
        return item.getItemMeta().getPersistentDataContainer().get(weaponKey, PersistentDataType.STRING);
    }

    public ItemStack createWeapon(String id) {
        id = id.toLowerCase();
        if (!VALID_WEAPONS.contains(id)) return null;

        Material mat = switch (id) {
            case "dash_spear", "saturation_spear" -> Material.NETHERITE_SPEAR;
            case "dash_sword", "vampire_dagger", "ghost_sword" -> Material.NETHERITE_SWORD;
            case "dash_mace", "smash_mace" -> Material.MACE;
            case "grapple_hook" -> Material.CROSSBOW;
            case "freeze_axe" -> Material.NETHERITE_AXE;
            default -> Material.NETHERITE_SWORD;
        };

        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();

        String rawName = plugin.getConfig().getString("weapons." + id + ".name", "<gold>" + id);
        meta.displayName(mm.deserialize(rawName));
        meta.lore(getLore(id));
        meta.setUnbreakable(true);
        meta.getPersistentDataContainer().set(weaponKey, PersistentDataType.STRING, id);

        item.setItemMeta(meta);
        return item;
    }

    private List<net.kyori.adventure.text.Component> getLore(String id) {
        return switch (id) {
            case "dash_spear", "dash_sword", "dash_mace" -> List.of(
                    mm.deserialize("<gray>Right-Click to dash forward.")
            );
            case "saturation_spear" -> List.of(
                    mm.deserialize("<gray>Right-Click to restore full hunger & gain Saturation III.")
            );
            case "smash_mace" -> List.of(
                    mm.deserialize("<gray>Right-Click to launch up and slam the ground.")
            );
            case "grapple_hook" -> List.of(
                    mm.deserialize("<gray>Right-Click to launch toward your crosshair (no arrows needed).")
            );
            case "vampire_dagger" -> List.of(
                    mm.deserialize("<gray>Every " + plugin.getConfig().getInt("weapons.vampire_dagger.hits") + "th hit heals you for " + (int)(plugin.getConfig().getDouble("weapons.vampire_dagger.lifesteal") * 100) + "% of damage dealt.")
            );
            case "freeze_axe" -> List.of(
                    mm.deserialize("<gray>Every " + plugin.getConfig().getInt("weapons.freeze_axe.hits") + "th hit freezes your target in place.")
            );
            case "ghost_sword" -> List.of(
                    mm.deserialize("<gray>Shift + Right-Click to vanish completely (including armor).")
            );
            default -> List.of();
        };
    }
}
