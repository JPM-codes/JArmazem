package com.github.jpmcodes.armazem;

import com.github.jpmcodes.armazem.commands.ArmazemCommand;
import com.github.jpmcodes.armazem.data.DatabaseManager;
import com.github.jpmcodes.armazem.data.repositories.ArmazemRepository;
import com.github.jpmcodes.armazem.data.services.ArmazemService;
import com.github.jpmcodes.armazem.data.services.FarmScannerService;
import com.github.jpmcodes.armazem.data.services.ProductionService;
import com.github.jpmcodes.armazem.gui.ArmazemGUI;
import com.github.jpmcodes.armazem.listeners.GeneralListener;
import lombok.Getter;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.java.JavaPlugin;

@Getter
public final class JArmazemPlugin extends JavaPlugin {

    private DatabaseManager databaseManager;

    private ArmazemRepository repository;
    private ArmazemService service;

    // Automatização de plantação
    private ProductionService productionService;
    private FarmScannerService farmScannerService;

    private ArmazemGUI gui;
    private Economy economy;

    @Override
    public void onEnable() {
        // Config
        saveDefaultConfig();

        // Vault
        if (!setupEconomy()) {
            getLogger().severe("Vault/Economy não encontrado! Desativando plugin.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        // PlotSquared
        if (getServer().getPluginManager().getPlugin("PlotSquared") == null) {
            getLogger().severe("PlotSquared não encontrado! Desativando plugin.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        // Database
        databaseManager = new DatabaseManager(this);
        try {
            databaseManager.connect();
            getLogger().info("Conectado ao MySQL com sucesso!");
        } catch (Exception e) {
            getLogger().severe("Falha ao conectar ao MySQL: " + e.getMessage());
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        // Repositório + tabelas
        repository = new ArmazemRepository(this, databaseManager);
        repository.createTables();

        // Service + GUI
        service = new ArmazemService(this, repository, economy);
        gui = new ArmazemGUI(this, service);

        productionService = new ProductionService(this, repository);
        farmScannerService = new FarmScannerService(this);

        // Comando
        getCommand("armazem").setExecutor(new ArmazemCommand(this, service, gui));

        // Listeners
        getServer().getPluginManager().registerEvents(gui, this);
        getServer().getPluginManager().registerEvents(new GeneralListener(this), this);

        getLogger().info("Plugin iniciado com sucesso!");
    }

    @Override
    public void onDisable() {
        if (databaseManager != null) {
            databaseManager.disconnect();
        }

        getLogger().info("Plugin desativado.");
    }


    // ==========================================
    //   HELPERS
    // ==========================================

    private boolean setupEconomy() {
        if (getServer().getPluginManager().getPlugin("Vault") == null) return false;

        RegisteredServiceProvider<Economy> rsp =
                getServer().getServicesManager().getRegistration(Economy.class);

        if (rsp == null) return false;

        economy = rsp.getProvider();
        return economy != null;
    }
}