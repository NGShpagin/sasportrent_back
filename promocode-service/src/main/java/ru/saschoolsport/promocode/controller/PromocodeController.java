package ru.saschoolsport.promocode.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ru.saschoolsport.promocode.dto.*;
import ru.saschoolsport.promocode.service.PromocodeService;

import java.util.UUID;

@RestController
@RequestMapping("/")
@RequiredArgsConstructor
public class PromocodeController {

    private final PromocodeService promocodeService;

    @GetMapping("/v1/promocodes")
    public ResponseEntity<GetPromocodes.Response> getPromocodes(
            @RequestHeader(value = "X-User-Id") UUID userId,
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "size", defaultValue = "10") int size,
            @RequestParam(value = "sort_by", defaultValue = "updatedAt") String sortBy,
            @RequestParam(value = "sort_dir", defaultValue = "desc") String sortDir) {
        var request = new GetPromocodes.Request(page, size, sortBy, sortDir);
        return ResponseEntity.ok(GetPromocodes.Response.from(promocodeService.getPromocodes(request)));
    }

    @GetMapping("/v1/promocodes/{id}")
    public ResponseEntity<GetPromocode.Response> getPromocode(
            @RequestHeader(value = "X-User-Id") UUID userId,
            @PathVariable("id") UUID id) {
        return ResponseEntity.ok(promocodeService.getPromocode(id));
    }

    @PostMapping("/v1/promocodes")
    public ResponseEntity<CreatePromocode.Response> createPromocode(@RequestHeader(value = "X-User-Id") UUID userId,
                                                                   @Valid @RequestBody CreatePromocode.Request request) {
        return ResponseEntity.ok(promocodeService.createPromocode(request));
    }

    @PostMapping("/v1/promocodes/check")
    public ResponseEntity<CheckPromocode.Response> checkPromocode(
            @RequestHeader(value = "X-User-Id") UUID userId,
            @Valid @RequestBody CheckPromocode.Request request) {
        return ResponseEntity.ok(CheckPromocode.Response.from(
                promocodeService.preview(request.toUseRequest(userId))));
    }
}
