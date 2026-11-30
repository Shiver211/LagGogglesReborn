package com.shiver.laggoggles.profiler;

import com.shiver.laggoggles.LagGoggles;

public enum ScanType {
    WORLD(LagGoggles.MODID + ": World scan results"),
    FPS(LagGoggles.MODID + ": FPS scan results"),
    EMPTY("Empty profile results.");

    private final String text;

    ScanType(String text) {
        this.text = text;
    }

    public String getText(ProfileResult result) {
        return text;
    }
}
