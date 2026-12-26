package com.example.engine

/**
 * Axis-aligned collision box with optional walkable top surface.
 */
data class AabbBox(
    val minX: Float,
    val minY: Float,
    val minZ: Float,
    val maxX: Float,
    val maxY: Float,
    val maxZ: Float,
    val blocksBullets: Boolean = true,
    val walkableTop: Boolean = true
)

/**
 * Walkable sloped ramp along Z axis so players and bots can climb the Clock Tower balcony!
 */
data class RampZone(
    val minX: Float,
    val maxX: Float,
    val minZ: Float,
    val maxZ: Float,
    val yAtMinZ: Float,
    val yAtMaxZ: Float
) {
    fun heightAt(x: Float, z: Float): Float? {
        if (x < minX || x > maxX || z < minZ || z > maxZ) return null
        val t = ((z - minZ) / (maxZ - minZ)).coerceIn(0f, 1f)
        return yAtMinZ + (yAtMaxZ - yAtMinZ) * t
    }
}

/**
 * Iconic Free Fire-inspired Clock Tower Clash Squad arena:
 * - Tall central-north Clock Tower with Roman dial, terracotta roof, balcony & ramps
 * - Central stone courtyard with octagonal fountain cover
 * - East & West Mediterranean stucco mansions with arched doors & cover walls
 * - South portico spawn yard with wooden supply crates & oil drums
 * - Perimeter hills & cypress trees framing the arena
 */
object ClockTowerMap {
    const val HALF_SIZE = 28f
    const val ZONE_CENTER_X = 0f
    const val ZONE_CENTER_Z = 0f

    val colliders: List<AabbBox>
    val ramps: List<RampZone>

    // Visual-only lists built into textured GPU meshes inside renderer
    val stuccoBoxes: List<AabbBox>
    val roofPyramids: List<RoofDef>
    val brickWalls: List<AabbBox>
    val woodCrates: List<AabbBox>
    val accents: List<ColorBox>
    val trees: List<TreeDef>
    val clockFaces: List<ClockFaceDef>

    data class RoofDef(val cx: Float, val baseY: Float, val cz: Float, val halfW: Float, val halfD: Float, val h: Float)
    data class ColorBox(val box: AabbBox, val r: Float, val g: Float, val b: Float, val solid: Boolean = true)
    data class TreeDef(val x: Float, val z: Float, val height: Float, val radius: Float)
    data class ClockFaceDef(val x: Float, val y: Float, val z: Float, val size: Float, val facing: Int) // 0=+Z, 1=-Z, 2=+X, 3=-X

    val allySpawns = listOf(
        Pair(0f, 21.5f),
        Pair(-4.5f, 22.0f),
        Pair(4.5f, 22.0f),
        Pair(-9.0f, 21.0f)
    )

    val enemySpawns = listOf(
        Pair(0f, -6.5f),
        Pair(-5.5f, -7.2f),
        Pair(5.5f, -7.2f),
        Pair(9.5f, -6.2f)
    )

    val trainingTargets = listOf(
        Triple(-4.5f, 0f, -6.0f),
        Triple(0f, 0f, -8.5f),
        Triple(5.0f, 0f, -5.5f),
        Triple(-8.0f, 0f, -1.5f),
        Triple(8.0f, 0f, 1.5f)
    )

    init {
        val cList = ArrayList<AabbBox>()
        val stucco = ArrayList<AabbBox>()
        val roofs = ArrayList<RoofDef>()
        val bricks = ArrayList<AabbBox>()
        val crates = ArrayList<AabbBox>()
        val colorBoxes = ArrayList<ColorBox>()
        val treeList = ArrayList<TreeDef>()
        val clocks = ArrayList<ClockFaceDef>()
        val rampList = ArrayList<RampZone>()

        fun addStucco(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float, solid: Boolean = true) {
            val b = AabbBox(x0, y0, z0, x1, y1, z1)
            stucco.add(b)
            if (solid) cList.add(b)
        }

        fun addBrick(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float, solid: Boolean = true) {
            val b = AabbBox(x0, y0, z0, x1, y1, z1)
            bricks.add(b)
            if (solid) cList.add(b)
        }

        fun addCrate(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float) {
            val b = AabbBox(x0, y0, z0, x1, y1, z1)
            crates.add(b)
            cList.add(b)
        }

        fun addAccent(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float, r: Float, g: Float, b: Float, solid: Boolean = true) {
            val box = AabbBox(x0, y0, z0, x1, y1, z1)
            colorBoxes.add(ColorBox(box, r, g, b, solid))
            if (solid) cList.add(box)
        }

        // 1. CLOCK TOWER LANDMARK (North-Center)
        // Raised platform
        addBrick(-11f, 0f, -24f, 11f, 0.35f, -10.5f, solid = false)
        // Main clock tower shaft
        addStucco(-3.8f, 0f, -21.8f, 3.8f, 14.5f, -14.2f)
        // Terracotta corner trim pillars
        addAccent(-4.05f, 0f, -22.05f, -3.35f, 14.8f, -21.35f, 0.72f, 0.36f, 0.24f)
        addAccent(3.35f, 0f, -22.05f, 4.05f, 14.8f, -21.35f, 0.72f, 0.36f, 0.24f)
        addAccent(-4.05f, 0f, -14.65f, -3.35f, 14.8f, -13.95f, 0.72f, 0.36f, 0.24f)
        addAccent(3.35f, 0f, -14.65f, 4.05f, 14.8f, -13.95f, 0.72f, 0.36f, 0.24f)
        // Horizontal cornice bands
        addAccent(-4.35f, 6.2f, -22.35f, 4.35f, 6.75f, -13.65f, 0.74f, 0.38f, 0.26f, solid = false)
        addAccent(-4.45f, 14.3f, -22.45f, 4.45f, 14.95f, -13.55f, 0.68f, 0.34f, 0.22f, solid = false)
        // Spire roof
        roofs.add(RoofDef(0f, 14.95f, -18f, 4.7f, 4.7f, 4.2f))
        addAccent(-0.18f, 18.9f, -18.18f, 0.18f, 21.6f, -17.82f, 0.85f, 0.68f, 0.25f, solid = false)
        // Tower recessed arched entrance & upper window
        addAccent(-1.3f, 0f, -14.22f, 1.3f, 3.3f, -14.05f, 0.20f, 0.16f, 0.14f, solid = false)
        addAccent(-1.0f, 7.2f, -14.22f, 1.0f, 9.2f, -14.05f, 0.18f, 0.15f, 0.13f, solid = false)

        // Clock Faces (huge & iconic!)
        clocks.add(ClockFaceDef(0f, 11.4f, -14.14f, 4.0f, 0))
        clocks.add(ClockFaceDef(0f, 11.4f, -21.86f, 4.0f, 1))
        clocks.add(ClockFaceDef(3.86f, 11.4f, -18.0f, 4.0f, 2))
        clocks.add(ClockFaceDef(-3.86f, 11.4f, -18.0f, 4.0f, 3))

        // Tower elevated side decks / balconies (climbable!)
        addStucco(-10.5f, 2.5f, -19.5f, -4.0f, 2.95f, -13.0f)
        addBrick(-10.5f, 2.95f, -13.35f, -4.0f, 4.05f, -12.95f) // West balcony parapet
        addStucco(4.0f, 2.5f, -19.5f, 10.5f, 2.95f, -13.0f)
        addBrick(4.0f, 2.95f, -13.35f, 10.5f, 4.05f, -12.95f) // East balcony parapet
        // Balcony support columns
        addAccent(-10.2f, 0f, -13.4f, -9.5f, 2.6f, -12.7f, 0.85f, 0.78f, 0.66f)
        addAccent(9.5f, 0f, -13.4f, 10.2f, 2.6f, -12.7f, 0.85f, 0.78f, 0.66f)
        // Walkable ramps up to the balconies
        rampList.add(RampZone(-10.5f, -7.8f, -13.0f, -7.6f, 2.95f, 0f))
        rampList.add(RampZone(7.8f, 10.5f, -13.0f, -7.6f, 2.95f, 0f))

        // 2. CENTRAL COURTYARD FOUNTAIN (iconic middle cover!)
        addBrick(-2.8f, 0f, -2.8f, 2.8f, 0.92f, 2.8f)
        addAccent(-2.35f, 0.78f, -2.35f, 2.35f, 0.88f, 2.35f, 0.24f, 0.68f, 0.84f, solid = false) // Water
        addAccent(-0.62f, 0.85f, -0.62f, 0.62f, 2.45f, 0.62f, 0.78f, 0.73f, 0.65f)
        addAccent(-1.15f, 2.15f, -1.15f, 1.15f, 2.45f, 1.15f, 0.82f, 0.77f, 0.68f, solid = false)

        // 3. WEST MANSION & COURTYARD COVER
        addStucco(-24.5f, 0f, -10.0f, -15.5f, 6.0f, 3.0f)
        roofs.add(RoofDef(-20.0f, 6.0f, -3.5f, 5.1f, 7.1f, 2.6f))
        addAccent(-15.55f, 1.4f, -6.5f, -15.38f, 3.4f, -4.5f, 0.20f, 0.17f, 0.15f, solid = false)
        addAccent(-15.55f, 0f, -1.0f, -15.38f, 2.9f, 1.0f, 0.24f, 0.16f, 0.12f, solid = false)
        // Low flanking cover walls
        addBrick(-11.5f, 0f, -1.8f, -10.6f, 1.18f, 5.5f)
        addBrick(-11.5f, 0f, 9.2f, -5.8f, 1.18f, 10.1f)
        addCrate(-14.2f, 0f, 4.5f, -12.6f, 1.45f, 6.1f)
        addCrate(-14.0f, 0f, 6.3f, -12.8f, 1.15f, 7.5f)

        // 4. EAST MANSION & COURTYARD COVER
        addStucco(15.5f, 0f, -8.5f, 24.5f, 6.2f, 4.5f)
        roofs.add(RoofDef(20.0f, 6.2f, -2.0f, 5.1f, 7.1f, 2.7f))
        addAccent(15.38f, 1.4f, -5.2f, 15.55f, 3.4f, -3.2f, 0.20f, 0.17f, 0.15f, solid = false)
        addAccent(15.38f, 0f, 0.2f, 15.55f, 2.9f, 2.2f, 0.24f, 0.16f, 0.12f, solid = false)
        // Low flanking cover walls
        addBrick(10.6f, 0f, -4.5f, 11.5f, 1.18f, 3.0f)
        addBrick(5.8f, 0f, 9.2f, 11.5f, 1.18f, 10.1f)
        addCrate(12.6f, 0f, 5.8f, 14.2f, 1.45f, 7.4f)
        addCrate(12.8f, 0f, 7.6f, 14.0f, 1.15f, 8.8f)

        // 5. MID-PLAZA TACTICAL COVER (headshot peeking spots!)
        addCrate(-6.2f, 0f, 2.5f, -4.7f, 1.25f, 4.0f)
        addCrate(4.7f, 0f, -3.5f, 6.2f, 1.25f, -2.0f)
        addAccent(-2.5f, 0f, 12.6f, 2.5f, 1.18f, 13.4f, 0.65f, 0.62f, 0.56f) // Central concrete jersey barrier
        addAccent(-8.2f, 0f, -8.5f, -5.0f, 1.15f, -7.8f, 0.68f, 0.64f, 0.58f)
        addAccent(5.0f, 0f, -8.5f, 8.2f, 1.15f, -7.8f, 0.68f, 0.64f, 0.58f)

        // 6. SOUTH PORTICO / SPAWN GATEHOUSE
        addStucco(-14.0f, 0f, 23.0f, -12.6f, 4.8f, 24.4f)
        addStucco(12.6f, 0f, 23.0f, 14.0f, 4.8f, 24.4f)
        addStucco(-6.2f, 0f, 23.0f, -4.8f, 4.8f, 24.4f)
        addStucco(4.8f, 0f, 23.0f, 6.2f, 4.8f, 24.4f)
        addAccent(-15.0f, 4.8f, 22.0f, 15.0f, 5.4f, 25.4f, 0.72f, 0.36f, 0.24f, solid = false)
        addBrick(-13.8f, 0f, 16.5f, -8.2f, 1.22f, 17.3f)
        addBrick(8.2f, 0f, 16.5f, 13.8f, 1.22f, 17.3f)
        addCrate(-3.6f, 0f, 17.0f, -2.1f, 1.35f, 18.5f)
        addCrate(2.1f, 0f, 17.0f, 3.6f, 1.35f, 18.5f)

        // 7. OUTER PERIMETER WALLS (keep gameplay crisp inside the plaza)
        addBrick(-HALF_SIZE, 0f, -HALF_SIZE, HALF_SIZE, 2.2f, -HALF_SIZE + 1.0f)
        addBrick(-HALF_SIZE, 0f, HALF_SIZE - 1.0f, HALF_SIZE, 2.2f, HALF_SIZE)
        addBrick(-HALF_SIZE, 0f, -HALF_SIZE, -HALF_SIZE + 1.0f, 2.2f, HALF_SIZE)
        addBrick(HALF_SIZE - 1.0f, 0f, -HALF_SIZE, HALF_SIZE, 2.2f, HALF_SIZE)

        // 8. CYPRESS TREES (classic Mediterranean Clock Tower silhouette!)
        treeList.add(TreeDef(-14.0f, -18.5f, 9.2f, 1.35f))
        treeList.add(TreeDef(14.0f, -18.5f, 8.8f, 1.25f))
        treeList.add(TreeDef(-20.5f, -15.5f, 7.8f, 1.15f))
        treeList.add(TreeDef(20.5f, -15.5f, 8.4f, 1.2f))
        treeList.add(TreeDef(-19.0f, 14.0f, 8.2f, 1.25f))
        treeList.add(TreeDef(19.0f, 14.0f, 9.0f, 1.3f))
        treeList.add(TreeDef(-23.0f, 21.0f, 7.6f, 1.2f))
        treeList.add(TreeDef(23.0f, 21.0f, 7.8f, 1.15f))
        treeList.add(TreeDef(-12.5f, -12.2f, 6.2f, 0.95f))
        treeList.add(TreeDef(12.5f, -12.2f, 6.5f, 1.0f))

        colliders = cList
        ramps = rampList
        stuccoBoxes = stucco
        roofPyramids = roofs
        brickWalls = bricks
        woodCrates = crates
        accents = colorBoxes
        trees = treeList
        clockFaces = clocks
    }

    /** Returns ground height at (x, z) taking balcony decks and ramps into account. */
    fun floorHeightAt(x: Float, currentY: Float, z: Float): Float {
        var bestY = 0f
        for (r in ramps) {
            val h = r.heightAt(x, z)
            if (h != null && h <= currentY + 0.85f && h > bestY) {
                bestY = h
            }
        }
        for (b in colliders) {
            if (!b.walkableTop) continue
            if (x >= b.minX - 0.1f && x <= b.maxX + 0.1f && z >= b.minZ - 0.1f && z <= b.maxZ + 0.1f) {
                if (b.maxY <= currentY + 0.65f && b.maxY > bestY) {
                    bestY = b.maxY
                }
            }
        }
        return bestY
    }

    /** Checks ray vs AABB slab intersection; returns distance t in [0, maxDist] or null. */
    fun rayIntersectAabb(
        ox: Float, oy: Float, oz: Float,
        dx: Float, dy: Float, dz: Float,
        box: AabbBox,
        maxDist: Float
    ): Float? {
        var tMin = 0f
        var tMax = maxDist

        fun slab(o: Float, d: Float, mn: Float, mx: Float): Boolean {
            if (kotlin.math.abs(d) < 1e-6f) {
                return o in mn..mx
            }
            var t1 = (mn - o) / d
            var t2 = (mx - o) / d
            if (t1 > t2) { val tmp = t1; t1 = t2; t2 = tmp }
            tMin = maxOf(tMin, t1)
            tMax = minOf(tMax, t2)
            return tMin <= tMax
        }

        if (!slab(ox, dx, box.minX, box.maxX)) return null
        if (!slab(oy, dy, box.minY, box.maxY)) return null
        if (!slab(oz, dz, box.minZ, box.maxZ)) return null
        return if (tMin >= 0f) tMin else null
    }

    fun nearestWallHitDist(
        ox: Float, oy: Float, oz: Float,
        dx: Float, dy: Float, dz: Float,
        maxDist: Float
    ): Float {
        var best = maxDist
        for (b in colliders) {
            if (!b.blocksBullets) continue
            val t = rayIntersectAabb(ox, oy, oz, dx, dy, dz, b, best)
            if (t != null && t < best) best = t
        }
        return best
    }
}
