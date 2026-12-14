package ru.saschoolsport.order.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import ru.saschoolsport.contracts.promocode.ReleasePromocode;
import ru.saschoolsport.contracts.promocode.UsePromocode;
import ru.saschoolsport.web.InternalApiKeyFeignConfig;

@FeignClient(name = "promocode-service", configuration = InternalApiKeyFeignConfig.class)
public interface PromocodeServiceClient {

    @PostMapping("/v1/internal/promocodes/use")
    UsePromocode.Response usePromocode(@RequestBody UsePromocode.Request request);

    @PostMapping("/v1/internal/promocodes/release")
    void releasePromocode(@RequestBody ReleasePromocode.Request request);
}
