package com.custom.weapons;

import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class WeaponCommand implements CommandExecutor, TabCompleter {

    private final CustomWeapons plugin;
    private final WeaponManager manager;
    private final MiniMessage mm = MiniMessage.miniMessage();

    private static final Map<String, List<String>> SETTINGS = Map.of(
            "dash_spear", List.of("cooldown", "power", "upward"),
            "dash_sword", List.of("cooldown", "power", "upward"),
            "dash_mace", List.of("cooldown", "power", "upward"),
            "saturation_spear", List.of("cooldown", "duration", "amplifier"),
            "smash_mace", List.of("cooldown", "launch_height", "slam_speed", "aoe_radius", "damage", "knockback"),
            "grapple_hook", List.of("cooldown", "power", "upward"),
            "vampire_dagger", List.of("hits", "lifesteal"),
            "freeze_axe", List.of("hits", "duration"),
            "ghost_sword", List.of("cooldown", "duration")
    );

    public WeaponCommand(CustomWeapons plugin, WeaponManager manager) {
        this.plugin = plugin;
        this.manager = manager;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (args.length == 0) {
            sender.sendMessage(mm.deserialize("<red>Usage: /cweapons <give|set|reload>"));
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "reload" -> {
                plugin.reloadConfig();
                sender.sendMessage(mm.deserialize("<green>CustomWeapons config reloaded!"));
            }
            case "give" -> {
                if (args.length < 3) {
                    sender.sendMessage(mm.deserialize("<red>Usage: /cweapons give <player> <weapon>"));
                    return true;
                }
                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null) {
                    sender.sendMessage(mm.deserialize("<red>Player not found."));
                    return true;
                }
                ItemStack weapon = manager.createWeapon(args[2]);
                if (weapon == null) {
                    sender.sendMessage(mm.deserialize("<red>Invalid weapon ID."));
                    return true;
                }
                target.getInventory().addItem(weapon);
                sender.sendMessage(mm.deserialize("<green>Gave <yellow>" + args[2] + " <green>to <yellow>" + target.getName() + "<green>."));
            }
            case "set" -> {
                if (args.length < 4) {
                    sender.sendMessage(mm.deserialize("<red>Usage: /cweapons set <weapon> <setting> <value>"));
                    return true;
                }
                String weaponId = args[1].toLowerCase();
                String setting = args[2].toLowerCase();
                if (!SETTINGS.containsKey(weaponId) || !SETTINGS.get(weaponId).contains(setting)) {
                    sender.sendMessage(mm.deserialize("<red>Invalid weapon or setting."));
                    return true;
                }
                try {
                    if (setting.equals("hits") || setting.equals("duration") || setting.equals("amplifier")) {
                        int val = Integer.parseInt(args[3]);
                        plugin.getConfig().set("weapons." + weaponId + "." + setting, val);
                    } else {
                        double val = Double.parseDouble(args[3]);
                        plugin.getConfig().set("weapons." + weaponId + "." + setting, val);
                    }
                    plugin.saveConfig();
                    sender.sendMessage(mm.deserialize("<green>Updated <yellow>" + weaponId + "." + setting + " <green>to <aqua>" + args[3] + "<green>!"));
                } catch (NumberFormatException e) {
                    sender.sendMessage(mm.deserialize("<red>Value must be a valid number."));
                }
            }
            default -> sender.sendMessage(mm.deserialize("<red>Usage: /cweapons <give|set|reload>"));
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        List<String> completions = new ArrayList<>();
        if (args.length == 1) {
            completions.addAll(List.of("give", "set", "reload"));
        } else if (args.length == 2) {
            if (args[0].equalsIgnoreCase("give")) {
                Bukkit.getOnlinePlayers().forEach(p -> completions.add(p.getName()));
            } else if (args[0].equalsIgnoreCase("set")) {
                completions.addAll(WeaponManager.VALID_WEAPONS);
            }
        } else if (args.length == 3) {
            if (args[0].equalsIgnoreCase("give")) {
                completions.addAll(WeaponManager.VALID_WEAPONS);
            } else if (args[0].equalsIgnoreCase("set")) {
                completions.addAll(SETTINGS.getOrDefault(args[1].toLowerCase(), List.of()));
            }
        }
        return completions.stream()
                .filter(s -> s.toLowerCase().startsWith(args[args.length - 1].toLowerCase()))
                .toList();
    }
}
