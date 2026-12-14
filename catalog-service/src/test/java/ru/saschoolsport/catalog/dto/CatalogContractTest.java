package ru.saschoolsport.catalog.dto;

import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.models.media.Schema;
import org.junit.jupiter.api.Test;
import ru.saschoolsport.contracts.catalog.GetModelsInfo;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

class CatalogContractTest {

    @Test
    void preservesTheAvailabilityFlagInBothDirections() {
        var mapper = JsonMapper.builder().build();
        var request = mapper.readValue("""
                {"name":"Ski","brand":"Atomic","pricePerHour":10,"isAvailable":false,
                 "categoryId":"10000000-0000-4000-8000-000000000001"}
                """, CatalogModel.Request.class);
        assertThat(request.isAvailable()).isFalse();
        var json = mapper.valueToTree(CatalogModel.Response.builder().isAvailable(request.isAvailable()).build());
        assertThat(json.has("isAvailable")).isTrue();
        assertThat(json.has("available")).isFalse();
    }

    @Test
    void swaggerDistinguishesPublicAndInternalModels() {
        var converters = ModelConverters.getInstance(true);
        var catalog = converters.readAll(GetModels.Response.class);
        var internal = converters.readAll(GetModelsInfo.Response.class);
        assertThat(catalog).containsKeys("GetModelsResponse", "ModelDto");
        assertThat(internal).containsKeys("GetModelsInfoInternalResponse", "GetModelsInfoModelDto");
        Schema<?> model = catalog.get("ModelDto");
        Schema<?> info = internal.get("GetModelsInfoModelDto");
        assertThat(model.getProperties().keySet()).contains("name", "category", "isAvailable");
        assertThat(info.getProperties().keySet()).contains("itemName", "categoryId");
    }
}
