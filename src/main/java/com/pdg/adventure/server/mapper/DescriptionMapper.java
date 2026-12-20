package com.pdg.adventure.server.mapper;

import org.springframework.stereotype.Service;

import com.pdg.adventure.server.engine.RunContext;
import com.pdg.adventure.model.Word;
import com.pdg.adventure.model.basic.DescriptionData;
import com.pdg.adventure.server.support.DescriptionProvider;

@Service
public class DescriptionMapper implements Mapper<DescriptionData, DescriptionProvider> {



    @Override
    public DescriptionProvider mapToBO(DescriptionData aDescriptionData, RunContext aRun) {
        DescriptionProvider result = new DescriptionProvider(Word.rootText(aDescriptionData.getNoun()));
        result.setId(aDescriptionData.getId());
        result.setAdjective(Word.rootText(aDescriptionData.getAdjective()));
        result.setShownWords(textOf(aDescriptionData.getAdjective()), textOf(aDescriptionData.getNoun()));
        result.setShortDescription(aDescriptionData.getShortDescription());
        result.setLongDescription(aDescriptionData.getLongDescription());
        return result;
    }

    private static String textOf(Word aWordOrNull) {
        return aWordOrNull == null ? "" : aWordOrNull.getText();
    }

}
