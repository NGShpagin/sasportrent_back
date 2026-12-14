package ru.saschoolsport.promocode.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.saschoolsport.contracts.promocode.ReleasePromocode;
import ru.saschoolsport.contracts.promocode.UsePromocode;
import ru.saschoolsport.promocode.service.PromocodeService;

@RestController
@RequestMapping("/v1/internal/promocodes")
@RequiredArgsConstructor
public class InternalPromocodeController {

    private final PromocodeService promocodeService;

    @PostMapping("/use")
    public ResponseEntity<UsePromocode.Response> use(@Valid @RequestBody UsePromocode.Request request) {
        return ResponseEntity.ok(promocodeService.use(request));
    }

    @PostMapping("/release")
    public ResponseEntity<Void> release(@Valid @RequestBody ReleasePromocode.Request request) {
        promocodeService.release(request.promocodeId(), request.userId());
        return ResponseEntity.noContent().build();
    }
}
