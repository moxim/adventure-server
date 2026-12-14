package com.pdg.adventure.server.mapper;

import org.springframework.stereotype.Service;

import com.pdg.adventure.api.Mapper;
import com.pdg.adventure.model.Word;
import com.pdg.adventure.model.basic.DescriptionData;
import com.pdg.adventure.server.annotation.AutoRegisterMapper;
import com.pdg.adventure.server.support.DescriptionProvider;
import com.pdg.adventure.server.support.MapperSupporter;

@Service
@AutoRegisterMapper(priority = 15, description = "Core description mapping")
public class DescriptionMapper implements Mapper<DescriptionData, DescriptionProvider> {

    private final MapperSupporter mapperSupporter;

    public DescriptionMapper(MapperSupporter aMapperSupporter) {
        mapperSupporter = aMapperSupporter;
    }

    @Override
    public DescriptionProvider mapToBO(DescriptionData aDescriptionData) {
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
