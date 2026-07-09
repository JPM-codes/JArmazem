package com.github.jpmcodes.armazem.listeners;

import com.github.jpmcodes.armazem.JArmazemPlugin;
import com.intellectualcrafters.plot.api.PlotAPI;
import com.intellectualcrafters.plot.object.Plot;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.entity.Item;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockGrowEvent;
import org.bukkit.event.entity.ItemSpawnEvent;

import java.util.*;

public class GeneralListener implements Listener {

    private final PlotAPI plotAPI;


    private static final Set<Material> CROPS = EnumSet.of(
            Material.CROPS,
            Material.CARROT,
            Material.POTATO,
            Material.NETHER_WARTS,
            Material.CACTUS
    );

    @SuppressWarnings("deprecation")
    public GeneralListener(JArmazemPlugin plugin) {
        this.plotAPI = new PlotAPI(plugin);
    }

    @EventHandler
    public void onItemSpawn(ItemSpawnEvent event) {
        Item item = event.getEntity();
        Material type = item.getItemStack().getType();
        // Só nos materiais configurados
        if (!CROPS.contains(type)) return;

        // Verifica se está num plot
        Plot plot = plotAPI.getPlot(event.getLocation());
        if (plot == null) return;

        item.remove();
        event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockGrow(BlockGrowEvent event) {

        Block block = event.getBlock();

        if (!CROPS.contains(block.getType())) {
            return;
        }

        Plot plot = plotAPI.getPlot(block.getLocation());

        if (plot == null) {
            return;
        }
        event.setCancelled(true);

        resetState(block.getState());
    }

    private void resetState(BlockState state) {
        state.getData().setData((byte) 0);
        state.update(true, false);
    }
}