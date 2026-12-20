package com.example.photoeditor3dlut.desktop

/**
 * Represents a 3D Lookup Table (LUT) for color grading.
 *
 * @property id Unique identifier for the preset.
 * @property name Display name shown in the UI.
 * @property size Cube dimension (e.g., 17 means 17x17x17 entries).
 * @property table Flattened RGB float values of length size * size * size * 3,
 *                 indexed by (r + g * size + b * size * size) * 3.
 */
data class Lut3D(
    val id: String,
    val name: String,
    val size: Int,
    val table: FloatArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is Lut3D) return false
        return id == other.id && name == other.name && size == other.size && table.contentEquals(other.table)
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + name.hashCode()
        result = 31 * result + size
        result = 31 * result + table.contentHashCode()
        return result
    }
}

/**
 * Every user-tunable control of the editor.
 *
 * Tone & color run before the 3D LUT, light / lens / film effects run after it,
 * so a look always sits on top of a well exposed image.
 */
data class AdjustmentParams(
    // Look
    val intensity: Float = 1.0f,      // 0..1   strength of the 3D LUT
    // Light
    val exposure: Float = 0.0f,       // -2..2  stops
    val contrast: Float = 1.0f,       // 0.5..1.5
    val highlights: Float = 0.0f,     // -1..1
    val shadows: Float = 0.0f,        // -1..1
    val clarity: Float = 0.0f,        // -1..1  local contrast
    // Color
    val saturation: Float = 1.0f,     // 0..2
    val vibrance: Float = 0.0f,       // -1..1
    val warmth: Float = 0.0f,         // -1..1
    val tint: Float = 0.0f,           // -1..1  green <-> magenta
    val fade: Float = 0.0f,           // 0..1   matte film blacks
    // Light effects
    val bloom: Float = 0.0f,          // 0..1   soft glow around highlights
    val halation: Float = 0.0f,       // 0..1   red film halo around highlights
    val lightLeak: Float = 0.0f,      // 0..1   warm analog light leak
    // Lens & film
    val vignette: Float = 0.0f,       // -1..1  negative = white vignette
    val chromatic: Float = 0.0f,      // 0..1   chromatic aberration
    val grain: Float = 0.0f           // 0..1   film grain
) {
    val isDefault: Boolean get() = this == AdjustmentParams()
}
