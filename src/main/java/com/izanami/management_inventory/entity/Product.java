package com.izanami.management_inventory.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Product entity represents an inventory item in the e-commerce platform.
 *
 * Known limitation: the {@code stock} field is a plain integer with no
 * optimistic/pessimistic locking. Concurrent updates can overwrite each other.
 */
@Entity
@Table(name = "products")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;

    // Stock level. Should never be negative under single-threaded usage.
    // Under concurrent writes this invariant may break (intentional).
    private Integer stock;
}
