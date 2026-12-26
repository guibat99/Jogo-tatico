package com.example.engine

import android.opengl.GLES20

/**
 * OpenGL ES 2.0 lit textured shader with warm directional sun, hemisphere ambient,
 * and atmospheric golden-hour distance fog.
 */
class LitShaderProgram {

    val programId: Int
    val uMvpMatrix: Int
    val uModelMatrix: Int
    val uSunDir: Int
    val uFogColor: Int
    val uFogStart: Int
    val uFogEnd: Int
    val uColorTint: Int
    val uUseTexture: Int
    val uTexture: Int
    val uUnlit: Int
    val uAlpha: Int

    val aPosition: Int
    val aNormal: Int
    val aTexCoord: Int
    val aColor: Int

    init {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, VERTEX_SHADER)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, FRAGMENT_SHADER)
        programId = GLES20.glCreateProgram().also { p ->
            GLES20.glAttachShader(p, vs)
            GLES20.glAttachShader(p, fs)
            GLES20.glLinkProgram(p)
            val linked = IntArray(1)
            GLES20.glGetProgramiv(p, GLES20.GL_LINK_STATUS, linked, 0)
            if (linked[0] == 0) {
                val log = GLES20.glGetProgramInfoLog(p)
                GLES20.glDeleteProgram(p)
                throw RuntimeException("Shader link failed: $log")
            }
        }
        GLES20.glDeleteShader(vs)
        GLES20.glDeleteShader(fs)

        uMvpMatrix = GLES20.glGetUniformLocation(programId, "uMvpMatrix")
        uModelMatrix = GLES20.glGetUniformLocation(programId, "uModelMatrix")
        uSunDir = GLES20.glGetUniformLocation(programId, "uSunDir")
        uFogColor = GLES20.glGetUniformLocation(programId, "uFogColor")
        uFogStart = GLES20.glGetUniformLocation(programId, "uFogStart")
        uFogEnd = GLES20.glGetUniformLocation(programId, "uFogEnd")
        uColorTint = GLES20.glGetUniformLocation(programId, "uColorTint")
        uUseTexture = GLES20.glGetUniformLocation(programId, "uUseTexture")
        uTexture = GLES20.glGetUniformLocation(programId, "uTexture")
        uUnlit = GLES20.glGetUniformLocation(programId, "uUnlit")
        uAlpha = GLES20.glGetUniformLocation(programId, "uAlpha")

        aPosition = GLES20.glGetAttribLocation(programId, "aPosition")
        aNormal = GLES20.glGetAttribLocation(programId, "aNormal")
        aTexCoord = GLES20.glGetAttribLocation(programId, "aTexCoord")
        aColor = GLES20.glGetAttribLocation(programId, "aColor")
    }

    fun use() {
        GLES20.glUseProgram(programId)
    }

    private fun compileShader(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)
        val compiled = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, compiled, 0)
        if (compiled[0] == 0) {
            val log = GLES20.glGetShaderInfoLog(shader)
            GLES20.glDeleteShader(shader)
            throw RuntimeException("Shader compile failed: $log")
        }
        return shader
    }

    companion object {
        private const val VERTEX_SHADER = """
            uniform mat4 uMvpMatrix;
            uniform mat4 uModelMatrix;

            attribute vec3 aPosition;
            attribute vec3 aNormal;
            attribute vec2 aTexCoord;
            attribute vec4 aColor;

            varying vec3 vWorldNormal;
            varying vec2 vTexCoord;
            varying vec4 vColor;
            varying float vViewDist;

            void main() {
                vec4 worldPos = uModelMatrix * vec4(aPosition, 1.0);
                vec4 clipPos = uMvpMatrix * vec4(aPosition, 1.0);
                gl_Position = clipPos;
                vWorldNormal = normalize(mat3(uModelMatrix) * aNormal);
                vTexCoord = aTexCoord;
                vColor = aColor;
                vViewDist = length(clipPos.xyz);
            }
        """

        private const val FRAGMENT_SHADER = """
            precision mediump float;

            uniform vec3 uSunDir;
            uniform vec3 uFogColor;
            uniform float uFogStart;
            uniform float uFogEnd;
            uniform vec3 uColorTint;
            uniform float uUseTexture;
            uniform sampler2D uTexture;
            uniform float uUnlit;
            uniform float uAlpha;

            varying vec3 vWorldNormal;
            varying vec2 vTexCoord;
            varying vec4 vColor;
            varying float vViewDist;

            void main() {
                vec4 texCol = uUseTexture > 0.5 ? texture2D(uTexture, vTexCoord) : vec4(1.0);
                vec3 baseColor = texCol.rgb * vColor.rgb * uColorTint;

                vec3 litColor;
                if (uUnlit > 0.5) {
                    litColor = baseColor;
                } else {
                    vec3 n = normalize(vWorldNormal);
                    float sunDot = max(dot(n, normalize(uSunDir)), 0.0);
                    float hemi = n.y * 0.5 + 0.5;
                    vec3 ambient = mix(vec3(0.42, 0.36, 0.34), vec3(0.66, 0.72, 0.80), hemi);
                    vec3 sunLight = vec3(1.08, 0.96, 0.78) * sunDot * 0.68;
                    litColor = baseColor * (ambient * 0.72 + sunLight + 0.10);
                }

                float fogFactor = clamp((vViewDist - uFogStart) / max(uFogEnd - uFogStart, 0.001), 0.0, 1.0);
                vec3 finalRgb = mix(litColor, uFogColor, fogFactor * 0.78);
                gl_FragColor = vec4(finalRgb, texCol.a * vColor.a * uAlpha);
            }
        """
    }
}
