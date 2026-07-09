package com.github.jpmcodes.armazem.utils;

import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;

public class Debug {
    public static void info(String message) {
        Plugin plugin = getPlugin();
        if (plugin != null) {
            plugin.getLogger().info(message);
        }
    }

    public static void warning(String message) {
        Plugin plugin = getPlugin();
        if (plugin != null) {
            plugin.getLogger().warning(message);
        }
    }

    public static void error(String message) {
        Plugin plugin = getPlugin();
        if (plugin != null) {
            plugin.getLogger().severe(message);
        }
    }

    private static Plugin getPlugin() {
        return Bukkit.getPluginManager().getPlugin("JDungeon");
    }
}
