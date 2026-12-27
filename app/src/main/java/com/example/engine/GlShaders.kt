package com.example.engine

import android.opengl.GLES20

object GlShaders {

    // Luxury clear-coat metallic shader with Blinn-Phong + Fresnel reflection + fog
    const val LIT_COLOR_VERT = """
        uniform mat4 uMVP;
        uniform mat4 uModel;
        attribute vec3 aPos;
        attribute vec3 aNormal;
        attribute vec3 aColor;
        varying vec3 vWorldPos;
        varying vec3 vWorldNormal;
        varying vec3 vColor;
        void main() {
            vec4 wp = uModel * vec4(aPos, 1.0);
            vWorldPos = wp.xyz;
            vWorldNormal = normalize(mat3(uModel[0].xyz, uModel[1].xyz, uModel[2].xyz) * aNormal);
            vColor = aColor;
            gl_Position = uMVP * vec4(aPos, 1.0);
        }
    """

    const val LIT_COLOR_FRAG = """
        precision mediump float;
        uniform vec3 uCamPos;
        uniform vec3 uLightDir;
        uniform vec3 uLightColor;
        uniform vec3 uAmbientSky;
        uniform vec3 uAmbientGround;
        uniform vec3 uFogColor;
        uniform float uFogStart;
        uniform float uFogEnd;
        uniform float uSpecPower;
        uniform float uSpecStrength;
        uniform float uReflectStrength;
        uniform float uEmissive;
        uniform vec3 uOverrideColor;
        uniform float uOverrideMix;
        uniform float uNightFactor;
        varying vec3 vWorldPos;
        varying vec3 vWorldNormal;
        varying vec3 vColor;
        void main() {
            vec3 N = normalize(vWorldNormal);
            vec3 V = normalize(uCamPos - vWorldPos);
            vec3 L = normalize(uLightDir);
            vec3 baseColor = mix(vColor, uOverrideColor, uOverrideMix);

            float ndl = max(dot(N, L), 0.0);
            float hemi = N.y * 0.5 + 0.5;
            vec3 ambient = mix(uAmbientGround, uAmbientSky, hemi);

            vec3 H = normalize(L + V);
            float spec = pow(max(dot(N, H), 0.0), uSpecPower) * uSpecStrength;

            // Fresnel reflection of sky/horizon (car showroom clearcoat sheen)
            float fresnel = pow(1.0 - max(dot(N, V), 0.0), 3.2);
            vec3 R = reflect(-V, N);
            float reflBand = smoothstep(-0.15, 0.45, R.y);
            vec3 horizonGlow = mix(uFogColor * 1.15, uAmbientSky * 1.55 + uLightColor * 0.35, reflBand);
            // Crisp overhead studio reflection strip
            float strip = smoothstep(0.65, 0.92, R.y) * (0.28 + 0.25 * uNightFactor);
            vec3 reflColor = horizonGlow + vec3(strip * 0.85, strip * 0.82, strip * 0.92);

            vec3 lit = baseColor * (ambient + uLightColor * ndl * 0.95)
                     + uLightColor * spec
                     + reflColor * fresnel * uReflectStrength
                     + baseColor * uEmissive;

            float dist = length(uCamPos - vWorldPos);
            float fog = clamp((dist - uFogStart) / max(uFogEnd - uFogStart, 1.0), 0.0, 1.0);
            vec3 finalColor = mix(lit, uFogColor, fog * fog);
            gl_FragColor = vec4(finalColor, 1.0);
        }
    """

    // Textured architectural city shader with emissive night windows + fog
    const val CITY_TEX_VERT = """
        uniform mat4 uMVP;
        uniform mat4 uModel;
        attribute vec3 aPos;
        attribute vec3 aNormal;
        attribute vec2 aUv;
        varying vec3 vWorldPos;
        varying vec3 vWorldNormal;
        varying vec2 vUv;
        void main() {
            vec4 wp = uModel * vec4(aPos, 1.0);
            vWorldPos = wp.xyz;
            vWorldNormal = normalize(mat3(uModel[0].xyz, uModel[1].xyz, uModel[2].xyz) * aNormal);
            vUv = aUv;
            gl_Position = uMVP * vec4(aPos, 1.0);
        }
    """

    const val CITY_TEX_FRAG = """
        precision mediump float;
        uniform sampler2D uTex;
        uniform vec3 uCamPos;
        uniform vec3 uLightDir;
        uniform vec3 uLightColor;
        uniform vec3 uAmbientSky;
        uniform vec3 uAmbientGround;
        uniform vec3 uFogColor;
        uniform float uFogStart;
        uniform float uFogEnd;
        uniform float uNightFactor;
        uniform float uBuildingGlow;
        uniform vec3 uTint;
        varying vec3 vWorldPos;
        varying vec3 vWorldNormal;
        varying vec2 vUv;
        void main() {
            vec4 tex = texture2D(uTex, vUv);
            vec3 baseColor = tex.rgb * uTint;
            vec3 N = normalize(vWorldNormal);
            vec3 V = normalize(uCamPos - vWorldPos);
            vec3 L = normalize(uLightDir);
            float ndl = max(dot(N, L), 0.0);
            float hemi = N.y * 0.5 + 0.5;
            vec3 ambient = mix(uAmbientGround, uAmbientSky, hemi);

            // Subtle glass curtain-wall specular highlight
            vec3 H = normalize(L + V);
            float spec = pow(max(dot(N, H), 0.0), 28.0) * (1.0 - tex.a * 0.65) * 0.32;

            // Night window emission encoded in inverse alpha (lower alpha = brighter glass window)
            float winMask = clamp(tex.a, 0.0, 1.0);
            vec3 litWindow = tex.rgb * winMask * uNightFactor * uBuildingGlow * 1.45;

            vec3 lit = baseColor * (ambient + uLightColor * ndl * 0.85) + uLightColor * spec + litWindow;

            float dist = length(uCamPos - vWorldPos);
            float fog = clamp((dist - uFogStart) / max(uFogEnd - uFogStart, 1.0), 0.0, 1.0);
            vec3 finalColor = mix(lit, uFogColor, fog * fog);
            gl_FragColor = vec4(finalColor, 1.0);
        }
    """

    // Unlit translucent glow / particle / sky dome shader
    const val UNLIT_TEX_VERT = """
        uniform mat4 uMVP;
        attribute vec3 aPos;
        attribute vec2 aUv;
        varying vec2 vUv;
        void main() {
            vUv = aUv;
            gl_Position = uMVP * vec4(aPos, 1.0);
        }
    """

    const val UNLIT_TEX_FRAG = """
        precision mediump float;
        uniform sampler2D uTex;
        uniform vec4 uColor;
        varying vec2 vUv;
        void main() {
            vec4 t = texture2D(uTex, vUv);
            gl_FragColor = vec4(uColor.rgb * t.rgb, uColor.a * t.a);
        }
    """

    const val SKY_VERT = """
        uniform mat4 uMVP;
        attribute vec3 aPos;
        varying vec3 vDir;
        void main() {
            vDir = normalize(aPos);
            gl_Position = uMVP * vec4(aPos, 1.0);
        }
    """

    const val SKY_FRAG = """
        precision mediump float;
        uniform vec3 uZenithColor;
        uniform vec3 uHorizonColor;
        uniform vec3 uGroundColor;
        uniform vec3 uSunDir;
        uniform vec3 uSunColor;
        uniform float uNightFactor;
        varying vec3 vDir;
        void main() {
            vec3 d = normalize(vDir);
            float h = clamp(d.y, 0.0, 1.0);
            vec3 sky = mix(uHorizonColor, uZenithColor, pow(h, 0.52));
            if (d.y < 0.0) {
                sky = mix(uHorizonColor, uGroundColor, clamp(-d.y * 4.0, 0.0, 1.0));
            }
            float sunDot = max(dot(d, normalize(uSunDir)), 0.0);
            float sunHalo = pow(sunDot, 16.0) * 0.42;
            float sunDisc = smoothstep(0.9965, 0.9988, sunDot) * (1.0 - uNightFactor * 0.25);
            // Crisp procedural starfield sparkle at night
            float starGrid = sin(d.x * 210.0) * sin(d.y * 190.0) * sin(d.z * 230.0);
            float stars = smoothstep(0.955, 0.998, starGrid) * smoothstep(0.08, 0.4, d.y) * uNightFactor;
            vec3 col = sky + uSunColor * (sunHalo + sunDisc * 1.6) + vec3(stars * 0.9, stars * 0.95, stars);
            gl_FragColor = vec4(col, 1.0);
        }
    """

    fun compileProgram(vertSrc: String, fragSrc: String): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vertSrc)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragSrc)
        val program = GLES20.glCreateProgram()
        GLES20.glAttachShader(program, vs)
        GLES20.glAttachShader(program, fs)
        GLES20.glLinkProgram(program)
        val status = IntArray(1)
        GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, status, 0)
        if (status[0] == 0) {
            val log = GLES20.glGetProgramInfoLog(program)
            GLES20.glDeleteProgram(program)
            throw RuntimeException("GL Program link failed: $log")
        }
        GLES20.glDeleteShader(vs)
        GLES20.glDeleteShader(fs)
        return program
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            val log = GLES20.glGetShaderInfoLog(shader)
            GLES20.glDeleteShader(shader)
            throw RuntimeException("GL Shader compile failed: $log")
        }
        return shader
    }
}
