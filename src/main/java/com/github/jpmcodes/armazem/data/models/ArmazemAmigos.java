package com.github.jpmcodes.armazem.data.models;

import com.intellectualcrafters.plot.object.PlotId;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
public class ArmazemAmigos {
    private String friend;
    private PlotId plotId;
}
