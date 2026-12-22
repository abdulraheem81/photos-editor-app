package com.example.photoeditor3dlut.desktop

/**
 * A 3D Lookup Table (LUT) for color grading.
 *
 * @property id Unique identifier for the preset.
 * @property name Display name shown in the UI.
 * @property size Cube dimension (e.g., 17 means 17x17x17 entries).
 * @property category Photography subject the look belongs to (used for filtering in the UI).
 * @property table Flattened RGB float values of length size * size * size * 3,
 *                 indexed by (r + g * size + b * size * size) * 3.
 *                 Generated lazily the first time the look is used.
 */
class Lut3D(
    val id: String,
    val name: String,
    val size: Int,
    val category: String,
    tableFactory: () -> FloatArray
) {
    constructor(id: String, name: String, size: Int, table: FloatArray, category: String = "Custom") :
        this(id, name, size, category, { table })

    val table: FloatArray by lazy(tableFactory)

    override fun equals(other: Any?): Boolean = this === other || (other is Lut3D && id == other.id)
    override fun hashCode(): Int = id.hashCode()
    override fun toString(): String = "Lut3D($id, $name, ${size}³, $category)"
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
    val grain: Float = 0.0f,          // 0..1   film grain
    // Extra tone & detail
    val whites: Float = 0.0f,         // -1..1  white point
    val blacks: Float = 0.0f,         // -1..1  black point
    val dehaze: Float = 0.0f,         // -1..1  remove / add atmospheric haze
    val sharpen: Float = 0.0f,        // 0..1   fine detail sharpening
    // Split toning
    val splitShadowHue: Float = 210f,     // 0..360
    val splitShadowAmount: Float = 0f,    // 0..1
    val splitHighlightHue: Float = 40f,   // 0..360
    val splitHighlightAmount: Float = 0f, // 0..1
    // Geometry (applied after color, in this order: flip → rotate 90° steps → straighten → crop)
    val flipH: Boolean = false,
    val flipV: Boolean = false,
    val rotation: Int = 0,            // quarter turns clockwise, 0..3
    val straighten: Float = 0f,       // -45..45 degrees, auto-zooms to avoid empty corners
    val cropLeft: Float = 0f,         // crop rectangle, normalized 0..1 in the oriented frame
    val cropTop: Float = 0f,
    val cropRight: Float = 1f,
    val cropBottom: Float = 1f,
    val cropAspect: Float = 0f        // 0 = free, otherwise width/height kept exactly for every photo
) {
    val isDefault: Boolean get() = this == AdjustmentParams()

    /** True when any crop, rotation, flip or straighten is set. */
    val hasGeometry: Boolean
        get() = flipH || flipV || rotation % 4 != 0 || straighten != 0f ||
            cropLeft > 0f || cropTop > 0f || cropRight < 1f || cropBottom < 1f || cropAspect > 0f

    /** Color settings only (geometry reset): handy for crop-free previews such as look thumbnails. */
    fun withoutGeometry(): AdjustmentParams = copy(
        flipH = false, flipV = false, rotation = 0, straighten = 0f,
        cropLeft = 0f, cropTop = 0f, cropRight = 1f, cropBottom = 1f, cropAspect = 0f
    )

    /** Same geometry, everything else default. */
    fun geometryOnly(): AdjustmentParams = AdjustmentParams(
        flipH = flipH, flipV = flipV, rotation = rotation, straighten = straighten,
        cropLeft = cropLeft, cropTop = cropTop, cropRight = cropRight, cropBottom = cropBottom, cropAspect = cropAspect
    )
}
