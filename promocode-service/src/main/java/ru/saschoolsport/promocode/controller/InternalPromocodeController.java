package ru.saschoolsport.promocode.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.saschoolsport.promocode.dto.ReleasePromocodeRequest;
import ru.saschoolsport.promocode.dto.UsePromocodeRequest;
import ru.saschoolsport.promocode.dto.UsePromocodeResponse;
import ru.saschoolsport.promocode.service.PromocodeService;

@RestController
@RequestMapping("/v1/internal/promocodes")
@RequiredArgsConstructor
public class InternalPromocodeController {

    private final PromocodeService promocodeService;

    @PostMapping("/use")
    public ResponseEntity<UsePromocodeResponse> use(@Valid @RequestBody UsePromocodeRequest request) {
        return ResponseEntity.ok(promocodeService.use(request));
    }

    @PostMapping("/release")
    public ResponseEntity<Void> release(@Valid @RequestBody ReleasePromocodeRequest request) {
        promocodeService.release(request.getPromocodeId(), request.getUserId());
        return ResponseEntity.noContent().build();
    }
}
