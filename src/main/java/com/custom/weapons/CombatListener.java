package com.custom.weapons;

import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;

import java.util.*;

public class CombatListener implements Listener {

    private final CustomWeapons plugin;
    private final WeaponManager manager;
    private final MiniMessage mm = MiniMessage.miniMessage();

    private final Map<UUID, Integer> vampireHits = new HashMap<>();
    private final Map<UUID, Integer> freezeHits = new HashMap<>();
    private final Map<UUID, Long> frozenUntil = new HashMap<>();

    public CombatListener(CustomWeapons plugin, WeaponManager manager) {
        this.plugin = plugin;
        this.manager = manager;
    }

    @EventHandler
    public void onHit(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player attacker)) return;
        if (!(event.getEntity() instanceof LivingEntity target)) return;

        ItemStack weapon = attacker.getInventory().getItemInMainHand();
        String id = manager.getWeaponId(weapon);
        if (id == null) return;

        if (id.equals("vampire_dagger")) {
            int required = plugin.getConfig().getInt("weapons.vampire_dagger.hits", 10);
            double lifesteal = plugin.getConfig().getDouble("weapons.vampire_dagger.lifesteal", 0.5);

            int count = vampireHits.getOrDefault(attacker.getUniqueId(), 0) + 1;
            if (count >= required) {
                vampireHits.put(attacker.getUniqueId(), 0);
                double heal = event.getFinalDamage() * lifesteal;
                double maxHp = Objects.requireNonNull(attacker.getAttribute(Attribute.MAX_HEALTH)).getValue();
                attacker.setHealth(Math.min(maxHp, attacker.getHealth() + heal));
                attacker.getWorld().spawnParticle(Particle.HEART, attacker.getLocation().add(0, 1.5, 0), 5);
                attacker.getWorld().playSound(attacker.getLocation(), Sound.ENTITY_WITCH_DRINK, 1.0f, 1.3f);
            } else {
                vampireHits.put(attacker.getUniqueId(), count);
            }
        } else if (id.equals("freeze_axe")) {
            int required = plugin.getConfig().getInt("weapons.freeze_axe.hits", 7);
            int duration = plugin.getConfig().getInt("weapons.freeze_axe.duration", 5);

            int count = freezeHits.getOrDefault(attacker.getUniqueId(), 0) + 1;
            if (count >= required) {
                freezeHits.put(attacker.getUniqueId(), 0);
                frozenUntil.put(target.getUniqueId(), System.currentTimeMillis() + (duration * 1000L));
                target.setFreezeTicks(duration * 20);
                target.getWorld().spawnParticle(Particle.SNOWFLAKE, target.getLocation().add(0, 1, 0), 25, 0.4, 0.8, 0.4, 0.05);
                target.getWorld().playSound(target.getLocation(), Sound.BLOCK_GLASS_BREAK, 1.0f, 0.8f);
                if (target instanceof Player p) {
                    p.sendActionBar(mm.deserialize("<aqua><bold>FROZEN</bold> <gray>for " + duration + "s!"));
                }
            } else {
                freezeHits.put(attacker.getUniqueId(), count);
            }
        }
    }

    @EventHandler
    public void onMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        Long until = frozenUntil.get(player.getUniqueId());
        if (until == null) return;

        if (System.currentTimeMillis() >= until) {
            frozenUntil.remove(player.getUniqueId());
            return;
        }

        if (event.hasChangedPosition()) {
            Location to = event.getFrom().clone();
            to.setYaw(event.getTo().getYaw());
            to.setPitch(event.getTo().getPitch());
            event.setTo(to);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        frozenUntil.remove(event.getPlayer().getUniqueId());
    }
}
