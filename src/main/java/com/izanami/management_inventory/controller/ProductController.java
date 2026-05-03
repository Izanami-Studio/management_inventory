package com.izanami.management_inventory.controller;

import com.izanami.management_inventory.dto.CreateProductRequest;
import com.izanami.management_inventory.dto.DecrementStockRequest;
import com.izanami.management_inventory.dto.ProductResponse;
import com.izanami.management_inventory.dto.UpdateStockRequest;
import com.izanami.management_inventory.entity.Product;
import com.izanami.management_inventory.service.ProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/products")
@Tag(name = "Products", description = "Inventory management endpoints")
public class ProductController {

    private static final Logger log = LoggerFactory.getLogger(ProductController.class);

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @PostMapping
    @Operation(summary = "Create a product with initial stock")
    public ResponseEntity<ProductResponse> create(@Valid @RequestBody CreateProductRequest request) {
        log.info("POST /products name={} stock={}", request.getName(), request.getStock());
        Product created = productService.createProduct(request);
        return ResponseEntity.ok(ProductResponse.from(created));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a product by id")
    public ResponseEntity<ProductResponse> get(@PathVariable Long id) {
        log.info("GET /products/{}", id);
        return ResponseEntity.ok(ProductResponse.from(productService.getProduct(id)));
    }

    @GetMapping
    @Operation(summary = "Get all products")
    public ResponseEntity<List<ProductResponse>> getAll() {
        log.info("GET /products");
        List<ProductResponse> productsResponse = productService.getAllProducts().stream().map(p -> ProductResponse.from(p)).toList();
        return ResponseEntity.ok(productsResponse);
    }


    @PutMapping("/{id}/stock")
    @Operation(summary = "Overwrite a product's stock")
    public ResponseEntity<ProductResponse> updateStock(@PathVariable Long id,
                                                       @Valid @RequestBody UpdateStockRequest request) {
        log.info("PUT /products/{}/stock newStock={}", id, request.getStock());
        Product updated = productService.updateStock(id, request.getStock());
        return ResponseEntity.ok(ProductResponse.from(updated));
    }

    @PostMapping("/{id}/decrement")
    @Operation(summary = "Decrement a product's stock by a quantity")
    public ResponseEntity<ProductResponse> decrement(@PathVariable Long id,
                                                     @Valid @RequestBody DecrementStockRequest request) {
        log.info("POST /products/{}/decrement quantity={}", id, request.getQuantity());
        Product updated = productService.decrementStock(id, request.getQuantity());
        return ResponseEntity.ok(ProductResponse.from(updated));
    }
}
