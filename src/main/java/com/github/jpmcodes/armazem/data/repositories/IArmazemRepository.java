package com.github.jpmcodes.armazem.data.repositories;

import com.github.jpmcodes.armazem.data.models.Armazem;
import com.github.jpmcodes.armazem.data.models.ArmazemAmigos;
import com.github.jpmcodes.armazem.data.models.ArmazemCrops;
import com.intellectualcrafters.plot.object.PlotId;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface IArmazemRepository {

    // Armazem
    void createArmazem(Armazem armazem);
    Optional<Armazem> findByOwner(String owner);
    Optional<Armazem> findByPlotId(PlotId plotId);
    void saveArmazem(Armazem armazem);
    void deleteArmazem(String owner);

    // Crops
    void saveCrop(String owner, ArmazemCrops crop);
    void deleteCrop(String owner, String material);
    List<ArmazemCrops> findCropsByOwner(String owner);
    void updateLastProduction(String owner, long timestamp);
    void updatePlanted(String owner,
                       String material,
                       int planted);
    void addStored(String owner,
                   String material,
                   long amount);

    // Amigos
    void addAmigo(String owner, ArmazemAmigos amigo);
    void removeAmigo(String owner, String friend);
    List<ArmazemAmigos> findAmigosByOwner(String owner);
    boolean isAmigo(String owner, String friend);
}