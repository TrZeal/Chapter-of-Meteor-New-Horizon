package com.cmnh.curvymagic.block;

import net.minecraft.util.StringRepresentable;

/**
 * Corner role of an active {@code 9x4} Wanji Starlight Portal anchor block.
 * {@code LEFT} is the negative coordinate end ({@code -X} or {@code -Z}) and
 * {@code RIGHT} is the positive coordinate end ({@code +X} or {@code +Z}).
 */
public enum WanjiCorner implements StringRepresentable {
    BOTTOM_LEFT("bottom_left"),
    BOTTOM_RIGHT("bottom_right"),
    TOP_LEFT("top_left"),
    TOP_RIGHT("top_right");

    private final String serializedName;

    WanjiCorner(String serializedName) {
        this.serializedName = serializedName;
    }

    @Override
    public String getSerializedName() {
        return this.serializedName;
    }
}
