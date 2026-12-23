package com.community.lostfound.controller;

import com.community.lostfound.dto.CreateFoundItemRequest;
import com.community.lostfound.dto.FoundItemResponse;
import com.community.lostfound.entity.FoundItem;
import com.community.lostfound.service.FoundItemService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/found-items")
public class FoundItemController {

    private final FoundItemService foundItemService;

    public FoundItemController(FoundItemService foundItemService) {
        this.foundItemService = foundItemService;
    }

    @GetMapping
    public ResponseEntity<List<FoundItemResponse>> listFoundItems() {
        List<FoundItemResponse> items = foundItemService.listFoundItems().stream()
                .map(FoundItemResponse::from)
                .toList();
        return ResponseEntity.ok(items);
    }

    @PostMapping
    public ResponseEntity<FoundItemResponse> createFoundItem(
            @Valid @RequestBody CreateFoundItemRequest request) {
        FoundItem savedItem = foundItemService.createFoundItem(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(FoundItemResponse.from(savedItem));
    }
}
