package com.github.jpmcodes.armazem.data.services;

import com.github.jpmcodes.armazem.JArmazemPlugin;
import com.github.jpmcodes.armazem.data.models.Armazem;
import com.github.jpmcodes.armazem.data.models.ArmazemCrops;
import com.github.jpmcodes.armazem.data.repositories.IArmazemRepository;

public class ProductionService implements IProductionService {

    private final JArmazemPlugin plugin;
    private final IArmazemRepository repository;

    public ProductionService(JArmazemPlugin plugin,
                             IArmazemRepository repository) {
        this.plugin = plugin;
        this.repository = repository;
    }

    @Override
    public void updateProduction(Armazem armazem) {

        long now = System.currentTimeMillis();
        long elapsed = now - armazem.getLastProduction();

        if (elapsed <= 0) {
            return;
        }

        boolean updated = false;

        for (ArmazemCrops crop : armazem.getCrops()) {

            int growTime = plugin.getConfig().getInt(
                    "armazem.itens." + crop.getMaterial() + ".tempo"
            );

            if (growTime <= 0) {
                continue;
            }

            double productionPerSecond = (double) crop.getPlanted() / growTime;

            long produced = (long) (productionPerSecond * (elapsed / 1000D));

            if (produced <= 0) {
                continue;
            }
            crop.setStored(crop.getStored() + produced);
            repository.saveCrop(armazem.getOwner(), crop);

            updated = true;
        }

        if (updated) {
            armazem.setLastProduction(now);
            repository.saveArmazem(armazem);
        }
    }
}