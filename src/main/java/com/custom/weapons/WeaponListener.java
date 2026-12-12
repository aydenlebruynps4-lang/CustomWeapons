package com.custom.weapons;

import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.*;

public class WeaponListener implements Listener {

    private final CustomWeapons plugin;
    private final WeaponManager manager;
    private final MiniMessage mm = MiniMessage.miniMessage();

    private final Map<UUID, Map<String, Long>> cooldowns = new HashMap<>();
    private final Map<UUID, Integer> vampireHits = new HashMap<>();
    private final Map<UUID, Integer> freezeHits = new HashMap<>();
    private final Map<UUID, Long> frozenUntil = new HashMap<>();
    private final Set<UUID> noFallDamage = new HashSet<>();
    private final Set<UUID> activeSmash = new HashSet<>();
    private final Set<UUID> ghostPlayers = new HashSet<>();

    public WeaponListener(CustomWeapons plugin, WeaponManager manager) {
        this.plugin = plugin;
        this.manager = manager;
    }

    private boolean checkCooldown(Player player, String weaponId) {
        double cdSeconds = plugin.getConfig().getDouble("weapons." + weaponId + ".cooldown", 5.0);
        long cdMillis = (long) (cdSeconds * 1000L);
        long now = System.currentTimeMillis();

        Map<String, Long> playerCds = cooldowns.computeIfAbsent(player.getUniqueId(), k -> new HashMap<>());
        long readyAt = playerCds.getOrDefault(weaponId, 0L);

        if (now < readyAt) {
            double left = (readyAt - now) / 1000.0;
            player.sendActionBar(mm.deserialize("<red>Cooldown: <yellow>" + String.format("%.1f", left) + "s"));
            return false;
        }
        playerCds.put(weaponId, now + cdMillis);
        return true;
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) return;

        Player player = event.getPlayer();
        ItemStack item = player.getInventory().getItemInMainHand();
        String id = manager.getWeaponId(item);
        if (id == null) return;

        switch (id) {
            case "dash_spear", "dash_sword", "dash_mace" -> {
                event.setCancelled(true);
                if (!checkCooldown(player, id)) return;

                double power = plugin.getConfig().getDouble("weapons." + id + ".power", 1.7);
                double upward = plugin.getConfig().getDouble("weapons." + id + ".upward", 0.45);

                Vector dir = player.getLocation().getDirection().normalize().multiply(power);
                dir.setY(Math.max(dir.getY(), upward));
                player.setVelocity(dir);
                noFallDamage.add(player.getUniqueId());
                player.getWorld().playSound(player.getLocation(), Sound.ENTITY_BREEZE_JUMP, 1.0f, 1.2f);
            }
            case "saturation_spear" -> {
                event.setCancelled(true);
                if (!checkCooldown(player, id)) return;

                int duration = plugin.getConfig().getInt("weapons.saturation_spear.duration", 30);
                int amp = plugin.getConfig().getInt("weapons.saturation_spear.amplifier", 2);

                player.setFoodLevel(20);
                player.setSaturation(20.0f);
                player.addPotionEffect(new PotionEffect(PotionEffectType.SATURATION, duration * 20, amp, false, false));
                player.getWorld().playSound(player.getLocation(), Sound.ENTITY_PLAYER_BURP, 1.0f, 1.1f);
            }
            case "smash_mace" -> {
                event.setCancelled(true);
                if (!checkCooldown(player, id)) return;

                double launchHeight = plugin.getConfig().getDouble("weapons.smash_mace.launch_height", 1.35);
                double slamSpeed = plugin.getConfig().getDouble("weapons.smash_mace.slam_speed", 2.4);

                player.setVelocity(new Vector(0, launchHeight, 0));
                activeSmash.add(player.getUniqueId());
                noFallDamage.add(player.getUniqueId());
                player.getWorld().playSound(player.getLocation(), Sound.ITEM_MACE_SMASH_AIR, 1.0f, 1.0f);

                new BukkitRunnable() {
                    @Override
                    public void run() {
                        if (player.isOnline() && activeSmash.contains(player.getUniqueId())) {
                            player.setVelocity(new Vector(0, -slamSpeed, 0));
                        }
                    }
                }.runTaskLater(plugin, 10L);
            }
            case "grapple_hook" -> {
                event.setCancelled(true);
                if (!checkCooldown(player, id)) return;

                double power = plugin.getConfig().getDouble("weapons.grapple_hook.power", 2.1);
                double upward = plugin.getConfig().getDouble("weapons.grapple_hook.upward", 0.45);

                Vector dir = player.getLocation().getDirection().normalize().multiply(power);
                dir.setY(dir.getY() + upward);
                player.setVelocity(dir);
                noFallDamage.add(player.getUniqueId());
                player.getWorld().playSound(player.getLocation(), Sound.ENTITY_FISHING_BOBBER_THROW, 1.0f, 1.3f);
            }
            case "ghost_sword" -> {
                if (!player.isSneaking()) return;
                event.setCancelled(true);
                if (!checkCooldown(player, id)) return;

                int duration = plugin.getConfig().getInt("weapons.ghost_sword.duration", 5);
                UUID uuid = player.getUniqueId();

                ghostPlayers.add(uuid);
                player.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, duration * 20, 0, false, false, false));
                hideEquipment(player, true);
                player.getWorld().playSound(player.getLocation(), Sound.ENTITY_ILLUSIONER_MIRROR_MOVE, 1.0f, 1.2f);

                new BukkitRunnable() {
                    @Override
                    public void run() {
                        ghostPlayers.remove(uuid);
                        if (player.isOnline()) {
                            hideEquipment(player, false);
                        }
                    }
                }.runTaskLater(plugin, duration * 20L);
            }
        }
    }

    private void hideEquipment(Player target, boolean hide) {
        ItemStack air = new ItemStack(Material.AIR);
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            if (viewer.equals(target)) continue;
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                if (slot == EquipmentSlot.BODY) continue;
                ItemStack toSend = hide ? air : target.getInventory().getItem(slot);
                viewer.sendEquipmentChange(target, slot, toSend);
            }
        }
    }

    @EventHandler
    public void onItemSwitch(PlayerItemHeldEvent event) {
        Player player = event.getPlayer();
        if (ghostPlayers.contains(player.getUniqueId())) {
            new BukkitRunnable() {
                @Override
                public void run() {
                    if (player.isOnline() && ghostPlayers.contains(player.getUniqueId())) {
                        hideEquipment(player, true);
                    }
                }
            }.runTaskLater(plugin, 1L);
        }
    }

    @EventHandler
    public void onDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        if (event.getCause() != EntityDamageEvent.DamageCause.FALL) return;

        UUID uuid = player.getUniqueId();
        if (noFallDamage.remove(uuid)) {
            event.setCancelled(true);
        }

        if (activeSmash.remove(uuid)) {
            event.setCancelled(true);
            double radius = plugin.getConfig().getDouble("weapons.smash_mace.aoe_radius", 6.0);
            double damage = plugin.getConfig().getDouble("weapons.smash_mace.damage", 10.0);
            double knockback = plugin.getConfig().getDouble("weapons.smash_mace.knockback", 1.15);

            Location loc = player.getLocation();
            player.getWorld().spawnParticle(Particle.EXPLOSION_EMITTER, loc, 1);
            player.getWorld().playSound(loc, Sound.ITEM_MACE_SMASH_GROUND_HEAVY, 1.2f, 1.0f);

            for (Entity entity : player.getNearbyEntities(radius, radius, radius)) {
                if (entity instanceof LivingEntity target && !target.equals(player)) {
                    target.damage(damage, player);
                    Vector push = target.getLocation().toVector().subtract(loc.toVector());
                    if (push.lengthSquared() == 0) push = new Vector(0.1, 0, 0);
                    push.normalize().multiply(knockback).setY(0.45);
                    target.setVelocity(push);
                }
            }
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID uuid = event.getPlayer().getUniqueId();
        noFallDamage.remove(uuid);
        activeSmash.remove(uuid);
        ghostPlayers.remove(uuid);
    }
}
