package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.opengl.GLES20
import android.opengl.GLUtils
import android.opengl.Matrix
import android.util.Base64
import com.example.data.GlbModelInfo
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Pure-Kotlin glTF 2.0 (.glb) binary loader for OpenGL ES 2.0.
 *
 * Supports:
 * - Node hierarchy transforms (4x4 matrix or TRS quaternion)
 * - Indexed (UBYTE/USHORT/UINT) and non-indexed TRIANGLES primitives
 * - POSITION, NORMAL (auto-generated if absent), TEXCOORD_0, COLOR_0
 * - Embedded PNG/JPEG/WebP textures via bufferView or base64 data URI
 * - PBR baseColorFactor & alphaMode (MASK/BLEND)
 * - Auto-normalization to ~1.78m height with feet grounded at Y = 0 and X/Z centered
 */
object GlbLoader {

    private const val GLB_MAGIC = 0x46546C67 // "glTF"
    private const val GLB_VERSION = 2
    private const val CHUNK_JSON = 0x4E4F534A // "JSON"
    private const val CHUNK_BIN = 0x004E4942 // "BIN\0"

    private const val COMP_BYTE = 5120
    private const val COMP_UNSIGNED_BYTE = 5121
    private const val COMP_SHORT = 5122
    private const val COMP_UNSIGNED_SHORT = 5123
    private const val COMP_UNSIGNED_INT = 5125
    private const val COMP_FLOAT = 5126

    private const val MODE_TRIANGLES = 4

    const val CUSTOM_GLB_FILE = "custom_character.glb"
    const val BUNDLED_GLB_ASSET = "character.glb"
    private const val MAX_FILE_BYTES = 35 * 1024 * 1024 // 35 MB safety cap
    private const val TARGET_CHAR_HEIGHT = 1.78f
    private const val MAX_TEXTURE_DIM = 1024

    class CpuPrimitive(
        val vertices: FloatArray, // Interleaved: pos(3), normal(3), uv(2), color(4) = 12 floats
        val baseR: Float,
        val baseG: Float,
        val baseB: Float,
        val baseA: Float,
        val imageIndex: Int,
        val doubleSided: Boolean,
        val isTransparent: Boolean
    )

    class CpuGlbModel(
        val primitives: List<CpuPrimitive>,
        val images: List<Bitmap?>,
        val info: GlbModelInfo
    )

    class GpuPrimitive(
        val mesh: GpuMesh,
        val baseR: Float,
        val baseG: Float,
        val baseB: Float,
        val baseA: Float,
        val textureId: Int, // 0 if untextured
        val doubleSided: Boolean,
        val isTransparent: Boolean
    )

    class GpuGlbModel(
        val primitives: List<GpuPrimitive>,
        private val textureIds: IntArray,
        val info: GlbModelInfo
    ) {
        fun release() {
            if (textureIds.isNotEmpty()) {
                GLES20.glDeleteTextures(textureIds.size, textureIds, 0)
            }
        }
    }

    /** Copies a user-selected stream safely into internal app storage, returning the file if valid. */
    fun copyAndValidateToInternal(
        context: Context,
        inputStream: InputStream,
        displayName: String
    ): Result<CpuGlbModel> {
        return runCatching {
            val bytes = readCappedBytes(inputStream, MAX_FILE_BYTES)
            val parsed = parse(bytes, displayName, isBundledAsset = false)
            val dest = File(context.filesDir, CUSTOM_GLB_FILE)
            dest.writeBytes(bytes)
            parsed
        }
    }

    /** Loads saved custom GLB from internal storage if present. */
    fun loadCustomFromInternal(context: Context, savedName: String): CpuGlbModel? {
        val file = File(context.filesDir, CUSTOM_GLB_FILE)
        if (!file.exists() || file.length() < 12L) return null
        return runCatching {
            val name = savedName.ifBlank { CUSTOM_GLB_FILE }
            parse(file.readBytes(), name, isBundledAsset = false)
        }.getOrNull()
    }

    /** Checks if an artist-provided character.glb was placed into app/src/main/assets/. */
    fun loadBundledAsset(context: Context): CpuGlbModel? {
        return runCatching {
            context.assets.open(BUNDLED_GLB_ASSET).use { stream ->
                val bytes = readCappedBytes(stream, MAX_FILE_BYTES)
                parse(bytes, BUNDLED_GLB_ASSET, isBundledAsset = true)
            }
        }.getOrNull()
    }

    fun deleteCustomFromInternal(context: Context) {
        runCatching {
            val file = File(context.filesDir, CUSTOM_GLB_FILE)
            if (file.exists()) file.delete()
        }
    }

    private fun readCappedBytes(stream: InputStream, maxBytes: Int): ByteArray {
        val out = ByteArrayOutputStream(64 * 1024)
        val buf = ByteArray(16 * 1024)
        var total = 0
        while (true) {
            val n = stream.read(buf)
            if (n < 0) break
            total += n
            if (total > maxBytes) {
                throw IllegalArgumentException("O arquivo .glb excede o limite de 35 MB.")
            }
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }

    /** Uploads CPU parsed model textures & vertex buffers on the OpenGL ES thread. */
    fun uploadToGpu(cpu: CpuGlbModel): GpuGlbModel {
        val texIds = IntArray(cpu.images.size)
        for (i in cpu.images.indices) {
            val bmp = cpu.images[i] ?: continue
            val ids = IntArray(1)
            GLES20.glGenTextures(1, ids, 0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, ids[0])
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_REPEAT)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_REPEAT)
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
            GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
            texIds[i] = ids[0]
        }

        val gpuPrimitives = cpu.primitives.map { p ->
            val texId = if (p.imageIndex in texIds.indices) texIds[p.imageIndex] else 0
            GpuPrimitive(
                mesh = GpuMesh(p.vertices),
                baseR = p.baseR,
                baseG = p.baseG,
                baseB = p.baseB,
                baseA = p.baseA,
                textureId = texId,
                doubleSided = p.doubleSided,
                isTransparent = p.isTransparent
            )
        }
        return GpuGlbModel(gpuPrimitives, texIds.filter { it != 0 }.toIntArray(), cpu.info)
    }

    fun parse(bytes: ByteArray, fileName: String, isBundledAsset: Boolean): CpuGlbModel {
        if (bytes.size < 20) {
            throw IllegalArgumentException("Arquivo .glb inválido ou vazio.")
        }
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val magic = buf.int
        val version = buf.int
        buf.int // total length

        if (magic != GLB_MAGIC) {
            throw IllegalArgumentException("Formato inválido: selecione um arquivo binário glTF (.glb).")
        }
        if (version != GLB_VERSION) {
            throw IllegalArgumentException("Versão glTF não suportada ($version). Use glTF 2.0.")
        }

        var jsonString: String? = null
        var binOffset = 0
        var binLength = 0

        while (buf.remaining() >= 8) {
            val chunkLen = buf.int
            val chunkType = buf.int
            if (chunkLen < 0 || chunkLen > buf.remaining()) break
            val chunkStart = buf.position()
            when (chunkType) {
                CHUNK_JSON -> {
                    jsonString = String(bytes, chunkStart, chunkLen, Charsets.UTF_8)
                }
                CHUNK_BIN -> {
                    binOffset = chunkStart
                    binLength = chunkLen
                }
            }
            buf.position(chunkStart + chunkLen)
        }

        val jsonText = jsonString ?: throw IllegalArgumentException("Chunk JSON ausente no arquivo .glb.")
        val root = JSONObject(jsonText)

        val bufferViews = root.optJSONArray("bufferViews") ?: JSONArray()
        val accessors = root.optJSONArray("accessors") ?: JSONArray()
        val meshes = root.optJSONArray("meshes") ?: JSONArray()
        val nodes = root.optJSONArray("nodes") ?: JSONArray()
        val materials = root.optJSONArray("materials") ?: JSONArray()
        val textures = root.optJSONArray("textures") ?: JSONArray()
        val imagesArr = root.optJSONArray("images") ?: JSONArray()

        // 1. Decode embedded textures
        val decodedImages = ArrayList<Bitmap?>(imagesArr.length())
        var validTextureCount = 0
        for (i in 0 until imagesArr.length()) {
            val imgObj = imagesArr.optJSONObject(i)
            val bmp = decodeImage(imgObj, bytes, bufferViews, binOffset, binLength)
            if (bmp != null) validTextureCount++
            decodedImages.add(bmp)
        }

        // 2. Collect world-transformed primitives from scene hierarchy
        class RawPrimitive(
            val positions: FloatArray,
            val normals: FloatArray?,
            val uvs: FloatArray?,
            val colors: FloatArray?,
            val vertexCount: Int,
            val baseR: Float,
            val baseG: Float,
            val baseB: Float,
            val baseA: Float,
            val imageIndex: Int,
            val doubleSided: Boolean,
            val isTransparent: Boolean
        )

        val rawPrimitives = ArrayList<RawPrimitive>()
        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var minZ = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        var maxZ = Float.NEGATIVE_INFINITY

        fun visitNode(nodeIdx: Int, parentMat: FloatArray) {
            val node = nodes.optJSONObject(nodeIdx) ?: return
            val localMat = computeNodeMatrix(node)
            val worldMat = FloatArray(16)
            Matrix.multiplyMM(worldMat, 0, parentMat, 0, localMat, 0)

            val meshIdx = node.optInt("mesh", -1)
            if (meshIdx in 0 until meshes.length()) {
                val meshObj = meshes.optJSONObject(meshIdx)
                val prims = meshObj?.optJSONArray("primitives") ?: JSONArray()
                for (pi in 0 until prims.length()) {
                    val prim = prims.optJSONObject(pi) ?: continue
                    val mode = prim.optInt("mode", MODE_TRIANGLES)
                    if (mode != MODE_TRIANGLES) continue

                    val attrs = prim.optJSONObject("attributes") ?: continue
                    val posIdx = attrs.optInt("POSITION", -1)
                    if (posIdx !in 0 until accessors.length()) continue

                    val posRaw = readFloatAccessor(accessors.getJSONObject(posIdx), bufferViews, bytes, binOffset, binLength, 3)
                        ?: continue
                    val nrmIdx = attrs.optInt("NORMAL", -1)
                    val nrmRaw = if (nrmIdx in 0 until accessors.length()) {
                        readFloatAccessor(accessors.getJSONObject(nrmIdx), bufferViews, bytes, binOffset, binLength, 3)
                    } else null
                    val uvIdx = attrs.optInt("TEXCOORD_0", -1)
                    val uvRaw = if (uvIdx in 0 until accessors.length()) {
                        readFloatAccessor(accessors.getJSONObject(uvIdx), bufferViews, bytes, binOffset, binLength, 2)
                    } else null
                    val colIdx = attrs.optInt("COLOR_0", -1)
                    val colRaw = if (colIdx in 0 until accessors.length()) {
                        readColorAccessor(accessors.getJSONObject(colIdx), bufferViews, bytes, binOffset, binLength)
                    } else null

                    val indicesIdx = prim.optInt("indices", -1)
                    val indexArray = if (indicesIdx in 0 until accessors.length()) {
                        readIndexAccessor(accessors.getJSONObject(indicesIdx), bufferViews, bytes, binOffset, binLength)
                    } else null

                    val vertCount = indexArray?.size ?: (posRaw.size / 3)
                    if (vertCount < 3) continue

                    val outPos = FloatArray(vertCount * 3)
                    val outNrm = if (nrmRaw != null) FloatArray(vertCount * 3) else null
                    val outUv = if (uvRaw != null) FloatArray(vertCount * 2) else null
                    val outCol = if (colRaw != null) FloatArray(vertCount * 4) else null

                    val inVec = FloatArray(4)
                    val outVec = FloatArray(4)
                    val nrmVec = FloatArray(4)
                    val outNrmVec = FloatArray(4)

                    for (k in 0 until vertCount) {
                        val vi = indexArray?.get(k) ?: k
                        val pBase = vi * 3
                        if (pBase + 2 >= posRaw.size) continue

                        inVec[0] = posRaw[pBase]
                        inVec[1] = posRaw[pBase + 1]
                        inVec[2] = posRaw[pBase + 2]
                        inVec[3] = 1f
                        Matrix.multiplyMV(outVec, 0, worldMat, 0, inVec, 0)

                        val wx = outVec[0]; val wy = outVec[1]; val wz = outVec[2]
                        outPos[k * 3] = wx
                        outPos[k * 3 + 1] = wy
                        outPos[k * 3 + 2] = wz

                        if (wx < minX) minX = wx
                        if (wy < minY) minY = wy
                        if (wz < minZ) minZ = wz
                        if (wx > maxX) maxX = wx
                        if (wy > maxY) maxY = wy
                        if (wz > maxZ) maxZ = wz

                        if (outNrm != null && nrmRaw != null && pBase + 2 < nrmRaw.size) {
                            nrmVec[0] = nrmRaw[pBase]
                            nrmVec[1] = nrmRaw[pBase + 1]
                            nrmVec[2] = nrmRaw[pBase + 2]
                            nrmVec[3] = 0f
                            Matrix.multiplyMV(outNrmVec, 0, worldMat, 0, nrmVec, 0)
                            val nl = sqrt(outNrmVec[0] * outNrmVec[0] + outNrmVec[1] * outNrmVec[1] + outNrmVec[2] * outNrmVec[2])
                            if (nl > 1e-5f) {
                                outNrm[k * 3] = outNrmVec[0] / nl
                                outNrm[k * 3 + 1] = outNrmVec[1] / nl
                                outNrm[k * 3 + 2] = outNrmVec[2] / nl
                            } else {
                                outNrm[k * 3 + 1] = 1f
                            }
                        }

                        if (outUv != null && uvRaw != null && vi * 2 + 1 < uvRaw.size) {
                            outUv[k * 2] = uvRaw[vi * 2]
                            outUv[k * 2 + 1] = uvRaw[vi * 2 + 1]
                        }

                        if (outCol != null && colRaw != null && vi * 4 + 3 < colRaw.size) {
                            outCol[k * 4] = colRaw[vi * 4]
                            outCol[k * 4 + 1] = colRaw[vi * 4 + 1]
                            outCol[k * 4 + 2] = colRaw[vi * 4 + 2]
                            outCol[k * 4 + 3] = colRaw[vi * 4 + 3]
                        }
                    }

                    // Material resolution
                    var baseR = 1f; var baseG = 1f; var baseB = 1f; var baseA = 1f
                    var imageIndex = -1
                    var doubleSided = false
                    var isTransparent = false
                    val matIdx = prim.optInt("material", -1)
                    if (matIdx in 0 until materials.length()) {
                        val matObj = materials.optJSONObject(matIdx)
                        if (matObj != null) {
                            doubleSided = matObj.optBoolean("doubleSided", false)
                            val alphaMode = matObj.optString("alphaMode", "OPAQUE")
                            isTransparent = alphaMode == "BLEND"
                            val pbr = matObj.optJSONObject("pbrMetallicRoughness")
                            if (pbr != null) {
                                val factor = pbr.optJSONArray("baseColorFactor")
                                if (factor != null && factor.length() >= 4) {
                                    baseR = factor.optDouble(0, 1.0).toFloat()
                                    baseG = factor.optDouble(1, 1.0).toFloat()
                                    baseB = factor.optDouble(2, 1.0).toFloat()
                                    baseA = factor.optDouble(3, 1.0).toFloat()
                                }
                                val texInfo = pbr.optJSONObject("baseColorTexture")
                                if (texInfo != null) {
                                    val texIdx = texInfo.optInt("index", -1)
                                    if (texIdx in 0 until textures.length()) {
                                        val src = textures.getJSONObject(texIdx).optInt("source", -1)
                                        if (src in 0 until decodedImages.size && decodedImages[src] != null) {
                                            imageIndex = src
                                        }
                                    }
                                }
                            }
                        }
                    }

                    rawPrimitives.add(
                        RawPrimitive(
                            positions = outPos,
                            normals = outNrm,
                            uvs = outUv,
                            colors = outCol,
                            vertexCount = vertCount,
                            baseR = baseR,
                            baseG = baseG,
                            baseB = baseB,
                            baseA = baseA,
                            imageIndex = imageIndex,
                            doubleSided = doubleSided,
                            isTransparent = isTransparent
                        )
                    )
                }
            }

            val children = node.optJSONArray("children")
            if (children != null) {
                for (ci in 0 until children.length()) {
                    visitNode(children.optInt(ci, -1), worldMat)
                }
            }
        }

        val identity = FloatArray(16).also { Matrix.setIdentityM(it, 0) }
        val defaultSceneIdx = root.optInt("scene", 0)
        val scenes = root.optJSONArray("scenes")
        val sceneNodes = if (scenes != null && defaultSceneIdx in 0 until scenes.length()) {
            scenes.optJSONObject(defaultSceneIdx)?.optJSONArray("nodes")
        } else null

        if (sceneNodes != null && sceneNodes.length() > 0) {
            for (i in 0 until sceneNodes.length()) {
                visitNode(sceneNodes.optInt(i, -1), identity)
            }
        } else {
            for (i in 0 until nodes.length()) {
                visitNode(i, identity)
            }
        }

        if (rawPrimitives.isEmpty() || !minY.isFinite()) {
            throw IllegalArgumentException("Nenhuma malha 3D de triângulos encontrada neste .glb.")
        }

        // 3. Auto-normalize height to ~1.78m, center X/Z, ground feet at Y = 0
        val height = (maxY - minY).coerceAtLeast(0.001f)
        val normScale = TARGET_CHAR_HEIGHT / height
        val centerX = (minX + maxX) * 0.5f
        val centerZ = (minZ + maxZ) * 0.5f

        val finalPrimitives = ArrayList<CpuPrimitive>(rawPrimitives.size)
        var totalTriangles = 0

        for (rp in rawPrimitives) {
            val triCount = rp.vertexCount / 3
            val usableVerts = triCount * 3
            totalTriangles += triCount
            val packed = FloatArray(usableVerts * 12)

            for (t in 0 until triCount) {
                val i0 = t * 3
                val i1 = t * 3 + 1
                val i2 = t * 3 + 2

                val x0 = (rp.positions[i0 * 3] - centerX) * normScale
                val y0 = (rp.positions[i0 * 3 + 1] - minY) * normScale
                val z0 = (rp.positions[i0 * 3 + 2] - centerZ) * normScale

                val x1 = (rp.positions[i1 * 3] - centerX) * normScale
                val y1 = (rp.positions[i1 * 3 + 1] - minY) * normScale
                val z1 = (rp.positions[i1 * 3 + 2] - centerZ) * normScale

                val x2 = (rp.positions[i2 * 3] - centerX) * normScale
                val y2 = (rp.positions[i2 * 3 + 1] - minY) * normScale
                val z2 = (rp.positions[i2 * 3 + 2] - centerZ) * normScale

                // Flat fallback normal when NORMAL attribute is absent
                var fx = 0f; var fy = 1f; var fz = 0f
                if (rp.normals == null) {
                    val ux = x1 - x0; val uy = y1 - y0; val uz = z1 - z0
                    val vx = x2 - x0; val vy = y2 - y0; val vz = z2 - z0
                    val nx = uy * vz - uz * vy
                    val ny = uz * vx - ux * vz
                    val nz = ux * vy - uy * vx
                    val nl = sqrt(nx * nx + ny * ny + nz * nz)
                    if (nl > 1e-5f) {
                        fx = nx / nl; fy = ny / nl; fz = nz / nl
                    }
                }

                val xs = floatArrayOf(x0, x1, x2)
                val ys = floatArrayOf(y0, y1, y2)
                val zs = floatArrayOf(z0, z1, z2)
                val vis = intArrayOf(i0, i1, i2)

                for (c in 0..2) {
                    val vi = vis[c]
                    val dst = (t * 3 + c) * 12
                    packed[dst] = xs[c]
                    packed[dst + 1] = ys[c]
                    packed[dst + 2] = zs[c]

                    if (rp.normals != null) {
                        packed[dst + 3] = rp.normals[vi * 3]
                        packed[dst + 4] = rp.normals[vi * 3 + 1]
                        packed[dst + 5] = rp.normals[vi * 3 + 2]
                    } else {
                        packed[dst + 3] = fx
                        packed[dst + 4] = fy
                        packed[dst + 5] = fz
                    }

                    if (rp.uvs != null) {
                        packed[dst + 6] = rp.uvs[vi * 2]
                        packed[dst + 7] = rp.uvs[vi * 2 + 1]
                    } else {
                        packed[dst + 6] = 0f
                        packed[dst + 7] = 0f
                    }

                    if (rp.colors != null) {
                        packed[dst + 8] = rp.colors[vi * 4]
                        packed[dst + 9] = rp.colors[vi * 4 + 1]
                        packed[dst + 10] = rp.colors[vi * 4 + 2]
                        packed[dst + 11] = rp.colors[vi * 4 + 3]
                    } else {
                        packed[dst + 8] = 1f
                        packed[dst + 9] = 1f
                        packed[dst + 10] = 1f
                        packed[dst + 11] = 1f
                    }
                }
            }

            finalPrimitives.add(
                CpuPrimitive(
                    vertices = packed,
                    baseR = rp.baseR,
                    baseG = rp.baseG,
                    baseB = rp.baseB,
                    baseA = rp.baseA,
                    imageIndex = rp.imageIndex,
                    doubleSided = rp.doubleSided,
                    isTransparent = rp.isTransparent
                )
            )
        }

        val info = GlbModelInfo(
            fileName = fileName,
            triangleCount = totalTriangles,
            primitiveCount = finalPrimitives.size,
            textureCount = validTextureCount,
            isBundledAsset = isBundledAsset
        )
        return CpuGlbModel(finalPrimitives, decodedImages, info)
    }

    private fun computeNodeMatrix(node: JSONObject): FloatArray {
        val m = FloatArray(16)
        Matrix.setIdentityM(m, 0)

        val matArr = node.optJSONArray("matrix")
        if (matArr != null && matArr.length() == 16) {
            for (i in 0 until 16) m[i] = matArr.optDouble(i, m[i].toDouble()).toFloat()
            return m
        }

        val trs = node.optJSONArray("translation")
        if (trs != null && trs.length() >= 3) {
            Matrix.translateM(
                m, 0,
                trs.optDouble(0, 0.0).toFloat(),
                trs.optDouble(1, 0.0).toFloat(),
                trs.optDouble(2, 0.0).toFloat()
            )
        }

        val rot = node.optJSONArray("rotation")
        if (rot != null && rot.length() >= 4) {
            val qx = rot.optDouble(0, 0.0).toFloat()
            val qy = rot.optDouble(1, 0.0).toFloat()
            val qz = rot.optDouble(2, 0.0).toFloat()
            val qw = rot.optDouble(3, 1.0).toFloat()
            val rMat = quaternionToMatrix(qx, qy, qz, qw)
            val tmp = FloatArray(16)
            Matrix.multiplyMM(tmp, 0, m, 0, rMat, 0)
            System.arraycopy(tmp, 0, m, 0, 16)
        }

        val scl = node.optJSONArray("scale")
        if (scl != null && scl.length() >= 3) {
            Matrix.scaleM(
                m, 0,
                scl.optDouble(0, 1.0).toFloat(),
                scl.optDouble(1, 1.0).toFloat(),
                scl.optDouble(2, 1.0).toFloat()
            )
        }
        return m
    }

    private fun quaternionToMatrix(x: Float, y: Float, z: Float, w: Float): FloatArray {
        val n = sqrt(x * x + y * y + z * z + w * w).coerceAtLeast(1e-6f)
        val qx = x / n; val qy = y / n; val qz = z / n; val qw = w / n
        val xx = qx * qx; val yy = qy * qy; val zz = qz * qz
        val xy = qx * qy; val xz = qx * qz; val yz = qy * qz
        val wx = qw * qx; val wy = qw * qy; val wz = qw * qz
        // Column-major OpenGL matrix
        return floatArrayOf(
            1f - 2f * (yy + zz), 2f * (xy + wz), 2f * (xz - wy), 0f,
            2f * (xy - wz), 1f - 2f * (xx + zz), 2f * (yz + wx), 0f,
            2f * (xz + wy), 2f * (yz - wx), 1f - 2f * (xx + yy), 0f,
            0f, 0f, 0f, 1f
        )
    }

    private fun decodeImage(
        imgObj: JSONObject?,
        glbBytes: ByteArray,
        bufferViews: JSONArray,
        binOffset: Int,
        binLength: Int
    ): Bitmap? {
        if (imgObj == null) return null
        val rawBytes: ByteArray? = when {
            imgObj.has("bufferView") -> {
                val bvIdx = imgObj.optInt("bufferView", -1)
                if (bvIdx !in 0 until bufferViews.length()) return null
                val bv = bufferViews.getJSONObject(bvIdx)
                val off = binOffset + bv.optInt("byteOffset", 0)
                val len = bv.optInt("byteLength", 0)
                if (off < binOffset || len <= 0 || off + len > binOffset + binLength) return null
                glbBytes.copyOfRange(off, off + len)
            }
            imgObj.optString("uri").startsWith("data:") -> {
                val uri = imgObj.optString("uri")
                val comma = uri.indexOf(',')
                if (comma <= 0) return null
                runCatching { Base64.decode(uri.substring(comma + 1), Base64.DEFAULT) }.getOrNull()
            }
            else -> null
        }
        if (rawBytes == null || rawBytes.isEmpty()) return null

        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
            var sample = 1
            while (max(bounds.outWidth / sample, bounds.outHeight / sample) > MAX_TEXTURE_DIM) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, opts) ?: return null
            // Ensure power-of-two friendly max dimensions without distorting UVs
            if (max(decoded.width, decoded.height) > MAX_TEXTURE_DIM) {
                val ratio = MAX_TEXTURE_DIM.toFloat() / max(decoded.width, decoded.height)
                val w = max(1, (decoded.width * ratio).toInt())
                val h = max(1, (decoded.height * ratio).toInt())
                val scaled = Bitmap.createScaledBitmap(decoded, w, h, true)
                if (scaled != decoded) decoded.recycle()
                scaled
            } else decoded
        }.getOrNull()
    }

    private fun readFloatAccessor(
        acc: JSONObject,
        bufferViews: JSONArray,
        bytes: ByteArray,
        binOffset: Int,
        binLength: Int,
        expectedComponents: Int
    ): FloatArray? {
        val bvIdx = acc.optInt("bufferView", -1)
        if (bvIdx !in 0 until bufferViews.length()) return null
        val bv = bufferViews.getJSONObject(bvIdx)
        val count = acc.optInt("count", 0)
        if (count <= 0) return null
        val compType = acc.optInt("componentType", COMP_FLOAT)
        val compSize = componentSize(compType)
        if (compSize == 0) return null

        val accOffset = acc.optInt("byteOffset", 0)
        val bvOffset = bv.optInt("byteOffset", 0)
        val stride = bv.optInt("byteStride", expectedComponents * compSize).coerceAtLeast(expectedComponents * compSize)
        val base = binOffset + bvOffset + accOffset
        val normalized = acc.optBoolean("normalized", false)

        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val out = FloatArray(count * expectedComponents)
        val maxEnd = min(bytes.size, binOffset + binLength)

        for (i in 0 until count) {
            val row = base + i * stride
            if (row + expectedComponents * compSize > maxEnd) break
            for (c in 0 until expectedComponents) {
                val p = row + c * compSize
                out[i * expectedComponents + c] = when (compType) {
                    COMP_FLOAT -> buf.getFloat(p)
                    COMP_UNSIGNED_BYTE -> {
                        val v = bytes[p].toInt() and 0xFF
                        if (normalized) v / 255f else v.toFloat()
                    }
                    COMP_UNSIGNED_SHORT -> {
                        val v = buf.getShort(p).toInt() and 0xFFFF
                        if (normalized) v / 65535f else v.toFloat()
                    }
                    COMP_BYTE -> {
                        val v = bytes[p].toInt()
                        if (normalized) max(-1f, v / 127f) else v.toFloat()
                    }
                    COMP_SHORT -> {
                        val v = buf.getShort(p).toInt()
                        if (normalized) max(-1f, v / 32767f) else v.toFloat()
                    }
                    else -> 0f
                }
            }
        }
        return out
    }

    private fun readColorAccessor(
        acc: JSONObject,
        bufferViews: JSONArray,
        bytes: ByteArray,
        binOffset: Int,
        binLength: Int
    ): FloatArray? {
        val type = acc.optString("type", "VEC4")
        val comps = if (type == "VEC3") 3 else 4
        val raw = readFloatAccessor(acc, bufferViews, bytes, binOffset, binLength, comps) ?: return null
        if (comps == 4) return raw
        val count = raw.size / 3
        val out = FloatArray(count * 4)
        for (i in 0 until count) {
            out[i * 4] = raw[i * 3]
            out[i * 4 + 1] = raw[i * 3 + 1]
            out[i * 4 + 2] = raw[i * 3 + 2]
            out[i * 4 + 3] = 1f
        }
        return out
    }

    private fun readIndexAccessor(
        acc: JSONObject,
        bufferViews: JSONArray,
        bytes: ByteArray,
        binOffset: Int,
        binLength: Int
    ): IntArray? {
        val bvIdx = acc.optInt("bufferView", -1)
        if (bvIdx !in 0 until bufferViews.length()) return null
        val bv = bufferViews.getJSONObject(bvIdx)
        val count = acc.optInt("count", 0)
        if (count <= 0) return null
        val compType = acc.optInt("componentType", COMP_UNSIGNED_SHORT)
        val compSize = componentSize(compType)
        if (compSize == 0) return null

        val base = binOffset + bv.optInt("byteOffset", 0) + acc.optInt("byteOffset", 0)
        val stride = bv.optInt("byteStride", compSize).coerceAtLeast(compSize)
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val maxEnd = min(bytes.size, binOffset + binLength)
        val out = IntArray(count)

        for (i in 0 until count) {
            val p = base + i * stride
            if (p + compSize > maxEnd) break
            out[i] = when (compType) {
                COMP_UNSIGNED_BYTE -> bytes[p].toInt() and 0xFF
                COMP_UNSIGNED_SHORT -> buf.getShort(p).toInt() and 0xFFFF
                COMP_UNSIGNED_INT -> buf.getInt(p)
                else -> 0
            }
        }
        return out
    }

    private fun componentSize(compType: Int): Int = when (compType) {
        COMP_BYTE, COMP_UNSIGNED_BYTE -> 1
        COMP_SHORT, COMP_UNSIGNED_SHORT -> 2
        COMP_UNSIGNED_INT, COMP_FLOAT -> 4
        else -> 0
    }
}
