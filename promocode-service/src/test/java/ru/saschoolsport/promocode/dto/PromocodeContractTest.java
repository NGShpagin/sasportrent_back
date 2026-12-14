package ru.saschoolsport.promocode.dto;

import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.models.media.Schema;
import org.junit.jupiter.api.Test;
import ru.saschoolsport.contracts.promocode.UsePromocode;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class PromocodeContractTest {

    @Test
    void swaggerDescribesTheDiscountLineReturnedToTheClient() {
        var schemas = ModelConverters.getInstance(true).readAll(CheckPromocode.Response.class);
        Schema<?> response = schemas.get("Response");
        var lines = response.getProperties().get("lines");
        assertThat(lines.getItems().get$ref()).isEqualTo("#/components/schemas/CheckPromocodeResponseLine");
        Schema<?> line = schemas.get("CheckPromocodeResponseLine");
        assertThat(line.getProperties().keySet())
                .containsExactlyInAnyOrder("lineId", "discountAmount");
    }

    @Test
    void checkResponseOnlyReturnsLineIdAndDiscountForEachItem() {
        var id = UUID.randomUUID();
        var source = new UsePromocode.Response(UUID.randomUUID(), 10, BigDecimal.TEN,
                List.of(new UsePromocode.Response.Line(id, BigDecimal.TEN)));
        var json = JsonMapper.builder().build().valueToTree(CheckPromocode.Response.from(source));
        var line = json.get("lines").get(0);
        assertThat(line.propertyNames()).containsExactlyInAnyOrder("lineId", "discountAmount");
        assertThat(line.get("lineId").asString()).isEqualTo(id.toString());
    }
}
