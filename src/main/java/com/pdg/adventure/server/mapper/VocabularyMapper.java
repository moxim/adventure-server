package com.pdg.adventure.server.mapper;

import org.springframework.stereotype.Service;

import java.util.Collection;

import com.pdg.adventure.api.Mapper;
import com.pdg.adventure.server.engine.RunContext;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.model.Word;
import com.pdg.adventure.server.vocabulary.Vocabulary;

@Service
public class VocabularyMapper implements Mapper<VocabularyData, Vocabulary> {



    @Override
    public Vocabulary mapToBO(VocabularyData from, RunContext aRun) {
        Vocabulary vocabulary = aRun.vocabulary();
        Collection<Word> words = from.getWords();
        vocabulary.setWords(words);

        return vocabulary;
    }
}
