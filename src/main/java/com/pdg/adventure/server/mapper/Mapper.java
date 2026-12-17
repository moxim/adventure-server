package com.pdg.adventure.server.mapper;

import java.util.ArrayList;
import java.util.List;

import com.pdg.adventure.server.engine.RunContext;

/** Maps stored data to the runtime object of one run; run state comes from {@code aRun}, not from the mapper. */
public interface Mapper<DO, BO> {
    BO mapToBO(DO from, RunContext aRun);

    default List<BO> mapToBOs(List<DO> aDataObjectList, RunContext aRun) {
        List<BO> result = new ArrayList<>(aDataObjectList.size());
        for (DO dataObject : aDataObjectList) {
            result.add(mapToBO(dataObject, aRun));
        }
        return result;
    }
}
