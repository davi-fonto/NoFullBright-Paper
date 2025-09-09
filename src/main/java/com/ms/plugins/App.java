package com.ms.plugins;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.GameMode;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffectType;

/**
 * Minimal plugin that enforces an anti-fullbright / anti-cheat check.
 * Keeps only a scheduled task that warns and reports players who appear
 * to be using fullbright in the "hardcore" world.
 */
public class App extends JavaPlugin {
    private final Map<UUID, Integer> warnings = new HashMap<>();

    @Override
    public void onEnable() {
        // Ensure default config is saved
        saveDefaultConfig();
        FileConfiguration cfg = getConfig();
        List<String> worlds = cfg.getStringList("worlds");
        final Set<String> activeWorlds = new HashSet<>(worlds);
        final String reportCommand = cfg.getString("report-command",
                "report %player% utilizzo della fullbright in %world%");

        Server server = getServer();
        ConsoleCommandSender consoleSender = Bukkit.getConsoleSender();

        // Scheduler: run every 200 ticks (10s) after an initial delay of 200 ticks
        server.getScheduler().scheduleSyncRepeatingTask(this, () -> {
            for (World world : server.getWorlds()) {
                if (!activeWorlds.contains(world.getName()))
                    continue;
                for (Player player : world.getPlayers()) {
                    // Only check players in Survival mode. Ignore Creative and Spectator.
                    if (player.getGameMode() != GameMode.SURVIVAL)
                        continue;
                    Location location = player.getLocation();
                    PlayerInventory inventory = player.getInventory();
                    UUID playerId = player.getUniqueId();

                    boolean isDark = location.getBlock().getLightLevel() < 2 && location.getY() < 40;
                    boolean hasVision = player.hasPotionEffect(PotionEffectType.NIGHT_VISION)
                            || player.hasPotionEffect(PotionEffectType.GLOWING);
                    boolean holdingTorch = inventory.getItemInMainHand().getType() == Material.TORCH
                            || inventory.getItemInOffHand().getType() == Material.TORCH;

                    if (isDark && !hasVision && !holdingTorch) {
                        int count = warnings.getOrDefault(playerId, 0) + 1;
                        if (count >= 5) {
                            String cmd = reportCommand.replace("%player%", player.getName())
                                    .replace("%world%", world.getName());
                            server.dispatchCommand(consoleSender, cmd);
                            warnings.remove(playerId);
                        } else {
                            warnings.put(playerId, count);
                        }
                    } else if (warnings.containsKey(playerId)) {
                        int count = warnings.get(playerId) - 1;
                        if (count <= 0)
                            warnings.remove(playerId);
                        else
                            warnings.put(playerId, count);
                    }
                }
            }
        }, 200L, 200L);
    }

    @Override
    public void onDisable() {
        warnings.clear();
    }
}