package com.example.engine3d

import android.opengl.GLES30
import android.util.Log

object ArenaShaders {

    // Main PBR-inspired 3D mesh shader supporting procedural fur, scales, stripes, ring canvas & LED TitanTron
    const val MAIN_VERTEX_SHADER = """#version 300 es
        layout(location = 0) in vec3 aPosition;
        layout(location = 1) in vec3 aNormal;
        layout(location = 2) in vec2 aTexCoord;

        uniform mat4 uMVP;
        uniform mat4 uModel;
        uniform mat3 uNormalMatrix;

        out vec3 vWorldPos;
        out vec3 vNormal;
        out vec2 vTexCoord;
        out vec3 vLocalPos;

        void main() {
            vec4 world = uModel * vec4(aPosition, 1.0);
            vWorldPos = world.xyz;
            vNormal = normalize(uNormalMatrix * aNormal);
            vTexCoord = aTexCoord;
            vLocalPos = aPosition;
            gl_Position = uMVP * vec4(aPosition, 1.0);
        }
    """

    const val MAIN_FRAGMENT_SHADER = """#version 300 es
        precision highp float;

        in vec3 vWorldPos;
        in vec3 vNormal;
        in vec2 vTexCoord;
        in vec3 vLocalPos;

        uniform vec3 uCameraPos;
        uniform vec3 uPrimaryColor;
        uniform vec3 uSecondaryColor;
        uniform float uRoughness;
        uniform float uMetallic;
        uniform int uPatternType;
        // 0: solid/muscle skin, 1: tiger stripes, 2: gorilla silverback, 3: wolf fur,
        // 4: croc scales, 5: panda patches, 6: ring canvas, 7: TitanTron LED, 8: ramp/led strip, 9: referee stripes
        uniform float uTime;
        uniform float uEmissive;
        uniform vec3 uSpot1Pos;
        uniform vec3 uSpot1Color;
        uniform vec3 uSpot2Pos;
        uniform vec3 uSpot2Color;
        uniform float uCrowdHype;

        out vec4 fragColor;

        float hash21(vec2 p) {
            p = fract(p * vec2(123.34, 456.21));
            p += dot(p, p + 45.32);
            return fract(p.x * p.y);
        }

        float noise2(vec2 p) {
            vec2 i = floor(p);
            vec2 f = fract(p);
            f = f * f * (3.0 - 2.0 * f);
            float a = hash21(i);
            float b = hash21(i + vec2(1.0, 0.0));
            float c = hash21(i + vec2(0.0, 1.0));
            float d = hash21(i + vec2(1.0, 1.0));
            return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
        }

        void main() {
            vec3 N = normalize(vNormal);
            vec3 V = normalize(uCameraPos - vWorldPos);

            vec3 baseColor = uPrimaryColor;
            float rough = uRoughness;
            float metal = uMetallic;
            float emissive = uEmissive;

            // Micro-fur or skin grain for 4K close-up realism
            float grain = noise2(vTexCoord * 36.0 + vLocalPos.xy * 12.0);
            float fineFur = noise2(vec2(vTexCoord.x * 75.0, vTexCoord.y * 22.0));

            if (uPatternType == 0) {
                // Realistic skin/fur micro-detail & muscle cavity shading
                baseColor = mix(uPrimaryColor, uSecondaryColor, smoothstep(0.35, 0.85, fineFur) * 0.22);
            } else if (uPatternType == 1) {
                // Tiger stripes
                float wave = sin(vLocalPos.y * 24.0 + vLocalPos.x * 10.0 + noise2(vLocalPos.xy * 6.0) * 3.0);
                float stripe = smoothstep(0.25, 0.55, wave);
                vec3 stripeDark = vec3(0.08, 0.06, 0.05);
                baseColor = mix(stripeDark, uPrimaryColor, stripe);
                baseColor = mix(baseColor, uSecondaryColor, smoothstep(0.45, 0.9, fineFur) * 0.18);
            } else if (uPatternType == 2) {
                // Gorilla silverback shading on upper back/chest
                float backFactor = smoothstep(-0.1, 0.45, -vNormal.z) * smoothstep(0.0, 0.6, vTexCoord.y);
                baseColor = mix(uPrimaryColor, uSecondaryColor, backFactor * 0.72 + fineFur * 0.15);
            } else if (uPatternType == 3) {
                // Wolf two-tone coat
                float frontFactor = smoothstep(0.0, 0.6, vNormal.z);
                baseColor = mix(uPrimaryColor, uSecondaryColor, frontFactor * 0.55 + fineFur * 0.2);
            } else if (uPatternType == 4) {
                // Crocodile armored scales
                vec2 sc = vTexCoord * vec2(20.0, 26.0);
                float cell = abs(sin(sc.x * 3.14159)) * abs(sin(sc.y * 3.14159));
                baseColor = mix(uPrimaryColor * 0.65, uSecondaryColor, smoothstep(0.15, 0.85, cell) * 0.55);
                rough = mix(0.55, 0.25, cell);
            } else if (uPatternType == 5) {
                // Panda black/white iconic markings
                float band = smoothstep(0.18, 0.35, abs(vLocalPos.y));
                baseColor = mix(uSecondaryColor, uPrimaryColor, band);
            } else if (uPatternType == 6) {
                // Wrestling ring canvas with center emblem & rope shadow border
                vec2 p = vTexCoord * 2.0 - 1.0;
                float r = length(p);
                vec3 matColor = uPrimaryColor;
                float outerLine = smoothstep(0.84, 0.85, max(abs(p.x), abs(p.y))) - smoothstep(0.87, 0.88, max(abs(p.x), abs(p.y)));
                float innerCircle = smoothstep(0.32, 0.33, r) - smoothstep(0.36, 0.37, r);
                float starRing = smoothstep(0.18, 0.19, r) - smoothstep(0.21, 0.22, r);
                matColor = mix(matColor, uSecondaryColor, clamp(outerLine + innerCircle, 0.0, 1.0));
                matColor = mix(matColor, vec3(0.95, 0.78, 0.25), clamp(starRing, 0.0, 1.0));
                matColor *= (0.94 + 0.06 * grain);
                baseColor = matColor;
            } else if (uPatternType == 7) {
                // Giant TitanTron LED Screen with animated bars & championship pulse
                vec2 uv = vTexCoord;
                float eq = abs(sin(uv.x * 26.0 + uTime * 3.2)) * 0.45 + abs(cos(uv.x * 13.0 - uTime * 2.1)) * 0.35;
                float barMask = step(abs(uv.y - 0.5) * 2.0, eq + 0.18);
                float grid = smoothstep(0.15, 0.25, fract(uv.x * 80.0)) * smoothstep(0.15, 0.25, fract(uv.y * 40.0));
                vec3 led = mix(uPrimaryColor * 0.25, uSecondaryColor, barMask);
                led += uSecondaryColor * (0.25 + 0.35 * uCrowdHype) * (1.0 - abs(uv.y - 0.5) * 1.4);
                baseColor = led * (0.75 + 0.25 * grid);
                emissive = 1.35;
            } else if (uPatternType == 8) {
                // Illuminated entrance ramp neon strips
                float strip = smoothstep(0.38, 0.44, abs(vTexCoord.x - 0.5));
                float pulse = 0.65 + 0.35 * sin(vTexCoord.y * 24.0 - uTime * 6.0);
                baseColor = mix(uPrimaryColor, uSecondaryColor * pulse, strip);
                emissive = strip * 1.2;
            } else if (uPatternType == 9) {
                // Referee vertical black & white stripes
                float s = step(0.5, fract(vTexCoord.x * 12.0));
                baseColor = mix(vec3(0.08), vec3(0.95), s);
            }

            // Key overhead arena directional light
            vec3 Lkey = normalize(vec3(0.25, 1.0, 0.35));
            float NdotL = max(dot(N, Lkey), 0.0);
            vec3 Hkey = normalize(Lkey + V);
            float specPow = mix(96.0, 12.0, rough);
            float spec = pow(max(dot(N, Hkey), 0.0), specPow) * mix(0.25, 1.1, metal + (1.0 - rough) * 0.5);

            // Dynamic colored arena spotlights
            vec3 L1 = uSpot1Pos - vWorldPos;
            float d1 = length(L1);
            L1 /= max(d1, 0.001);
            float att1 = 1.0 / (1.0 + 0.015 * d1 * d1);
            float diff1 = max(dot(N, L1), 0.0) * att1 * 2.2;
            vec3 H1 = normalize(L1 + V);
            float spec1 = pow(max(dot(N, H1), 0.0), specPow) * att1 * 1.6;

            vec3 L2 = uSpot2Pos - vWorldPos;
            float d2 = length(L2);
            L2 /= max(d2, 0.001);
            float att2 = 1.0 / (1.0 + 0.015 * d2 * d2);
            float diff2 = max(dot(N, L2), 0.0) * att2 * 2.2;
            vec3 H2 = normalize(L2 + V);
            float spec2 = pow(max(dot(N, H2), 0.0), specPow) * att2 * 1.6;

            // Cinematic Rim / Backlight to make muscles pop in 4K
            float rim = pow(1.0 - max(dot(N, V), 0.0), 3.0);
            vec3 rimLight = (uSpot1Color * 0.45 + uSpot2Color * 0.45 + vec3(0.45)) * rim * 0.55;

            // Hemisphere ambient (warm stadium upper, dark floor bounce)
            vec3 ambient = mix(vec3(0.11, 0.10, 0.14), vec3(0.32, 0.31, 0.36), N.y * 0.5 + 0.5);

            // Subtle arena floor shadow darkening under low heights
            float ao = clamp(0.65 + 0.35 * (vWorldPos.y * 0.35), 0.65, 1.0);

            vec3 color = baseColor * (ambient * ao + vec3(0.95, 0.94, 0.90) * NdotL * 0.85 + uSpot1Color * diff1 + uSpot2Color * diff2);
            color += vec3(1.0, 0.97, 0.92) * spec * 0.65 + uSpot1Color * spec1 + uSpot2Color * spec2;
            color += rimLight;
            color += baseColor * emissive;

            // Distance atmospheric haze in massive stadium
            float dist = length(uCameraPos - vWorldPos);
            float fog = smoothstep(22.0, 58.0, dist);
            color = mix(color, vec3(0.05, 0.04, 0.08), fog * 0.72);

            // ACES-like tone mapping for punchy 4K HDR contrast
            color = color / (color + vec3(0.75));
            color = pow(max(color, vec3(0.0)), vec3(0.92));

            fragColor = vec4(color, 1.0);
        }
    """

    // Instanced shader for thousands of live animated stadium spectators + waving banners
    const val CROWD_VERTEX_SHADER = """#version 300 es
        layout(location = 0) in vec3 aPosition;
        layout(location = 1) in vec3 aNormal;
        layout(location = 2) in vec4 aInstancePosYaw;   // x, y, z, yaw
        layout(location = 3) in vec4 aInstanceMeta;     // shirtHue, phaseOffset, hasBanner, scale

        uniform mat4 uViewProj;
        uniform float uTime;
        uniform float uCrowdHype;

        out vec3 vColor;
        out vec3 vNormal;

        vec3 hueToRgb(float h) {
            vec3 k = vec3(1.0, 2.0/3.0, 1.0/3.0);
            vec3 p = abs(fract(vec3(h) + k) * 6.0 - 3.0);
            return clamp(p - 1.0, 0.0, 1.0);
        }

        void main() {
            float phase = aInstanceMeta.y;
            float jumpSpeed = mix(2.8, 7.5, uCrowdHype);
            float jumpAmp = mix(0.05, 0.24, uCrowdHype);
            float jump = max(0.0, sin(uTime * jumpSpeed + phase)) * jumpAmp;

            vec3 local = aPosition * aInstanceMeta.w;
            // Arm cheering wave for upper vertices
            if (local.y > 0.45) {
                local.y += sin(uTime * jumpSpeed * 1.4 + phase) * 0.10 * (0.4 + uCrowdHype);
                local.x += cos(uTime * 5.0 + phase) * 0.06 * aInstanceMeta.z;
            }

            float c = cos(aInstancePosYaw.w);
            float s = sin(aInstancePosYaw.w);
            vec3 rotated = vec3(local.x * c - local.z * s, local.y, local.x * s + local.z * c);
            vec3 worldPos = rotated + aInstancePosYaw.xyz + vec3(0.0, jump, 0.0);

            vNormal = vec3(aNormal.x * c - aNormal.z * s, aNormal.y, aNormal.x * s + aNormal.z * c);

            // Color torso vs head vs banner
            if (aPosition.y > 0.92) {
                // Support banner held above head
                vColor = mix(vec3(1.0, 0.82, 0.2), vec3(0.95, 0.22, 0.22), fract(aInstanceMeta.x * 3.7));
            } else if (aPosition.y > 0.62) {
                // Head skin tone variety
                float tone = fract(aInstanceMeta.x * 5.3);
                vColor = mix(vec3(0.36, 0.24, 0.18), vec3(0.92, 0.74, 0.62), tone);
            } else {
                vColor = mix(vec3(0.18), hueToRgb(aInstanceMeta.x), 0.82);
            }

            gl_Position = uViewProj * vec4(worldPos, 1.0);
        }
    """

    const val CROWD_FRAGMENT_SHADER = """#version 300 es
        precision mediump float;
        in vec3 vColor;
        in vec3 vNormal;
        out vec4 fragColor;

        void main() {
            vec3 N = normalize(vNormal);
            float light = 0.42 + 0.58 * max(dot(N, normalize(vec3(0.2, 1.0, 0.3))), 0.0);
            fragColor = vec4(vColor * light, 1.0);
        }
    """

    // Additive particle & spotlight beam shader for fireworks, smoke, and stadium light cones
    const val PARTICLE_VERTEX_SHADER = """#version 300 es
        layout(location = 0) in vec3 aPosition;
        layout(location = 1) in vec4 aColor;
        layout(location = 2) in float aSize;

        uniform mat4 uViewProj;
        uniform float uPixelScale;

        out vec4 vColor;

        void main() {
            vColor = aColor;
            gl_Position = uViewProj * vec4(aPosition, 1.0);
            gl_PointSize = clamp(aSize * uPixelScale / max(gl_Position.w, 0.4), 2.0, 140.0);
        }
    """

    const val PARTICLE_FRAGMENT_SHADER = """#version 300 es
        precision mediump float;
        in vec4 vColor;
        out vec4 fragColor;

        void main() {
            vec2 d = gl_PointCoord * 2.0 - 1.0;
            float r2 = dot(d, d);
            if (r2 > 1.0) discard;
            float alpha = pow(1.0 - r2, 1.7) * vColor.a;
            fragColor = vec4(vColor.rgb * alpha, alpha);
        }
    """

    // Volumetric spotlight cone / shadow quad shader
    const val BEAM_VERTEX_SHADER = """#version 300 es
        layout(location = 0) in vec3 aPosition;
        uniform mat4 uMVP;
        out vec3 vLocal;
        void main() {
            vLocal = aPosition;
            gl_Position = uMVP * vec4(aPosition, 1.0);
        }
    """

    const val BEAM_FRAGMENT_SHADER = """#version 300 es
        precision mediump float;
        in vec3 vLocal;
        uniform vec4 uBeamColor;
        out vec4 fragColor;
        void main() {
            float fade = clamp(1.0 - (-vLocal.y), 0.0, 1.0);
            fragColor = vec4(uBeamColor.rgb * fade * uBeamColor.a, fade * uBeamColor.a);
        }
    """

    fun compileProgram(vertSrc: String, fragSrc: String): Int {
        val vs = compileShader(GLES30.GL_VERTEX_SHADER, vertSrc)
        val fs = compileShader(GLES30.GL_FRAGMENT_SHADER, fragSrc)
        val prog = GLES30.glCreateProgram()
        GLES30.glAttachShader(prog, vs)
        GLES30.glAttachShader(prog, fs)
        GLES30.glLinkProgram(prog)
        val status = IntArray(1)
        GLES30.glGetProgramiv(prog, GLES30.GL_LINK_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e("ArenaShaders", "Link error: ${GLES30.glGetProgramInfoLog(prog)}")
        }
        GLES30.glDeleteShader(vs)
        GLES30.glDeleteShader(fs)
        return prog
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES30.glCreateShader(type)
        GLES30.glShaderSource(shader, src)
        GLES30.glCompileShader(shader)
        val status = IntArray(1)
        GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e("ArenaShaders", "Compile error: ${GLES30.glGetShaderInfoLog(shader)}")
        }
        return shader
    }
}
