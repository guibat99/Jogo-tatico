package com.example.data

object WeaponCatalog {
    val G18 = WeaponSpec(
        id = "g18",
        name = "G18",
        category = WeaponCategory.PISTOL,
        price = 0,
        bodyDamage = 18,
        headshotMultiplier = 3.2f,
        fireRateSeconds = 0.145f,
        magazineSize = 15,
        reloadSeconds = 1.4f,
        range = 42f,
        spreadDeg = 2.6f,
        moveSpeedPenalty = 0.0f,
        aimAssistConeDeg = 7.8f,
        defaultScope = ScopeType.RED_DOT,
        automatic = true,
        accentColorHex = 0xFFB0BEC5,
        capaRating = 72
    )

    val AGUIA50 = WeaponSpec(
        id = "aguia50",
        name = "Águia .50",
        category = WeaponCategory.PISTOL,
        price = 800,
        bodyDamage = 58,
        headshotMultiplier = 3.9f,
        fireRateSeconds = 0.42f,
        magazineSize = 7,
        reloadSeconds = 1.6f,
        range = 64f,
        spreadDeg = 0.9f,
        moveSpeedPenalty = 0.0f,
        aimAssistConeDeg = 8.4f,
        defaultScope = ScopeType.RED_DOT,
        automatic = false,
        accentColorHex = 0xFFFFD54F,
        capaRating = 96
    )

    val MPX40 = WeaponSpec(
        id = "mpx40",
        name = "MP-X40",
        category = WeaponCategory.SMG,
        price = 1300,
        bodyDamage = 21,
        headshotMultiplier = 3.1f,
        fireRateSeconds = 0.088f,
        magazineSize = 24,
        reloadSeconds = 1.55f,
        range = 34f,
        spreadDeg = 3.1f,
        moveSpeedPenalty = 0.04f,
        aimAssistConeDeg = 9.0f,
        defaultScope = ScopeType.RED_DOT,
        automatic = true,
        accentColorHex = 0xFFFF7043,
        capaRating = 88
    )

    val M1887 = WeaponSpec(
        id = "m1887",
        name = "Doze M1887",
        category = WeaponCategory.SHOTGUN,
        price = 1600,
        bodyDamage = 22,
        headshotMultiplier = 2.65f,
        fireRateSeconds = 0.56f,
        magazineSize = 2,
        reloadSeconds = 1.9f,
        range = 20f,
        spreadDeg = 6.2f,
        moveSpeedPenalty = 0.05f,
        aimAssistConeDeg = 10.2f,
        defaultScope = ScopeType.NONE,
        pellets = 6,
        automatic = false,
        accentColorHex = 0xFFEF5350,
        capaRating = 90
    )

    val M4A1 = WeaponSpec(
        id = "m4a1",
        name = "M4A1",
        category = WeaponCategory.AR,
        price = 1700,
        bodyDamage = 27,
        headshotMultiplier = 3.4f,
        fireRateSeconds = 0.135f,
        magazineSize = 28,
        reloadSeconds = 1.85f,
        range = 76f,
        spreadDeg = 1.5f,
        moveSpeedPenalty = 0.08f,
        aimAssistConeDeg = 7.4f,
        defaultScope = ScopeType.SCOPE_2X,
        automatic = true,
        accentColorHex = 0xFF42A5F5,
        capaRating = 86
    )

    val AK74 = WeaponSpec(
        id = "ak74",
        name = "AK-74",
        category = WeaponCategory.AR,
        price = 1800,
        bodyDamage = 33,
        headshotMultiplier = 3.6f,
        fireRateSeconds = 0.165f,
        magazineSize = 30,
        reloadSeconds = 2.0f,
        range = 72f,
        spreadDeg = 2.2f,
        moveSpeedPenalty = 0.09f,
        aimAssistConeDeg = 7.6f,
        defaultScope = ScopeType.SCOPE_2X,
        automatic = true,
        accentColorHex = 0xFFFFB300,
        capaRating = 92
    )

    val AWMX = WeaponSpec(
        id = "awmx",
        name = "AWM-X",
        category = WeaponCategory.SNIPER,
        price = 2800,
        bodyDamage = 135,
        headshotMultiplier = 2.4f,
        fireRateSeconds = 1.28f,
        magazineSize = 5,
        reloadSeconds = 2.5f,
        range = 110f,
        spreadDeg = 0.18f,
        moveSpeedPenalty = 0.15f,
        aimAssistConeDeg = 5.4f,
        defaultScope = ScopeType.SCOPE_AWM,
        automatic = false,
        accentColorHex = 0xFFAB47BC,
        capaRating = 99
    )

    val all: List<WeaponSpec> = listOf(G18, AGUIA50, MPX40, M1887, M4A1, AK74, AWMX)

    private val byId = all.associateBy { it.id }

    fun get(id: String): WeaponSpec = byId[id] ?: G18

    const val PRICE_VEST_2 = 400
    const val PRICE_VEST_3 = 900
    const val PRICE_HELMET_2 = 300
    const val PRICE_HELMET_3 = 700
    const val PRICE_GLOO = 300
    const val PRICE_MEDKIT = 200
    const val PRICE_GRENADE = 300
    const val MAX_GLOO = 4
    const val MAX_MEDKIT = 3
    const val MAX_GRENADE = 3
}
