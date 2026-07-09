package com.github.jpmcodes.armazem.data.models;

import com.intellectualcrafters.plot.object.PlotId;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@AllArgsConstructor
public class Armazem {
    private String owner;
    private PlotId plotId;
    private List<ArmazemCrops> crops;
    private List<ArmazemAmigos> amigos;
    private long lastProduction;

    public Armazem (String owner, PlotId plotId, List<ArmazemCrops> crops, List<ArmazemAmigos> amigos) {
        this.owner = owner;
        this.plotId = plotId;
        this.crops = crops;
        this.amigos = amigos;
        this.lastProduction = System.currentTimeMillis();
    }

}
