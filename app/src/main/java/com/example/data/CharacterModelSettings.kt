package com.example.data

enum class CharacterModelMode(val label: String) {
    PROCEDURAL("Procedural"),
    GLB("Arquivo .glb")
}

enum class GlbTargetScope(val label: String) {
    PLAYER_ONLY("Só você"),
    ALLIES("Aliados"),
    ALL("Todos")
}

data class CharacterModelSettings(
    val mode: CharacterModelMode = CharacterModelMode.PROCEDURAL,
    val glbFileName: String = "",
    val glbYawOffsetDeg: Float = 180f,
    val glbScaleMultiplier: Float = 1.0f,
    val targetScope: GlbTargetScope = GlbTargetScope.PLAYER_ONLY
)

data class GlbModelInfo(
    val fileName: String = "",
    val triangleCount: Int = 0,
    val primitiveCount: Int = 0,
    val textureCount: Int = 0,
    val isBundledAsset: Boolean = false
)
