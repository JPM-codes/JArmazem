package com.github.jpmcodes.armazem.data.services;

import com.github.jpmcodes.armazem.data.models.Armazem;

public interface IProductionService {
    /**
     * Atualiza toda a produção do armazém.
     */
    void updateProduction(Armazem armazem);
}
