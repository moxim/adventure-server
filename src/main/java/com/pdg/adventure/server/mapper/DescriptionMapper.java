package com.pdg.adventure.server.mapper;

import org.springframework.stereotype.Service;

import com.pdg.adventure.api.Mapper;
import com.pdg.adventure.server.engine.RunContext;
import com.pdg.adventure.model.Word;
import com.pdg.adventure.model.basic.DescriptionData;
import com.pdg.adventure.server.support.DescriptionProvider;

@Service
public class DescriptionMapper implements Mapper<DescriptionData, DescriptionProvider> {



    @Override
    public DescriptionProvider mapToBO(DescriptionData aDescriptionData, RunContext aRun) {
        Word noun = aDescriptionData.getNoun();
        DescriptionProvider result = new DescriptionProvider(noun == null ? "" : noun.getText());
        result.setId(aDescriptionData.getId());
        String adjective = aDescriptionData.getAdjective() == null ? "" : aDescriptionData.getAdjective().getText();
        result.setAdjective(adjective);
        result.setShortDescription(aDescriptionData.getShortDescription());
        result.setLongDescription(aDescriptionData.getLongDescription());
        return result;
    }

}
