package com.pdg.adventure.server.mapper;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.AssertionsForClassTypes.assertThat;
import static org.mockito.Mockito.when;

import com.pdg.adventure.api.Mapper;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.model.Word;
import com.pdg.adventure.server.engine.RunContext;
import com.pdg.adventure.server.engine.World;
import com.pdg.adventure.support.TestRuns;
import com.pdg.adventure.server.vocabulary.Vocabulary;

@ExtendWith(MockitoExtension.class)
class VocabularyMapperTest {
    private final World world = new World();
    private final RunContext run = TestRuns.with(world);

    private VocabularyMapper vocabularyMapper;

    @BeforeEach
    void setUp() {
        vocabularyMapper = new VocabularyMapper();
    }

    @Test
    void mapToBO_takesOverTheWords() {
        // given
        final Mapper<VocabularyData, Vocabulary> sut = vocabularyMapper;
        VocabularyData vocabularyData = new VocabularyData();
        vocabularyData.createWord("word1", Word.Type.NOUN);

        // when
        final Vocabulary vocabulary1 = sut.mapToBO(vocabularyData, run);

        // then
        assertThat(vocabulary1).isNotNull();
        assertThat(vocabulary1.findSynonym("word1")).isNull();
        assertThat(vocabulary1.findWord("word1")).isNotNull();
    }
}
