package com.github.jpmcodes.armazem.data.services;

import com.github.jpmcodes.armazem.data.models.Armazem;
import com.github.jpmcodes.armazem.data.models.ArmazemCrops;
import com.intellectualcrafters.plot.object.PlotId;
import org.bukkit.entity.Player;

import java.util.List;

public interface IArmazemService {

    // Ciclo de vida
    Armazem getOrCreateArmazem(String ownerName, PlotId plotId);
    void openArmazem(Player player);

    // Crops
    void addCrop(String owner, String material, long stored, int planted);
    void removeCrop(String owner, String material, long stored, int planted);
    List<ArmazemCrops> getCrops(String owner);

    // Amigos
    void addAmigo(String owner, String friend);
    void removeAmigo(String owner, String friend);
    boolean isAmigo(String owner, String friend);
    boolean canAccess(String accessor, String owner);

    // Venda
    void sellAll(Player player);
    void sellItem(Player player, String material);
    void collectItem(Player player, String material);
}