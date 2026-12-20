package com.pdg.adventure.model.action;

import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.convert.MappingMongoConverter;
import org.springframework.data.mongodb.core.convert.NoOpDbRefResolver;
import org.springframework.data.mongodb.core.mapping.MongoMappingContext;

import static org.assertj.core.api.Assertions.assertThat;

/** A stored or hand-edited action without its "Which things" choice means the first one. */
class DoAllActionDataTest {

    @Test
    void withoutTheChoice_itMeansThingsHere() {
        assertThat(read(new Document()).getScope()).isEqualTo(DoAllScope.HERE);
    }

    @Test
    void withAnEmptyChoice_itMeansThingsHere() {
        DoAllActionData data = read(new Document("scope", null));

        assertThat(data.getScope()).isEqualTo(DoAllScope.HERE);
        assertThat(data.references()).isEmpty();
    }

    @Test
    void theChoice_isKept() {
        assertThat(read(new Document("scope", "WORN")).getScope()).isEqualTo(DoAllScope.WORN);
    }

    private static DoAllActionData read(Document aDocument) {
        MappingMongoConverter converter =
                new MappingMongoConverter(NoOpDbRefResolver.INSTANCE, new MongoMappingContext());
        converter.afterPropertiesSet();
        return converter.read(DoAllActionData.class, aDocument);
    }
}
