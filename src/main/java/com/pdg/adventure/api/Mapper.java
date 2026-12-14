package com.pdg.adventure.api;

import java.util.ArrayList;
import java.util.List;

public interface Mapper<DO, BO> {
    BO mapToBO(DO from);

    default List<BO> mapToBOs(List<DO> aDataObjectList) {
        List<BO> result = new ArrayList<BO>(aDataObjectList.size());
        for (DO dataObject : aDataObjectList) {
            result.add(mapToBO(dataObject));
        }
        return result;
    }
}
