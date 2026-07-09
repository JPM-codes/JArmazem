package com.github.jpmcodes.armazem.commands;

import com.github.jpmcodes.armazem.JArmazemPlugin;
import com.github.jpmcodes.armazem.data.models.Armazem;
import com.github.jpmcodes.armazem.data.models.ArmazemCrops;
import com.github.jpmcodes.armazem.data.services.IArmazemService;
import com.github.jpmcodes.armazem.gui.ArmazemGUI;
import com.intellectualcrafters.plot.api.PlotAPI;
import com.intellectualcrafters.plot.object.Plot;
import com.intellectualcrafters.plot.object.PlotId;
import com.intellectualcrafters.plot.util.UUIDHandler;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;

public class ArmazemCommand implements CommandExecutor {

    private final JArmazemPlugin plugin;
    private final IArmazemService service;
    private final ArmazemGUI gui;
    private final PlotAPI plotAPI;

    @SuppressWarnings("deprecation")
    public ArmazemCommand(JArmazemPlugin plugin, IArmazemService service, ArmazemGUI gui) {
        this.plugin = plugin;
        this.service = service;
        this.gui = gui;
        this.plotAPI = new PlotAPI(plugin);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage(color("&cApenas jogadores podem usar este comando."));
            return true;
        }

        Player player = (Player) sender;

        String permBase = plugin.getConfig().getString("armazem.comando.permissao", "armazem.usar");
        if (!player.hasPermission(permBase)) {
            player.sendMessage(msg("sem-permissao"));
            return true;
        }

        if (args.length == 0) {
            handleOpen(player);
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "add":
                handleAdd(player, args);
                break;
            case "remove":
                handleRemove(player, args);
                break;
            case "reload":
                handleReload(player);
                break;
            default:
                sendHelp(player);
                break;
        }

        return true;
    }

    // ==========================================
    //   /armazem
    // ==========================================

    private void handleOpen(Player player) {
        Plot plot = plotAPI.getPlot(player);
        if (plot == null) {
            player.sendMessage(msg("plot-invalida"));
            return;
        }

        if (plot.owner == null) {
            player.sendMessage(msg("plot-invalida"));
            return;
        }

        // Resolve nome do dono via UUIDHandler (funciona offline)
        String ownerName = UUIDHandler.getName(plot.owner);
        if (ownerName == null) {
            player.sendMessage(msg("plot-invalida"));
            return;
        }

        String accessorName = player.getName();

        // Compara por nome, não por UUID
        boolean isDono = accessorName.equalsIgnoreCase(ownerName);
        boolean isAmigo = service.isAmigo(ownerName, accessorName);

        if (!isDono && !isAmigo) {
            player.sendMessage(msg("plot-dono"));
            return;
        }

        PlotId plotId = plot.getId();

        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            Armazem armazem = service.getOrCreateArmazem(ownerName, plotId);

            plugin.getFarmScannerService().scan(armazem);

            // Atualiza a produção antes de abrir a GUI
            plugin.getProductionService().updateProduction(armazem);

            plugin.getRepository().saveArmazem(armazem);

            for (ArmazemCrops crop : armazem.getCrops()) {
                plugin.getRepository().saveCrop(armazem.getOwner(), crop);
            }

            // O objeto em memória já foi atualizado, então a GUI exibirá os valores corretos
            Bukkit.getScheduler().runTask(plugin, () -> gui.open(player, armazem));
        });
    }

    // ==========================================
    //   /armazem add <player>
    // ==========================================

    private void handleAdd(Player player, String[] args) {
        String permAdd = plugin.getConfig().getString("armazem.permissoes.add", "armazem.add");
        if (!player.hasPermission(permAdd)) {
            player.sendMessage(msg("sem-permissao-add"));
            return;
        }

        if (args.length < 2) {
            sendHelp(player);
            return;
        }

        Player target = Bukkit.getPlayer(args[1]);
        if (target == null) {
            player.sendMessage(msg("player-nao-encontrado").replace("{player}", args[1]));
            return;
        }

        if (target.getUniqueId().equals(player.getUniqueId())) {
            player.sendMessage(color("&cVocê não pode se adicionar como amigo."));
            return;
        }

        service.addAmigo(player.getName(), target.getName());
    }

    // ==========================================
    //   /armazem remove <player>
    // ==========================================

    private void handleRemove(Player player, String[] args) {
        String permRemove = plugin.getConfig().getString("armazem.permissoes.remove", "armazem.remove");
        if (!player.hasPermission(permRemove)) {
            player.sendMessage(msg("sem-permissao-remove"));
            return;
        }

        if (args.length < 2) {
            sendHelp(player);
            return;
        }

        Player target = Bukkit.getPlayer(args[1]);
        if (target == null) {
            player.sendMessage(msg("player-nao-encontrado").replace("{player}", args[1]));
            return;
        }

        service.removeAmigo(player.getName(), target.getName());
    }

    // ==========================================
    //   /armazem reload
    // ==========================================

    private void handleReload(Player player) {
        String permReload = plugin.getConfig().getString("armazem.permissoes.reload", "armazem.reload");
        if (!player.hasPermission(permReload)) {
            player.sendMessage(msg("sem-permissao-reload"));
            return;
        }

        plugin.reloadConfig();
        player.sendMessage(msg("reload-sucesso"));
    }

    // ==========================================
    //   HELPERS
    // ==========================================

    private void sendHelp(Player player) {
        List<String> helpLines = plugin.getConfig().getStringList("armazem.mensagens.help");
        for (String line : helpLines) {
            player.sendMessage(color(line));
        }
    }

    private String msg(String key) {
        return color(plugin.getConfig().getString("armazem.mensagens." + key, "&cMensagem não configurada."));
    }

    private String color(String text) {
        return ChatColor.translateAlternateColorCodes('&', text);
    }
}