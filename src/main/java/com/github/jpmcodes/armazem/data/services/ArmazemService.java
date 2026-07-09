package com.github.jpmcodes.armazem.data.services;

import com.github.jpmcodes.armazem.JArmazemPlugin;
import com.github.jpmcodes.armazem.data.models.Armazem;
import com.github.jpmcodes.armazem.data.models.ArmazemAmigos;
import com.github.jpmcodes.armazem.data.models.ArmazemCrops;
import com.github.jpmcodes.armazem.data.repositories.IArmazemRepository;
import com.github.jpmcodes.armazem.utils.NumberFormatter;
import com.intellectualcrafters.plot.api.PlotAPI;
import com.intellectualcrafters.plot.object.Plot;
import com.intellectualcrafters.plot.object.PlotId;
import com.intellectualcrafters.plot.util.UUIDHandler;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;

public class ArmazemService implements IArmazemService {

    private final JArmazemPlugin plugin;
    private final IArmazemRepository repository;
    private final Economy economy;
    private final PlotAPI plotAPI;

    @SuppressWarnings("deprecation")
    public ArmazemService(JArmazemPlugin plugin, IArmazemRepository repository, Economy economy) {
        this.plugin = plugin;
        this.repository = repository;
        this.economy = economy;
        this.plotAPI = new PlotAPI(plugin);
    }

    // ==========================================
    //   CICLO DE VIDA
    // ==========================================

    @Override
    public Armazem getOrCreateArmazem(String owner, PlotId plotId) {

        Optional<Armazem> existing = repository.findByOwner(owner);

        if (existing.isPresent()) {
            return existing.get();
        }

        List<ArmazemCrops> crops = new ArrayList<>();

        ConfigurationSection section =
                plugin.getConfig().getConfigurationSection("armazem.itens");

        if (section != null) {
            for (String material : section.getKeys(false)) {
                crops.add(new ArmazemCrops(material, 0, 0L));
            }
        }

        Armazem novo = new Armazem(
                owner,
                plotId,
                crops,
                new ArrayList<>()
        );

        repository.createArmazem(novo);

        for (ArmazemCrops crop : crops) {
            repository.saveCrop(owner, crop);
        }

        return novo;
    }

    @Override
    public void openArmazem(Player player) {
        // A abertura do GUI é responsabilidade do ArmazemGUI
        // O service só valida o acesso e carrega os dados
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            String owner = player.getName();
            Optional<Armazem> armazem = repository.findByOwner(owner);

            Bukkit.getScheduler().runTask(plugin, () -> {
                if (!armazem.isPresent()) {
                    player.sendMessage(msg("armazem-vazio"));
                    return;
                }

                plugin.getGui().open(player, armazem.get());
            });
        });
    }

    // ==========================================
    //   CROPS
    // ==========================================

    @Override
    public void addCrop(String owner, String material, long stored, int planted) {
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> repository.saveCrop(owner, new ArmazemCrops(material, planted, stored)));
    }

    @Override
    public void removeCrop(String owner, String material, long stored, int planted) {
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            Optional<Armazem> armazem = repository.findByOwner(owner);
            if (!armazem.isPresent()) return;

            List<ArmazemCrops> crops = armazem.get().getCrops();

            for (ArmazemCrops crop : crops) {
                if (!crop.getMaterial().equals(material)) continue;

                long novaQtd = crop.getStored() - stored;

                if (novaQtd <= 0) {
                    repository.deleteCrop(owner, material);
                } else {
                    crop.setStored(novaQtd);
                    repository.saveCrop(owner, crop);
                }
                break;
            }
        });
    }

    @Override
    public List<ArmazemCrops> getCrops(String owner) {
        // Síncrono — chamado internamente já em thread async
        return repository.findCropsByOwner(owner);
    }

    // ==========================================
    //   AMIGOS
    // ==========================================

    @Override
    public void addAmigo(String owner, String friend) {
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            if (repository.isAmigo(owner, friend)) {
                // Notifica o dono na main thread
                notifyPlayer(owner, msg("amigo-ja-adicionado").replace("{player}", nameOf(friend)));
                return;
            }

            Optional<Armazem> armazem = repository.findByOwner(owner);
            if (!armazem.isPresent()) return;

            ArmazemAmigos amigo = new ArmazemAmigos(friend, armazem.get().getPlotId());
            repository.addAmigo(owner, amigo);

            notifyPlayer(owner, msg("amigo-adicionado").replace("{player}", nameOf(friend)));
        });
    }

    @Override
    public void removeAmigo(String owner, String friend) {
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            if (!repository.isAmigo(owner, friend)) {
                notifyPlayer(owner, msg("amigo-nao-existe").replace("{player}", nameOf(friend)));
                return;
            }

            repository.removeAmigo(owner, friend);

            notifyPlayer(owner, msg("amigo-removido").replace("{player}", nameOf(friend)));
        });
    }

    @Override
    public boolean isAmigo(String owner, String friend) {
        return repository.isAmigo(owner, friend);
    }

    @Override
    public boolean canAccess(String accessor, String owner) {
        // Dono sempre pode acessar o próprio armazém
        if (accessor.equals(owner)) return true;
        return repository.isAmigo(owner, accessor);
    }

    // ==========================================
    //   VENDA
    // ==========================================

    @Override
    public void sellAll(Player player) {

        Plot plot = plotAPI.getPlot(player);
        if (plot == null || plot.owner == null) return;

        String owner = UUIDHandler.getName(plot.owner);
        if (owner == null) return;

        Optional<Armazem> opt = repository.findByOwner(owner);
        if (!opt.isPresent()) return;

        Armazem armazem = opt.get();

        double total = 0.0;

        ConfigurationSection itens = plugin.getConfig().getConfigurationSection("armazem.itens");
        if (itens == null) return;

        for (ArmazemCrops crop : armazem.getCrops()) {

            if (!itens.contains(crop.getMaterial())) continue;
            if (crop.getStored() <= 0) continue;

            double preco = itens.getDouble(crop.getMaterial() + ".preco", 0.0);

            double valor = preco * crop.getStored();
            total += valor;

            repository.deleteCrop(owner, crop.getMaterial());
            crop.setStored(0);
        }

        if (total <= 0) {
            player.sendMessage(msg("nao-tem-preco"));
            return;
        }

        economy.depositPlayer(player.getName(), total);

        repository.saveArmazem(armazem); // <- 1 único sync no final

        player.sendMessage(
                msg("tudo-vendido")
                        .replace("{total}", String.format("%.2f", total))
        );
    }

    @Override
    public void sellItem(Player player, String material) {

        Plot plot = plotAPI.getPlot(player);
        if (plot == null || plot.owner == null) {
            player.sendMessage(msg("plot-invalida"));
            return;
        }

        String owner = UUIDHandler.getName(plot.owner);
        if (owner == null) {
            player.sendMessage(msg("plot-invalida"));
            return;
        }

        String accessor = player.getName();

        if (!accessor.equalsIgnoreCase(owner) && !isAmigo(owner, accessor)) {
            player.sendMessage(msg("plot-dono"));
            return;
        }

        Armazem armazem = this.getOrCreateArmazem(owner, plot.getId());
        if (armazem == null) return;

        ConfigurationSection itens = plugin.getConfig().getConfigurationSection("armazem.itens");

        if (itens == null || !itens.contains(material)) {
            player.sendMessage(msg("nao-tem-preco"));
            return;
        }

        for (ArmazemCrops crop : armazem.getCrops()) {

            if (!crop.getMaterial().equals(material)) continue;
            if (crop.getStored() <= 0) continue;

            double preco = itens.getDouble(material + ".preco", 0.0);
            double valor = preco * crop.getStored();

            economy.depositPlayer(player.getName(), valor);

            String nomeCrop = itens.getString(material + ".nome", material);

            player.sendMessage(
                    msg("item-vendido")
                            .replace("{quantidade}", NumberFormatter.format(crop.getStored()))
                            .replace("{item}", nomeCrop.replace("&", "§"))
                            .replace("{valor}", NumberFormatter.format(valor))
            );

            repository.deleteCrop(owner, crop.getMaterial());
            crop.setStored(0);
            //player.closeInventory();
            return;
        }

        player.sendMessage(msg("armazem-vazio"));
    }

    @Override
    public void collectItem(Player player, String material) {

        Plot plot = plotAPI.getPlot(player);
        if (plot == null || plot.owner == null) {
            player.sendMessage(msg("plot-invalida"));
            return;
        }

        String owner = UUIDHandler.getName(plot.owner);
        if (owner == null) {
            player.sendMessage(msg("plot-invalida"));
            return;
        }

        String accessor = player.getName();

        if (!accessor.equalsIgnoreCase(owner) && !isAmigo(owner, accessor)) {
            player.sendMessage(msg("plot-dono"));
            return;
        }

        Armazem armazem = getOrCreateArmazem(owner, plot.getId());
        if (armazem == null) return;

        ConfigurationSection itens = plugin.getConfig().getConfigurationSection("armazem.itens");
        if (itens == null || !itens.contains(material)) {
            player.sendMessage(msg("nao-tem-preco"));
            return;
        }

        for (ArmazemCrops crop : armazem.getCrops()) {

            if (!crop.getMaterial().equalsIgnoreCase(material))
                continue;

            if (crop.getStored() <= 0)
                continue;

            Material mat = Material.getMaterial(material);
            if (mat == null) {
                player.sendMessage(msg("material-invalido"));
                return;
            }

            // Quantos itens desse material cabem no inventário
            int espaco = 0;

            for (ItemStack item : player.getInventory().getContents()) {

                if (item == null || item.getType() == Material.AIR) {
                    espaco += 64;
                    continue;
                }

                if (item.getType() == mat) {
                    espaco += item.getMaxStackSize() - item.getAmount();
                }
            }

            if (espaco <= 0) {
                player.sendMessage(msg("inventario-cheio"));
                return;
            }

            // Quantidade que será retirada do armazém
            int coletar = (int) Math.min(crop.getStored(), espaco);

            int restante = coletar;

            while (restante > 0) {

                int stack = Math.min(64, restante);

                player.getInventory().addItem(new ItemStack(mat, stack));

                restante -= stack;
            }

            crop.setStored(crop.getStored() - coletar);

            repository.saveCrop(owner, crop);

            player.updateInventory();

            if (coletar < espaco) {
                player.sendMessage(msg("coletado").replace("{quantidade}", String.valueOf(coletar)).replace("{item}", material));
            } else {
                player.sendMessage(msg("inventario-cheio"));
            }
            return;
        }
    }

    // ==========================================
    //   HELPERS
    // ==========================================

    private String msg(String key) {
        String raw = plugin.getConfig().getString("armazem.mensagens." + key, "&cMensagem não configurada.");
        return org.bukkit.ChatColor.translateAlternateColorCodes('&', raw);
    }

    private void notifyPlayer(String uuid, String message) {
        Bukkit.getScheduler().runTask(plugin, () -> {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null && player.isOnline()) {
                player.sendMessage(message);
            }
        });
    }

    private String nameOf(String uuid) {
        Player player = Bukkit.getPlayer(uuid);
        if (player != null) return player.getName();
        // Fallback: busca pelo histórico offline
        return Bukkit.getOfflinePlayer(uuid).getName();
    }
}