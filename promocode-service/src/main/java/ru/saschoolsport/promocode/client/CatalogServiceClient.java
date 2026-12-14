package ru.saschoolsport.promocode.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import ru.saschoolsport.contracts.catalog.GetModelsInfo;
import ru.saschoolsport.web.InternalApiKeyFeignConfig;

@FeignClient(name = "catalog-service", configuration = InternalApiKeyFeignConfig.class)
public interface CatalogServiceClient {

    @PostMapping("/v1/internal/models/info")
    GetModelsInfo.Response getModelsInfo(@RequestBody GetModelsInfo.Request request);
}
