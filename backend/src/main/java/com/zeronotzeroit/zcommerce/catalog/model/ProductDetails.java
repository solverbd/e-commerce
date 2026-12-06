package com.zeronotzeroit.zcommerce.catalog.model;

/** Validated values for a catalog write; stock and money stay integers in the existing schema. */
public record ProductDetails(String vendorId, String name, String category, int price, String unit, int stock,
                             String badge, String photo, String color, String description, boolean listed, int weightGrams) {}
