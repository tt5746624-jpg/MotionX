package com.motionx.editor.gl

import android.opengl.GLES30
import android.util.Log

object ShaderPrograms {

    const val VERTEX_SHADER = """#version 300 es
        layout(location = 0) in vec4 aPosition;
        layout(location = 1) in vec2 aTexCoord;

        uniform mat4 uMvpMatrix;
        out vec2 vTexCoord;

        void main() {
            gl_Position = uMvpMatrix * aPosition;
            vTexCoord = aTexCoord;
        }
    """

    const val FRAGMENT_SHADER = """#version 300 es
        precision highp float;

        in vec2 vTexCoord;
        out vec4 fragColor;

        uniform sampler2D uTexture;
        uniform float uOpacity;
        uniform int uBlendMode;

        // Effect uniforms
        uniform float uTilesCrop;      // >= 1.0
        uniform float uTilesMirror;    // 0.0 or 1.0
        uniform float uTilesOffset;
        uniform float uBlurStrength;   // 0.0 .. 1.0
        uniform vec2 uMotionBlurVec;   // directional velocity
        uniform float uGlowIntensity;  // 0.0 .. 1.5
        uniform float uChromaticShift; // 0.0 .. 0.08
        uniform float uVignette;       // 0.0 .. 1.0
        uniform float uExposure;       // -2.0 .. 2.0
        uniform float uGamma;          // 0.2 .. 3.0

        vec2 applyTiles(vec2 uv) {
            if (uTilesCrop <= 1.001 && abs(uTilesOffset) < 0.001) return uv;
            vec2 scaled = (uv - 0.5) * uTilesCrop + 0.5 + vec2(uTilesOffset, 0.0);
            if (uTilesMirror > 0.5) {
                vec2 m = mod(scaled, 2.0);
                m.x = m.x > 1.0 ? 2.0 - m.x : m.x;
                m.y = m.y > 1.0 ? 2.0 - m.y : m.y;
                return clamp(m, 0.0, 1.0);
            } else {
                return fract(scaled);
            }
        }

        vec4 sampleEffect(vec2 uv) {
            vec4 col;
            if (uChromaticShift > 0.0005) {
                float r = texture(uTexture, clamp(uv + vec2(uChromaticShift, 0.0), 0.0, 1.0)).r;
                float g = texture(uTexture, clamp(uv, 0.0, 1.0)).g;
                float b = texture(uTexture, clamp(uv - vec2(uChromaticShift, 0.0), 0.0, 1.0)).b;
                float a = texture(uTexture, clamp(uv, 0.0, 1.0)).a;
                col = vec4(r, g, b, a);
            } else {
                col = texture(uTexture, clamp(uv, 0.0, 1.0));
            }
            return col;
        }

        void main() {
            vec2 uv = applyTiles(vTexCoord);
            vec4 color = sampleEffect(uv);

            // Gaussian-style 9-tap blur
            if (uBlurStrength > 0.005) {
                float off = uBlurStrength * 0.025;
                vec4 sum = color * 0.28;
                sum += sampleEffect(uv + vec2( off,  0.0)) * 0.12;
                sum += sampleEffect(uv + vec2(-off,  0.0)) * 0.12;
                sum += sampleEffect(uv + vec2( 0.0,  off)) * 0.12;
                sum += sampleEffect(uv + vec2( 0.0, -off)) * 0.12;
                sum += sampleEffect(uv + vec2( off,  off)) * 0.06;
                sum += sampleEffect(uv + vec2(-off,  off)) * 0.06;
                sum += sampleEffect(uv + vec2( off, -off)) * 0.06;
                sum += sampleEffect(uv + vec2(-off, -off)) * 0.06;
                color = sum;
            }

            // Directional Motion Blur
            float mbLen = length(uMotionBlurVec);
            if (mbLen > 0.002) {
                vec2 stepDir = clamp(uMotionBlurVec, vec2(-0.08), vec2(0.08)) / 5.0;
                vec4 mbSum = color;
                for (int i = 1; i <= 4; i++) {
                    float fi = float(i);
                    mbSum += sampleEffect(uv - stepDir * fi);
                    mbSum += sampleEffect(uv + stepDir * fi);
                }
                color = mbSum / 9.0;
            }

            // Glow / Bloom approximation
            if (uGlowIntensity > 0.01) {
                float gOff = 0.016;
                vec4 glow = vec4(0.0);
                glow += texture(uTexture, clamp(uv + vec2( gOff,  0.0), 0.0, 1.0));
                glow += texture(uTexture, clamp(uv + vec2(-gOff,  0.0), 0.0, 1.0));
                glow += texture(uTexture, clamp(uv + vec2( 0.0,  gOff), 0.0, 1.0));
                glow += texture(uTexture, clamp(uv + vec2( 0.0, -gOff), 0.0, 1.0));
                glow *= 0.25;
                float luma = dot(glow.rgb, vec3(0.299, 0.587, 0.114));
                color.rgb += glow.rgb * smoothstep(0.35, 1.0, luma) * uGlowIntensity;
            }

            // Exposure & Gamma
            color.rgb *= pow(2.0, uExposure);
            color.rgb = pow(max(color.rgb, vec3(0.0)), vec3(1.0 / max(uGamma, 0.05)));

            // Vignette
            if (uVignette > 0.005) {
                float dist = distance(vTexCoord, vec2(0.5));
                float vig = smoothstep(0.85, 0.25, dist * (1.0 + uVignette));
                color.rgb *= mix(1.0, vig, uVignette);
            }

            // Blend mode stylistic boost (hardware glBlendFunc handles compositing)
            if (uBlendMode == 3) {
                // Overlay contrast boost
                color.rgb = mix(color.rgb, color.rgb * color.rgb * 1.4, 0.35);
            }

            color.a *= uOpacity;
            fragColor = color;
        }
    """

    fun compileProgram(vertexSrc: String = VERTEX_SHADER, fragmentSrc: String = FRAGMENT_SHADER): Int {
        val vs = compileShader(GLES30.GL_VERTEX_SHADER, vertexSrc)
        val fs = compileShader(GLES30.GL_FRAGMENT_SHADER, fragmentSrc)
        val program = GLES30.glCreateProgram()
        GLES30.glAttachShader(program, vs)
        GLES30.glAttachShader(program, fs)
        GLES30.glLinkProgram(program)

        val status = IntArray(1)
        GLES30.glGetProgramiv(program, GLES30.GL_LINK_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e("MotionXGL", "Program link failed: ${GLES30.glGetProgramInfoLog(program)}")
            GLES30.glDeleteProgram(program)
            return 0
        }
        GLES30.glDeleteShader(vs)
        GLES30.glDeleteShader(fs)
        return program
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES30.glCreateShader(type)
        GLES30.glShaderSource(shader, src)
        GLES30.glCompileShader(shader)
        val status = IntArray(1)
        GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e("MotionXGL", "Shader compile failed: ${GLES30.glGetShaderInfoLog(shader)}")
        }
        return shader
    }
}
