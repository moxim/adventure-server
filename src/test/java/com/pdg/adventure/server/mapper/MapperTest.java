package com.pdg.adventure.server.mapper;

import java.lang.reflect.Method;
import java.util.Arrays;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class MapperTest {

    @Test
    void mapsOnlyFromDataToRuntimeObjects() {
        assertThat(Arrays.stream(Mapper.class.getMethods()).map(Method::getName))
                .containsExactlyInAnyOrder("mapToBO", "mapToBOs");
    }
}
