package com.pdg.adventure.server.storage.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.pdg.adventure.model.PictureContentData;
import com.pdg.adventure.model.PictureData;
import com.pdg.adventure.server.storage.repository.PictureContentRepository;
import com.pdg.adventure.server.storage.repository.PictureRepository;

class PictureServiceTest {

    private PictureRepository pictureRepository;
    private PictureContentRepository contentRepository;
    private PictureService service;

    @BeforeEach
    void setUp() {
        pictureRepository = mock(PictureRepository.class);
        contentRepository = mock(PictureContentRepository.class);
        service = new PictureService(pictureRepository, contentRepository);
    }

    private static PictureData picture(String id, String name) {
        PictureData picture = new PictureData();
        picture.setId(id);
        picture.setName(name);
        return picture;
    }

    @Test
    void save_withNewContent_savesContentBeforePictureAndLinksIt() {
        PictureData picture = picture("p1", "treasure");
        byte[] bytes = {1, 2, 3, 4};
        when(contentRepository.save(any(PictureContentData.class))).thenAnswer(call -> call.getArgument(0));

        service.save(picture, bytes);

        InOrder order = inOrder(contentRepository, pictureRepository);
        ArgumentCaptor<PictureContentData> content = ArgumentCaptor.forClass(PictureContentData.class);
        order.verify(contentRepository).save(content.capture());
        order.verify(pictureRepository).save(picture);
        assertThat(content.getValue().getContent()).containsExactly(bytes);
        assertThat(content.getValue().getId()).isNotBlank();
        assertThat(picture.getPictureContent()).isSameAs(content.getValue());
        assertThat(picture.imageBytes()).containsExactly(bytes);
    }

    @Test
    void save_withNullContent_leavesTheStoredContentUntouched() {
        PictureData picture = picture("p1", "treasure");

        service.save(picture, null);

        verify(contentRepository, never()).save(any());
        verify(pictureRepository).save(picture);
    }

    @Test
    void save_replacingContent_reusesTheExistingContentDocumentId() {
        PictureData picture = picture("p1", "treasure");
        PictureContentData old = new PictureContentData();
        old.setId("c-old");
        old.setContent(new byte[] {9});
        picture.setPictureContent(old);
        when(contentRepository.save(any(PictureContentData.class))).thenAnswer(call -> call.getArgument(0));

        service.save(picture, new byte[] {1, 2});

        ArgumentCaptor<PictureContentData> content = ArgumentCaptor.forClass(PictureContentData.class);
        verify(contentRepository).save(content.capture());
        assertThat(content.getValue().getId()).isEqualTo("c-old");
        assertThat(content.getValue().getContent()).containsExactly(1, 2);
    }

    @Test
    void save_ofAPictureWithInlineLegacyBytes_movesThemToAContentDocument() {
        PictureData picture = picture("p1", "treasure");
        picture.setLegacyContent(new byte[] {7, 7});
        when(contentRepository.save(any(PictureContentData.class))).thenAnswer(call -> call.getArgument(0));

        service.save(picture, new byte[] {1});

        assertThat(picture.getLegacyContent()).as("the inline copy is dropped").isNull();
        assertThat(picture.imageBytes()).containsExactly(1);
    }

    @Test
    void save_renamingALegacyPictureWithoutNewBytes_alsoMovesTheInlineBytes() {
        PictureData picture = picture("p1", "treasure");
        picture.setLegacyContent(new byte[] {7, 7});
        when(contentRepository.save(any(PictureContentData.class))).thenAnswer(call -> call.getArgument(0));

        service.save(picture, null);

        ArgumentCaptor<PictureContentData> content = ArgumentCaptor.forClass(PictureContentData.class);
        verify(contentRepository).save(content.capture());
        assertThat(content.getValue().getContent()).containsExactly(7, 7);
        assertThat(picture.getLegacyContent()).isNull();
        assertThat(picture.getPictureContent()).isSameAs(content.getValue());
    }

    @Test
    void delete_deletesTheContentThenThePicture() {
        PictureData picture = picture("p1", "treasure");
        PictureContentData content = new PictureContentData();
        content.setId("content-1");
        picture.setPictureContent(content);
        when(pictureRepository.findById("p1")).thenReturn(Optional.of(picture));

        service.delete("p1");

        InOrder order = inOrder(contentRepository, pictureRepository);
        order.verify(contentRepository).deleteById("content-1");
        order.verify(pictureRepository).delete(picture);
    }

    @Test
    void delete_ofAnUnknownPicture_doesNothing() {
        when(pictureRepository.findById("nope")).thenReturn(Optional.empty());

        service.delete("nope");

        verify(pictureRepository, never()).delete(any());
        verify(contentRepository, never()).deleteById(any());
    }

    @Test
    void delete_ofAPictureWithoutContent_deletesIt() {
        PictureData picture = picture("p1", "treasure");
        when(pictureRepository.findById("p1")).thenReturn(Optional.of(picture));

        service.delete("p1");

        verify(contentRepository, never()).deleteById(any());
        verify(pictureRepository).delete(picture);
    }
}
