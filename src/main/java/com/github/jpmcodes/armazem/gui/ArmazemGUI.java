package com.github.jpmcodes.armazem.gui;

import com.github.jpmcodes.armazem.JArmazemPlugin;
import com.github.jpmcodes.armazem.data.models.Armazem;
import com.github.jpmcodes.armazem.data.models.ArmazemCrops;
import com.github.jpmcodes.armazem.data.services.IArmazemService;
import com.github.jpmcodes.armazem.utils.NumberFormatter;
import com.intellectualcrafters.plot.api.PlotAPI;
import com.intellectualcrafters.plot.object.Plot;
import com.intellectualcrafters.plot.util.UUIDHandler;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.*;

public class ArmazemGUI implements Listener {

    private final JArmazemPlugin plugin;
    private final IArmazemService service;

    private final Map<UUID, Inventory> openInventories = new HashMap<>();
    private final Map<UUID, Integer> updateTasks = new HashMap<>();
    private final Map<UUID, Boolean> refreshing = new HashMap<>();
    private final PlotAPI plotAPI;


    public ArmazemGUI(JArmazemPlugin plugin, IArmazemService service) {
        this.plugin = plugin;
        this.service = service;
        this.plotAPI = new PlotAPI(plugin);
    }

    // ==========================================
    //   ABRIR GUI
    // ==========================================

    public void open(Player player, Armazem armazem) {
        int size = plugin.getConfig().getInt("armazem.size", 6) * 9;
        String title = color(plugin.getConfig().getString("armazem.title", "&7Armazem &f{player}")
                .replace("{player}", player.getName()));

        Inventory inv = Bukkit.createInventory(null, size, title);

        // Preenche os crops
        List<ArmazemCrops> crops = armazem.getCrops();
        for (int i = 0; i < crops.size() && i < size - 9; i++) {
            ArmazemCrops crop = crops.get(i);
            inv.setItem(i, buildCropItem(crop));
        }

        // Botão vender tudo
        inv.setItem(getSlot("botao-vender"), buildButton("botao-vender"));

        // Botão fechar
        inv.setItem(getSlot("botao-fechar"), buildButton("botao-fechar"));

        openInventories.put(player.getUniqueId(), inv);
        player.openInventory(inv);

        int taskId = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (player.isOnline() && openInventories.containsKey(player.getUniqueId())) {
                // ✅ CORREÇÃO: Vamos buscar sempre o Plot e o dono atual do inventário
                Plot plot = plotAPI.getPlot(player);
                if (plot != null && plot.owner != null) {
                    String owner = UUIDHandler.getName(plot.owner);
                    if (owner != null) {
                        Armazem armazemAtual = service.getOrCreateArmazem(owner, plot.getId());
                        plugin.getProductionService().updateProduction(armazemAtual);
                    }
                }
                refreshGUI(player);
            }
        }, 40L, 40L).getTaskId();

        updateTasks.put(player.getUniqueId(), taskId);
    }

    // ==========================================
    //   EVENTOS
    // ==========================================

    @SuppressWarnings("deprecation")
    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) return;

        Player player = (Player) event.getWhoClicked();
        UUID uuid = player.getUniqueId();

        // Verifica pelo UUID no mapa, não por referência de inventário
        if (!openInventories.containsKey(uuid)) return;

        // Verifica se é o inventário correto pelo título
        String titulo = event.getInventory().getTitle();
        String esperado = color(plugin.getConfig().getString("armazem.title", "&7Armazem &f{player}")
                .replace("{player}", player.getName()));

        if (!titulo.equals(esperado)) return;

        event.setCancelled(true);

        int slot = event.getRawSlot();
        int slotVender = getSlot("botao-vender");
        int slotFechar = getSlot("botao-fechar");

        if (slot == slotFechar) {
            player.closeInventory();
            return;
        }

        if (slot == slotVender) {
            String permVender = plugin.getConfig().getString("armazem.botao-vender.permissao", "armazem.vendertudo");
            if (!player.hasPermission(permVender)) {
                player.sendMessage(msg());
                return;
            }

            player.closeInventory();
            Plot plot = plotAPI.getPlot(player);
            if (plot == null || plot.owner == null)
                return;
            String owner = UUIDHandler.getName(plot.owner);
            if (owner == null)
                return;
            Armazem armazem = service.getOrCreateArmazem(owner, plot.getId());
            plugin.getProductionService().updateProduction(armazem);
            Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> service.sellAll(player));
            return;
        }

        // Clique fora dos slots válidos (ex: área do player)
        if (slot >= event.getInventory().getSize()) return;

        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || clicked.getType() == Material.AIR) return;

        String material = clicked.getType().name();


        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            Plot plot = plotAPI.getPlot(player);

            if (plot == null || plot.owner == null) return;

            String owner = UUIDHandler.getName(plot.owner);
            if (owner == null) return;

            Armazem armazem = service.getOrCreateArmazem(owner, plot.getId());
            plugin.getProductionService().updateProduction(armazem);

            if (event.isRightClick()) {
                service.sellItem(player, material);
            } else if (event.isLeftClick()) {
                service.collectItem(player, material);
                player.closeInventory();
            }

            Bukkit.getScheduler().runTask(plugin, () -> {
                if (player.isOnline() && openInventories.containsKey(uuid)) {
                    refreshGUI(player);
                }
            });
        });
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player)) return;
        UUID uuid = event.getPlayer().getUniqueId();

        openInventories.remove(uuid);
        refreshing.remove(uuid);

        if (updateTasks.containsKey(uuid)) {
            Bukkit.getScheduler().cancelTask(updateTasks.remove(uuid));
        }
    }

    // ==========================================
    //   HELPERS
    // ==========================================

    private void refreshGUI(Player player) {
        UUID uuid = player.getUniqueId();

        // Verifica se o inventário ainda está aberto
        Inventory inv = openInventories.get(uuid);
        if (inv == null) return;

        // Busca o Plot e o Dono
        Plot plot = plotAPI.getPlot(player);
        if (plot == null || plot.owner == null) return;

        String owner = UUIDHandler.getName(plot.owner);
        if (owner == null) return;

        // Busca da MEMÓRIA de forma instantânea (Sem MySQL, sem Async)
        Armazem armazem = service.getOrCreateArmazem(owner, plot.getId());
        if (armazem == null) return;

        List<ArmazemCrops> crops = armazem.getCrops();
        int size = inv.getSize();

        // Atualiza os itens direto na interface
        for (int i = 0; i < size - 9; i++) {
            ItemStack current = inv.getItem(i);

            if (i < crops.size()) {
                ItemStack updated = buildCropItem(crops.get(i));

                // Só substitui se o item realmente mudou de valor/nome
                if (!itemsMatch(current, updated)) {
                    inv.setItem(i, updated);
                }
            } else if (current != null && current.getType() != Material.AIR) {
                inv.setItem(i, new ItemStack(Material.AIR));
            }
        }
    }

    private boolean itemsMatch(ItemStack a, ItemStack b) {
        if (a == b) return true;
        if (a == null || b == null) return false;
        if (a.getType() != b.getType()) return false;
        if (a.getType() == Material.AIR) return true;
        ItemMeta ma = a.getItemMeta();
        ItemMeta mb = b.getItemMeta();
        if (ma == mb) return true;
        if (ma == null || mb == null) return false;
        return Bukkit.getItemFactory().equals(ma, mb);
    }

    private ItemStack buildCropItem(ArmazemCrops crop) {
        Material mat = Material.getMaterial(crop.getMaterial());
        if (mat == null) mat = Material.PAPER;

        ConfigurationSection itens = plugin.getConfig().getConfigurationSection("armazem.itens");
        String nome = crop.getMaterial();
        double preco = 0.0;

        if (itens != null && itens.contains(crop.getMaterial())) {
            nome = color(itens.getString(crop.getMaterial() + ".nome", crop.getMaterial()));
            preco = itens.getDouble(crop.getMaterial() + ".preco", 0.0);
        }

        ItemStack item = new ItemStack(mat, 1);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(nome);

        List<String> lore = new ArrayList<>();
        lore.add(color("&7Quantidade: &f" + NumberFormatter.format(crop.getStored())));
        lore.add(color("&7Preço unit.: &2$&a" + String.format("%.2f", preco)));
        lore.add(color("&7Total: &2$&a" + NumberFormatter.format(preco * crop.getStored())));
        lore.add("");
        lore.add(color("&fClique Direito: &aVender"));
        lore.add(color("&fClique Esquerdo: &aColetar"));
        meta.setLore(lore);

        item.setItemMeta(meta);
        return item;
    }

    private ItemStack buildButton(String key) {
        String path = "armazem." + key;
        String matName = plugin.getConfig().getString(path + ".material", "STONE");
        Material mat = Material.getMaterial(matName);
        if (mat == null) mat = Material.STONE;

        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(color(plugin.getConfig().getString(path + ".nome", "")));

        List<String> lore = new ArrayList<>();
        List<String> configLore = plugin.getConfig().getStringList(path + ".lore");
        for (String line : configLore) {
            lore.add(color(line));
        }
        meta.setLore(lore);

        item.setItemMeta(meta);
        return item;
    }

    private int getSlot(String key) {
        return plugin.getConfig().getInt("armazem." + key + ".slot", 0);
    }

    private String msg() {
        return color(plugin.getConfig().getString("armazem.mensagens." + "sem-permissao-vendertudo", "&cMensagem não configurada."));
    }

    private String color(String text) {
        return ChatColor.translateAlternateColorCodes('&', text);
    }
}