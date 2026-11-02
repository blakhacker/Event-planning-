package com.example.model

import androidx.annotation.StringRes
import com.example.R

enum class AppLanguage(val isoCode: String, @StringRes val labelRes: Int) {
    ENGLISH("en", R.string.lang_english),
    GUJARATI("gu", R.string.lang_gujarati);

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.isoCode.equals(code, ignoreCase = true) } ?: ENGLISH
    }
}

enum class EventStructureType(val key: String, @StringRes val labelRes: Int) {
    MANDAP("MANDAP", R.string.event_type_mandap),
    GAZEBO("GAZEBO", R.string.event_type_gazebo),
    CONCERT("CONCERT", R.string.event_type_concert),
    EXHIBITION("EXHIBITION", R.string.event_type_exhibition),
    CORPORATE("CORPORATE", R.string.event_type_corporate),
    CUSTOM("CUSTOM", R.string.event_type_custom);

    companion object {
        fun fromKey(key: String?): EventStructureType =
            entries.firstOrNull { it.key == key } ?: MANDAP
    }
}

enum class StructuralReviewStatus(val key: String, @StringRes val labelRes: Int) {
    UNVERIFIED("UNVERIFIED", R.string.review_unverified),
    PENDING("PENDING", R.string.review_pending),
    REVIEWED("REVIEWED", R.string.review_reviewed);

    companion object {
        fun fromKey(key: String?): StructuralReviewStatus =
            entries.firstOrNull { it.key == key } ?: UNVERIFIED
    }
}

enum class WorkspaceMode {
    CAD,
    DRAG_AND_DROP,
    VIEW_3D
}

enum class CanvasBoundsMode(val key: String, @StringRes val labelRes: Int) {
    FIXED_VENUE("FIXED_VENUE", R.string.canvas_fixed_venue),
    OPEN_CANVAS("OPEN_CANVAS", R.string.canvas_open_workspace);

    companion object {
        fun fromKey(key: String?): CanvasBoundsMode =
            entries.firstOrNull { it.key == key } ?: FIXED_VENUE
    }
}

enum class CadTool(@StringRes val labelRes: Int) {
    SELECT_MOVE(R.string.tool_select),
    MULTI_SELECT(R.string.tool_multi_select),
    PAN_VIEW(R.string.tool_pan),
    DRAW_TRUSS_LINE(R.string.tool_draw_truss),
    DRAW_RECT_FRAME(R.string.tool_draw_rect),
    DRAW_CIRCLE(R.string.tool_draw_circle),
    PIN_DIMENSION(R.string.tool_dimension_pin),
    MEASURE(R.string.tool_measure)
}

enum class AlignmentMode {
    LEFT,
    CENTER_X,
    RIGHT,
    TOP,
    MIDDLE_Y,
    BOTTOM
}

enum class Camera3DPreset(@StringRes val labelRes: Int, val yawDeg: Float, val pitchDeg: Float, val perspective: Boolean) {
    ISOMETRIC(R.string.cam_iso, 38f, 32f, false),
    PERSPECTIVE(R.string.cam_walk, 32f, 22f, true),
    FRONT(R.string.cam_front, 0f, 12f, false),
    SIDE(R.string.cam_side, 90f, 12f, false),
    TOP(R.string.cam_top, 0f, 88f, false)
}

/**
 * Strictly separates Structural Components vs Decorative/AV/Furniture Components.
 */
enum class ComponentCategory(
    val key: String,
    @StringRes val labelRes: Int,
    val isStructural: Boolean
) {
    // Structural Categories
    SQUARE_BOX_TRUSS("SQUARE_BOX_TRUSS", R.string.cat_square_truss, true),
    CIRCULAR_TRUSS("CIRCULAR_TRUSS", R.string.cat_circular_truss, true),
    CORNER_JUNCTION("CORNER_JUNCTION", R.string.cat_corner_junction, true),
    PILLAR("PILLAR", R.string.cat_pillar, true),
    BEAM("BEAM", R.string.cat_beam, true),
    ROOF_FRAME("ROOF_FRAME", R.string.cat_roof, true),
    STAGE_PLATFORM("STAGE_PLATFORM", R.string.cat_stage, true),
    ENTRY_GATE("ENTRY_GATE", R.string.cat_entry_gate, true),

    // Decorative, AV & Furniture Categories
    DECORATION("DECORATION", R.string.cat_draping, false),
    FLORAL_DECOR("FLORAL_DECOR", R.string.cat_floral, false),
    DECOR_PANEL("DECOR_PANEL", R.string.cat_decor_panel, false),
    LIGHTING("LIGHTING", R.string.cat_lighting, false),
    LED_SCREEN("LED_SCREEN", R.string.cat_led_screen, false),
    CHANDELIER("CHANDELIER", R.string.cat_chandelier, false),
    FURNITURE("FURNITURE", R.string.cat_furniture, false);

    companion object {
        fun fromKey(key: String?): ComponentCategory =
            entries.firstOrNull { it.key == key } ?: SQUARE_BOX_TRUSS
    }
}

enum class MaterialGrade(val key: String, @StringRes val labelRes: Int) {
    ALUMINIUM("ALUMINIUM", R.string.mat_aluminium),
    GALVANIZED_STEEL("GALVANIZED_STEEL", R.string.mat_galvanized_steel),
    MILD_STEEL("MILD_STEEL", R.string.mat_mild_steel),
    PLY_STAGE("PLY_STAGE", R.string.mat_ply_stage),
    DECOR_FABRIC("DECOR_FABRIC", R.string.mat_decor_fabric),
    ELECTRONICS_AV("ELECTRONICS_AV", R.string.mat_electronics);

    companion object {
        fun fromKey(key: String?): MaterialGrade =
            entries.firstOrNull { it.key == key } ?: ALUMINIUM
    }
}

enum class StructuralLayer(val key: String, @StringRes val labelRes: Int) {
    OUTER_STRUCTURE("OUTER_STRUCTURE", R.string.layer_outer),
    MAIN_STRUCTURE("MAIN_STRUCTURE", R.string.layer_main),
    INNER_STRUCTURE("INNER_STRUCTURE", R.string.layer_inner),
    ROOF("ROOF", R.string.layer_roof),
    PILLARS("PILLARS", R.string.layer_pillars),
    STAGE("STAGE", R.string.layer_stage),
    DECORATION("DECORATION", R.string.layer_decoration),
    LIGHTING("LIGHTING", R.string.layer_lighting),
    FURNITURE("FURNITURE", R.string.layer_furniture);

    companion object {
        fun fromKey(key: String?): StructuralLayer =
            entries.firstOrNull { it.key == key } ?: MAIN_STRUCTURE
    }
}

data class WorldPoint(
    val xMm: Double,
    val yMm: Double
)

enum class SnapType {
    NONE,
    GRID,
    ENDPOINT,
    MIDPOINT,
    INTERSECTION
}

data class SnapResult(
    val point: WorldPoint,
    val snapType: SnapType
)

data class ComponentPreset(
    val id: String,
    val name: String,
    val category: ComponentCategory,
    val lengthMm: Double,
    val widthMm: Double,
    val heightMm: Double,
    val defaultElevationZMm: Double = 0.0,
    val defaultMaterial: MaterialGrade,
    val defaultLayer: StructuralLayer,
    val isCustom: Boolean = false
)

data class MeasurementReadout(
    val startMm: WorldPoint,
    val endMm: WorldPoint,
    val distanceMm: Double,
    val deltaXMm: Double,
    val deltaYMm: Double,
    val angleDeg: Double
)

data class MaterialSummaryRow(
    val groupKey: String,
    val componentName: String,
    val category: ComponentCategory,
    val materialGrade: MaterialGrade,
    val lengthMm: Double,
    val widthMm: Double,
    val heightMm: Double,
    val drawnCount: Int,
    val manualOverrideCount: Int?,
    val availableInventoryQty: Int?
) {
    val effectiveRequiredQty: Int
        get() = manualOverrideCount ?: drawnCount

    val isOverridden: Boolean
        get() = manualOverrideCount != null

    val stockDelta: Int?
        get() = availableInventoryQty?.minus(effectiveRequiredQty)
}

data class StockOptimizationSummary(
    val stockLengthMm: Double,
    val totalTrussLinearMm: Double,
    val stockPiecesNeeded: Int,
    val leftoverMm: Double,
    val wastagePercent: Double
)
