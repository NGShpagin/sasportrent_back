package ru.saschoolsport.catalog.service;

import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.saschoolsport.catalog.dto.CatalogItemIncludeDto;
import ru.saschoolsport.catalog.entity.Item;
import ru.saschoolsport.catalog.repository.ItemRepository;

import java.util.UUID;

@Service
@Slf4j
@RequiredArgsConstructor
public class CatalogService {

    private final ItemRepository itemRepository;

    @Transactional(readOnly = true)
    public CatalogItemIncludeDto getInternalItemInclude(UUID itemId) {
        Item item = itemRepository.findByIdAndDeletedAtIsNull(itemId)
                .orElseThrow(() -> new EntityNotFoundException("Catalog item not found: " + itemId));

        // Item has a LAZY reference to Model; this method is transactional to allow loading pricePerHour.
        var model = item.getModel();
        return new CatalogItemIncludeDto(item.getName(), model.getPricePerHour());
    }
}
