package com.zerodiff.product;

public record ProductResponse(Long id, String name, String description, String category, long price, String colorHex) {

    public static ProductResponse from(Product p) {
        return new ProductResponse(p.getId(), p.getName(), p.getDescription(), p.getCategory(), p.getPrice(), p.getColorHex());
    }
}
