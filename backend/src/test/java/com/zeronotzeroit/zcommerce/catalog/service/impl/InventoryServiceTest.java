package com.zeronotzeroit.zcommerce.catalog.service.impl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.zeronotzeroit.zcommerce.authentication.*;
import com.zeronotzeroit.zcommerce.catalog.repository.CatalogRepository;
import com.zeronotzeroit.zcommerce.catalog.repository.InventoryEditRepository;
import com.zeronotzeroit.zcommerce.catalog.repository.InventoryRepository;
import com.zeronotzeroit.zcommerce.repository.*;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class InventoryServiceTest {
    private final InventoryRepository rows = mock(InventoryRepository.class);
    private final InventoryEditRepository edits = mock(InventoryEditRepository.class);
    private final InventoryServiceImpl service = new InventoryServiceImpl(rows, edits, mock(CatalogRepository.class));
    private final StaffPrincipal shop = new StaffPrincipal(StaffRole.VENDOR, "padma", 1, "test", "test-only", 0, com.zeronotzeroit.zcommerce.access.model.Features.ceiling(StaffRole.VENDOR));

    @Test void archiveChecksStoredOwnerBeforeWritingOrAuditing() {
        when(rows.lock("a")).thenReturn(new InventoryRepository.LockedProduct("berry", 1, true));
        assertEquals(403, assertThrows(ResponseStatusException.class, () -> service.archive("a", shop)).getStatusCode().value());
        verify(rows, never()).archive(any());
        verifyNoInteractions(edits);
    }

    @Test void repeatedArchiveIsIdempotent() {
        when(rows.lock("a")).thenReturn(new InventoryRepository.LockedProduct("padma", 0, false));
        service.archive("a", shop);
        verify(rows, never()).archive(any());
        verifyNoInteractions(edits);
    }
}
