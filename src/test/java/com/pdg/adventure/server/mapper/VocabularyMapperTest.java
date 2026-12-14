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
import com.pdg.adventure.server.support.MapperSupporter;
import com.pdg.adventure.server.vocabulary.Vocabulary;

@ExtendWith(MockitoExtension.class)
class VocabularyMapperTest {

    @Mock
    private MapperSupporter mapperSupporter;

    private VocabularyMapper vocabularyMapper;

    @BeforeEach
    void setUp() {
        when(mapperSupporter.getVocabulary()).thenReturn(new Vocabulary());
        vocabularyMapper = new VocabularyMapper(mapperSupporter);
    }

    @Test
    void mapToBO_takesOverTheWords() {
        // given
        final Mapper<VocabularyData, Vocabulary> sut = vocabularyMapper;
        VocabularyData vocabularyData = new VocabularyData();
        vocabularyData.createWord("word1", Word.Type.NOUN);

        // when
        when(mapperSupporter.getVocabulary()).thenReturn(new Vocabulary());
        final Vocabulary vocabulary1 = sut.mapToBO(vocabularyData);

        // then
        assertThat(vocabulary1).isNotNull();
        assertThat(vocabulary1.findSynonym("word1")).isNull();
        assertThat(vocabulary1.findWord("word1")).isNotNull();
    }
}
