package com.github.jpmcodes.armazem.data.services;

import com.github.jpmcodes.armazem.data.models.Armazem;
import com.github.jpmcodes.armazem.data.models.ArmazemCrops;
import com.intellectualcrafters.plot.api.PlotAPI;
import com.intellectualcrafters.plot.object.Location;
import com.intellectualcrafters.plot.object.Plot;
import com.intellectualcrafters.plot.object.PlotId;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashMap;
import java.util.Map;

public class FarmScannerService implements IFarmScannerService {

    private final PlotAPI plotAPI;

    public FarmScannerService(JavaPlugin plugin) {
        this.plotAPI = new PlotAPI(plugin);
    }

    @Override
    public void scan(Armazem armazem) {
        Plot plot = plotAPI.getPlot(Bukkit.getPlayer(armazem.getOwner()));

        if (plot == null) {
            return;
        }

        Location bottom = plot.getBottom();
        Location top = plot.getTop();

        World world = Bukkit.getWorld(bottom.getWorld());

        if (world == null) {
            return;
        }

        Map<String, Integer> planted = new HashMap<>();

        for (int x = bottom.getX(); x <= top.getX(); x++) {
            for (int y = bottom.getY(); y <= top.getY(); y++) {
                for (int z = bottom.getZ(); z <= top.getZ(); z++) {

                    Block block = world.getBlockAt(x, y, z);

                    switch (block.getType()) {

                        case CROPS:
                            planted.merge(Material.WHEAT.name(), 1, Integer::sum);
                            break;

                        case CARROT:
                            planted.merge(Material.CARROT_ITEM.name(), 1, Integer::sum);
                            break;

                        case POTATO:
                            planted.merge(Material.POTATO_ITEM.name(), 1, Integer::sum);
                            break;

                        case NETHER_WARTS:
                            planted.merge(Material.NETHER_STALK.name(), 1, Integer::sum);
                            break;

                        case CACTUS:
                            // Conta apenas a base do cactus
                            if (block.getRelative(0, -1, 0).getType() != Material.CACTUS) {
                                planted.merge(Material.CACTUS.name(), 1, Integer::sum);
                            }
                            break;

                        default:
                            break;
                    }
                }
            }
        }

        for (ArmazemCrops crop : armazem.getCrops()) {
            crop.setPlanted(planted.getOrDefault(crop.getMaterial(), 0));
        }
    }
}