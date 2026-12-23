package com.community.lostfound.service;

import com.community.lostfound.dto.CreateFoundItemRequest;
import com.community.lostfound.entity.FoundItem;
import com.community.lostfound.repository.FoundItemRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class FoundItemService {

    private final FoundItemRepository foundItemRepository;

    public FoundItemService(FoundItemRepository foundItemRepository) {
        this.foundItemRepository = foundItemRepository;
    }

    @Transactional(readOnly = true)
    public List<FoundItem> listFoundItems() {
        return foundItemRepository.findAll(Sort.by(Sort.Direction.DESC, "id"));
    }

    @Transactional
    public FoundItem createFoundItem(CreateFoundItemRequest request) {
        FoundItem item = new FoundItem(
                request.category(),
                request.location(),
                request.foundDate(),
                request.description()
        );
        return foundItemRepository.save(item);
    }
}
