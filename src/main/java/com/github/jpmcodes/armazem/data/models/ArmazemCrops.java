package com.github.jpmcodes.armazem.data.models;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
public class ArmazemCrops {
    private String material;
    // Quantidade plantada
    private int planted;
    // Quantidade armazenada
    private long stored;
}
