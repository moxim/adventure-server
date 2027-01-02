package com.pdg.adventure.model.action;

import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.convert.MappingMongoConverter;
import org.springframework.data.mongodb.core.convert.NoOpDbRefResolver;
import org.springframework.data.mongodb.core.mapping.MongoMappingContext;

import static org.assertj.core.api.Assertions.assertThat;

class InventoryActionDataTest {

    /** The action once had two fields that never did anything; old adventures and export files may still hold them. */
    @Test
    void theFormerFields_areIgnored() {
        MappingMongoConverter converter =
                new MappingMongoConverter(NoOpDbRefResolver.INSTANCE, new MongoMappingContext());
        converter.afterPropertiesSet();

        InventoryActionData data = converter.read(InventoryActionData.class,
                new Document("_id", "i1").append("messageConsumerId", "m").append("containerProviderId", null));

        assertThat(data.getId()).isEqualTo("i1");
    }
}
