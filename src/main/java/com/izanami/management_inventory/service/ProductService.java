package com.izanami.management_inventory.service;

import com.izanami.management_inventory.dto.CreateProductRequest;
import com.izanami.management_inventory.entity.Product;
import com.izanami.management_inventory.exception.InsufficientStockException;
import com.izanami.management_inventory.exception.ProductNotFoundException;
import com.izanami.management_inventory.repository.ProductRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.springframework.data.jpa.domain.AbstractPersistable_.id;

/**
 * Core inventory logic.
 *
 * KNOWN LIMITATION (intentional):
 * The stock decrement is implemented as a non-atomic read-modify-write:
 *   1. Load product from DB
 *   2. Validate current stock >= quantity
 *   3. Subtract and save
 *
 * Under concurrent requests two threads can both read the same value,
 * both pass validation, and both write a decremented value, producing
 * lost updates and potentially negative stock.
 *
 * This is NOT fixed on purpose. See README for exercise hooks.
 */
@Service
public class ProductService {

    private static final Logger log = LoggerFactory.getLogger(ProductService.class);

    private final ProductRepository productRepository;

    public ProductService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    @Transactional
    public Product createProduct(CreateProductRequest request) {
        log.info("Creating product name={} stock={}", request.getName(), request.getStock());
        Product product = Product.builder()
                .name(request.getName())
                .stock(request.getStock())
                .build();
        return productRepository.save(product);
    }

    @Transactional(readOnly = true)
    public Product getProduct(Long id) {
        log.info("Fetching product id={}", id);
        return productRepository.findById(id)
                .orElseThrow(() -> new ProductNotFoundException(id));
    }

    @Transactional(readOnly = true)
    public List<Product> getAllProducts() {
        log.info("Fetching all products");
        return productRepository.findAll();
    }

    @Transactional
    public Product updateStock(Long id, int newStock) {
        log.info("Updating stock for product id={} -> newStock={}", id, newStock);
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new ProductNotFoundException(id));
        product.setStock(newStock);
        return productRepository.save(product);
    }

    /**
     * Decrement stock for a product.
     *
     * INTENTIONALLY NOT ATOMIC. Do not add locking here — that is an exercise.
     */
    @Transactional
    public Product decrementStock(Long id, int quantity) {
        log.info("Decrement request received productId={} quantity={}", id, quantity);

        // Step 1: read
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new ProductNotFoundException(id));

        int currentStock = product.getStock();
        log.debug("Stock BEFORE decrement productId={} stock={}", id, currentStock);

        // Step 2: validate
        if (currentStock < quantity) {
            log.warn("Insufficient stock productId={} current={} requested={}", id, currentStock, quantity);
            throw new InsufficientStockException(id, currentStock, quantity);
        }

        // Step 3: decrement (in memory)
        int newStock = currentStock - quantity;
        product.setStock(newStock);

        // Step 4: save
        Product saved = productRepository.save(product);
        log.debug("Stock AFTER decrement productId={} stock={}", id, saved.getStock());

        return saved;
    }
}
