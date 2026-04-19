package com.izanami.management_inventory.service;

import com.izanami.management_inventory.dto.CreateProductRequest;
import com.izanami.management_inventory.entity.Product;
import com.izanami.management_inventory.exception.InsufficientStockException;
import com.izanami.management_inventory.exception.ProductNotFoundException;
import com.izanami.management_inventory.repository.ProductRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Single-threaded unit tests for ProductService.
 * Concurrency is intentionally NOT tested here.
 */
class ProductServiceTest {

    private ProductRepository repository;
    private ProductService service;

    @BeforeEach
    void setUp() {
        repository = mock(ProductRepository.class);
        service = new ProductService(repository);
    }

    @Test
    void createProduct_persistsAndReturnsEntity() {
        CreateProductRequest req = new CreateProductRequest("Widget", 10);
        when(repository.save(any(Product.class))).thenAnswer(inv -> {
            Product p = inv.getArgument(0);
            p.setId(1L);
            return p;
        });

        Product result = service.createProduct(req);

        assertThat(result.getId()).isEqualTo(1L);
        assertThat(result.getName()).isEqualTo("Widget");
        assertThat(result.getStock()).isEqualTo(10);
    }

    @Test
    void decrementStock_reducesStockWhenSufficient() {
        Product existing = Product.builder().id(1L).name("Widget").stock(5).build();
        when(repository.findById(1L)).thenReturn(Optional.of(existing));
        when(repository.save(any(Product.class))).thenAnswer(inv -> inv.getArgument(0));

        Product result = service.decrementStock(1L, 3);

        assertThat(result.getStock()).isEqualTo(2);
    }

    @Test
    void decrementStock_throwsWhenInsufficient() {
        Product existing = Product.builder().id(1L).name("Widget").stock(2).build();
        when(repository.findById(1L)).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> service.decrementStock(1L, 5))
                .isInstanceOf(InsufficientStockException.class);

        verify(repository, never()).save(any());
        assertThat(existing.getStock()).isEqualTo(2);
    }

    @Test
    void getProduct_throwsWhenMissing() {
        when(repository.findById(42L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getProduct(42L))
                .isInstanceOf(ProductNotFoundException.class);
    }
}
