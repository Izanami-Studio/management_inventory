package com.izanami.management_inventory.exception;

public class InsufficientStockException extends RuntimeException {
    public InsufficientStockException(Long productId, int currentStock, int requested) {
        super("Insufficient stock for product " + productId
                + " (current=" + currentStock + ", requested=" + requested + ")");
    }
}
