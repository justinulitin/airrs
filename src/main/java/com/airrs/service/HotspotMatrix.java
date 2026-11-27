package com.airrs.service;

import java.util.Objects;

/**
 * Bundles a place-by-category count matrix with the labels needed to interpret it.
 */
public record HotspotMatrix(String[] places, String[] categories, int[][] counts) {

    public HotspotMatrix {
        places = Objects.requireNonNull(places, "Place labels must not be null.").clone();
        categories = Objects.requireNonNull(categories, "Category labels must not be null.").clone();
        Objects.requireNonNull(counts, "Hotspot counts must not be null.");
        if (counts.length != places.length) {
            throw new IllegalArgumentException("Each place must have one row in the hotspot matrix.");
        }
        int[][] copy = new int[counts.length][];
        for (int row = 0; row < counts.length; row++) {
            if (counts[row] == null || counts[row].length != categories.length) {
                throw new IllegalArgumentException("Each hotspot row must match the category labels.");
            }
            copy[row] = counts[row].clone();
        }
        counts = copy;
    }

    @Override
    public String[] places() {
        return places.clone();
    }

    @Override
    public String[] categories() {
        return categories.clone();
    }

    @Override
    public int[][] counts() {
        int[][] copy = new int[counts.length][];
        for (int row = 0; row < counts.length; row++) {
            copy[row] = counts[row].clone();
        }
        return copy;
    }
}
