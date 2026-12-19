package com.example.photoeditor3dlut.filter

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
 * User-tunable adjustments applied alongside a 3D LUT preset.
 */
data class AdjustmentParams(
    val intensity: Float = 1.0f,
    val exposure: Float = 0.0f,
    val contrast: Float = 1.0f,
    val saturation: Float = 1.0f,
    val warmth: Float = 0.0f
)
