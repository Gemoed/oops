/*
 * Copyright 2026 Oops Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.common.oops.core.designsystem.component.fluid

/**
 * GLSL ES 3.00 shader sources for the multi-pass 2D Eulerian fluid simulation (`SPLAT`, `ADVECT`,
 * `CURL`, `VORTICITY`, `DIVERGENCE`, `PRESSURE`, `PROJECT`) and full-bleed Oops atmospheric
 * composition (`DISPLAY`).
 */
internal object FluidGlPrograms {
    const val QUAD_VERTEX_SHADER = """#version 300 es
precision highp float;
in vec2 a_pos;
out vec2 vUv;
void main() {
    vUv = a_pos * 0.5 + 0.5;
    gl_Position = vec4(a_pos, 0.0, 1.0);
}
"""

    const val SPLAT_FRAGMENT_SHADER = """#version 300 es
precision highp float;
in vec2 vUv;
uniform sampler2D u_target;
uniform vec2 u_point;
uniform vec3 u_value;
uniform float u_radius;
uniform float u_ratio;
uniform float u_swirl_mode;
out vec4 fragColor;
void main() {
    vec2 p = vUv - u_point;
    p.x *= u_ratio;
    float r2 = dot(p, p);
    float splat = exp(-r2 / max(u_radius, 0.00001));
    vec4 base = texture(u_target, vUv);
    if (u_swirl_mode > 0.5) {
        float dist = length(p);
        float sigma = max(sqrt(u_radius), 0.0001);
        float ring = smoothstep(0.0, 0.65, dist / sigma);
        vec2 tangent = dist > 0.0001 ? vec2(-p.y, p.x) / dist : vec2(0.0);
        vec2 impulse = tangent * (u_value.x * splat * ring);
        fragColor = vec4(base.xy + impulse, base.z, 1.0);
    } else {
        fragColor = vec4(base.rgb + splat * u_value, 1.0);
    }
}
"""

    const val ADVECT_FRAGMENT_SHADER = """#version 300 es
precision highp float;
in vec2 vUv;
uniform sampler2D u_velocity;
uniform sampler2D u_source;
uniform float u_dt;
uniform float u_dissipation;
out vec4 fragColor;
void main() {
    vec2 vel = texture(u_velocity, vUv).xy;
    vec2 coord = clamp(vUv - u_dt * vel, vec2(0.001), vec2(0.999));
    fragColor = u_dissipation * texture(u_source, coord);
}
"""

    const val CURL_FRAGMENT_SHADER = """#version 300 es
precision highp float;
in vec2 vUv;
uniform sampler2D u_velocity;
uniform vec2 u_texel;
out vec4 fragColor;
void main() {
    float vL = texture(u_velocity, vUv - vec2(u_texel.x, 0.0)).y;
    float vR = texture(u_velocity, vUv + vec2(u_texel.x, 0.0)).y;
    float vT = texture(u_velocity, vUv + vec2(0.0, u_texel.y)).x;
    float vB = texture(u_velocity, vUv - vec2(0.0, u_texel.y)).x;
    float vorticity = 0.5 * ((vR - vL) - (vT - vB));
    fragColor = vec4(vorticity, 0.0, 0.0, 1.0);
}
"""

    const val VORTICITY_FRAGMENT_SHADER = """#version 300 es
precision highp float;
in vec2 vUv;
uniform sampler2D u_velocity;
uniform sampler2D u_curl;
uniform vec2 u_texel;
uniform float u_curl_strength;
uniform float u_dt;
out vec4 fragColor;
void main() {
    float cL = texture(u_curl, vUv - vec2(u_texel.x, 0.0)).x;
    float cR = texture(u_curl, vUv + vec2(u_texel.x, 0.0)).x;
    float cT = texture(u_curl, vUv + vec2(0.0, u_texel.y)).x;
    float cB = texture(u_curl, vUv - vec2(0.0, u_texel.y)).x;
    float cC = texture(u_curl, vUv).x;
    vec2 force = 0.5 * vec2(abs(cT) - abs(cB), abs(cR) - abs(cL));
    force /= length(force) + 0.0001;
    force *= u_curl_strength * cC;
    vec2 vel = texture(u_velocity, vUv).xy + force * u_dt;
    fragColor = vec4(vel, 0.0, 1.0);
}
"""

    const val DIVERGENCE_FRAGMENT_SHADER = """#version 300 es
precision highp float;
in vec2 vUv;
uniform sampler2D u_velocity;
uniform vec2 u_texel;
out vec4 fragColor;
void main() {
    float vL = texture(u_velocity, vUv - vec2(u_texel.x, 0.0)).x;
    float vR = texture(u_velocity, vUv + vec2(u_texel.x, 0.0)).x;
    float vT = texture(u_velocity, vUv + vec2(0.0, u_texel.y)).y;
    float vB = texture(u_velocity, vUv - vec2(0.0, u_texel.y)).y;
    if (vUv.x < u_texel.x) vL = -vR;
    if (vUv.x > 1.0 - u_texel.x) vR = -vL;
    if (vUv.y < u_texel.y) vB = -vT;
    if (vUv.y > 1.0 - u_texel.y) vT = -vB;
    float div = 0.5 * (vR - vL + vT - vB);
    fragColor = vec4(div, 0.0, 0.0, 1.0);
}
"""

    const val PRESSURE_FRAGMENT_SHADER = """#version 300 es
precision highp float;
in vec2 vUv;
uniform sampler2D u_pressure;
uniform sampler2D u_divergence;
uniform vec2 u_texel;
out vec4 fragColor;
void main() {
    float pL = texture(u_pressure, vUv - vec2(u_texel.x, 0.0)).x;
    float pR = texture(u_pressure, vUv + vec2(u_texel.x, 0.0)).x;
    float pT = texture(u_pressure, vUv + vec2(0.0, u_texel.y)).x;
    float pB = texture(u_pressure, vUv - vec2(0.0, u_texel.y)).x;
    float div = texture(u_divergence, vUv).x;
    float p = (pL + pR + pB + pT - div) * 0.25;
    fragColor = vec4(p, 0.0, 0.0, 1.0);
}
"""

    const val PROJECT_FRAGMENT_SHADER = """#version 300 es
precision highp float;
in vec2 vUv;
uniform sampler2D u_pressure;
uniform sampler2D u_velocity;
uniform vec2 u_texel;
out vec4 fragColor;
void main() {
    float pL = texture(u_pressure, vUv - vec2(u_texel.x, 0.0)).x;
    float pR = texture(u_pressure, vUv + vec2(u_texel.x, 0.0)).x;
    float pT = texture(u_pressure, vUv + vec2(0.0, u_texel.y)).x;
    float pB = texture(u_pressure, vUv - vec2(0.0, u_texel.y)).x;
    vec2 vel = texture(u_velocity, vUv).xy - 0.5 * vec2(pR - pL, pT - pB);
    fragColor = vec4(vel, 0.0, 1.0);
}
"""

    private const val OOPS_ATMOSPHERE_GLSL_HELPERS = """
float hash12(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

vec3 evalBaseLinear(vec2 px, vec2 res) {
    vec2 start = vec2(res.x * 0.15, 0.0);
    vec2 endPt = vec2(res.x * 0.85, res.y);
    vec2 dir = endPt - start;
    float t = clamp(dot(px - start, dir) / max(dot(dir, dir), 1.0), 0.0, 1.0);

    vec3 c0 = vec3(0.10196, 0.07451, 0.22745); // #1A133A
    vec3 c1 = vec3(0.12941, 0.10588, 0.25882); // #211B42
    vec3 c2 = vec3(0.16863, 0.14902, 0.30588); // #2B264E
    vec3 c3 = vec3(0.18824, 0.21961, 0.34118); // #303857
    vec3 c4 = vec3(0.22745, 0.27451, 0.39608); // #3A4665

    if (t < 0.34) {
        return mix(c0, c1, t / 0.34);
    } else if (t < 0.58) {
        return mix(c1, c2, (t - 0.34) / 0.24);
    } else if (t < 0.82) {
        return mix(c2, c3, (t - 0.58) / 0.24);
    } else {
        return mix(c3, c4, (t - 0.82) / 0.18);
    }
}

vec3 blendPremul(vec3 dst, vec4 srcPremul) {
    return srcPremul.rgb + dst * (1.0 - srcPremul.a);
}

vec3 evalOopsAtmosphere(vec2 uv, vec2 res) {
    // Convert GL Y-up UV to screen-space top-down pixel coordinates to match Compose Canvas 1:1.
    vec2 px = vec2(uv.x, 1.0 - uv.y) * res;
    vec3 col = evalBaseLinear(px, res);

    // 2. Upper-left deep indigo anchor.
    vec2 ulCenter = vec2(res.x * 0.08, res.y * 0.07);
    float ulRadius = max(res.x * 0.92, res.y * 0.52);
    float ulD = clamp(length(px - ulCenter) / max(ulRadius, 1.0), 0.0, 1.0);
    vec4 ulS0 = vec4(vec3(0.08627, 0.06275, 0.21176) * 0.88, 0.88); // #161036 @ 0.88
    vec4 ulS1 = vec4(vec3(0.10196, 0.07451, 0.22745) * 0.42, 0.42); // #1A133A @ 0.42
    vec4 ulSrc = ulD < 0.48
        ? mix(ulS0, ulS1, ulD / 0.48)
        : mix(ulS1, vec4(0.0), (ulD - 0.48) / 0.52);
    col = blendPremul(col, ulSrc);

    // 3. Upper-right warm burgundy-rose / plum glow.
    vec2 urCenter = vec2(res.x * 0.94, res.y * 0.16);
    float urRadius = max(res.x * 1.15, res.y * 0.68);
    float urD = clamp(length(px - urCenter) / max(urRadius, 1.0), 0.0, 1.0);
    vec3 burgRgb = vec3(0.36863, 0.18431, 0.23137); // #5E2F3B
    vec3 plumRgb = vec3(0.32157, 0.04706, 0.21176); // #520C36
    vec4 urS0 = vec4(burgRgb * 0.78, 0.78);
    vec4 urS1 = vec4(plumRgb * 0.42, 0.42);
    vec4 urS2 = vec4(burgRgb * 0.14, 0.14);
    vec4 urSrc;
    if (urD < 0.34) {
        urSrc = mix(urS0, urS1, urD / 0.34);
    } else if (urD < 0.72) {
        urSrc = mix(urS1, urS2, (urD - 0.34) / 0.38);
    } else {
        urSrc = mix(urS2, vec4(0.0), (urD - 0.72) / 0.28);
    }
    col = blendPremul(col, urSrc);

    // 4a. Frosted milky glass radial haze.
    vec2 hazeCenter = vec2(res.x * 0.48, res.y * 0.62);
    float hazeRadius = max(res.x, res.y) * 0.78;
    float hazeD = clamp(length(px - hazeCenter) / max(hazeRadius, 1.0), 0.0, 1.0);
    vec3 veilRgb = vec3(0.92941, 0.91765, 0.97255); // #EDEAF8
    vec4 hS0 = vec4(veilRgb * 0.12, 0.12);
    vec4 hS1 = vec4(veilRgb * 0.07, 0.07);
    vec4 hazeSrc = hazeD < 0.55
        ? mix(hS0, hS1, hazeD / 0.55)
        : mix(hS1, vec4(0.0), (hazeD - 0.55) / 0.45);
    col = blendPremul(col, hazeSrc);

    // 4b. Frosted milky glass vertical veil.
    float vt = clamp(1.0 - uv.y, 0.0, 1.0);
    float vAlpha;
    if (vt < 0.48) {
        vAlpha = mix(0.09, 0.07, vt / 0.48);
    } else if (vt < 0.82) {
        vAlpha = mix(0.07, 0.10, (vt - 0.48) / 0.34);
    } else {
        vAlpha = mix(0.10, 0.06, (vt - 0.82) / 0.18);
    }
    col = blendPremul(col, vec4(veilRgb * vAlpha, vAlpha));

    return col;
}
"""

    /**
     * Advects, swirls, and blends the background atmospheric pigment field along the fluid
     * velocity & disturbance fields, then gradually relaxes back toward canonical palette stops
     * when distortion subsides.
     */
    val COLOR_ADVECT_FRAGMENT_SHADER = """#version 300 es
precision highp float;
in vec2 vUv;
uniform sampler2D u_velocity;
uniform sampler2D u_disturbance;
uniform sampler2D u_color;
uniform vec2 u_texel;
uniform vec2 u_resolution;
uniform float u_dt;
uniform float u_advect_scale;
uniform float u_relax_calm;
uniform float u_relax_active;
out vec4 fragColor;
$OOPS_ATMOSPHERE_GLSL_HELPERS
void main() {
    vec3 restCol = evalOopsAtmosphere(vUv, u_resolution);
    if (u_relax_calm >= 0.999) {
        fragColor = vec4(restCol, 1.0);
        return;
    }

    vec2 vel = texture(u_velocity, vUv).xy;
    vec2 coord = clamp(vUv - u_dt * u_advect_scale * vel, vec2(0.001), vec2(0.999));

    float d0 = texture(u_disturbance, vUv).r;
    float d1 = texture(u_disturbance, coord).r;
    float distVal = clamp(max(d0, d1), 0.0, 1.5);
    float speed = length(vel);
    float activity = clamp(distVal * 1.15 + speed * 0.28, 0.0, 1.0);

    // Viscous honey pigment blending proportional to local disturbance & velocity shear.
    vec2 blurStep = u_texel * (0.65 + activity * 4.2);
    vec3 cC = texture(u_color, coord).rgb;
    vec3 cL = texture(u_color, clamp(coord - vec2(blurStep.x, 0.0), vec2(0.001), vec2(0.999))).rgb;
    vec3 cR = texture(u_color, clamp(coord + vec2(blurStep.x, 0.0), vec2(0.001), vec2(0.999))).rgb;
    vec3 cU = texture(u_color, clamp(coord + vec2(0.0, blurStep.y), vec2(0.001), vec2(0.999))).rgb;
    vec3 cD = texture(u_color, clamp(coord - vec2(0.0, blurStep.y), vec2(0.001), vec2(0.999))).rgb;
    vec3 cUL = texture(u_color, clamp(coord + vec2(-blurStep.x, blurStep.y) * 0.7, vec2(0.001), vec2(0.999))).rgb;
    vec3 cUR = texture(u_color, clamp(coord + vec2(blurStep.x, blurStep.y) * 0.7, vec2(0.001), vec2(0.999))).rgb;
    vec3 cDL = texture(u_color, clamp(coord + vec2(-blurStep.x, -blurStep.y) * 0.7, vec2(0.001), vec2(0.999))).rgb;
    vec3 cDR = texture(u_color, clamp(coord + vec2(blurStep.x, -blurStep.y) * 0.7, vec2(0.001), vec2(0.999))).rgb;

    vec3 avgRing = (cL + cR + cU + cD) * 0.15 + (cUL + cUR + cDL + cDR) * 0.10;
    vec3 blendedCol = mix(cC, avgRing, activity * 0.88);

    // Dynamic pigment cross-mix under strong fluid stirring so hues visibly blend into one another.
    vec3 energyTint = mix(vec3(0.24, 0.17, 0.39), vec3(0.43, 0.21, 0.35), clamp(vUv.x * 0.7 + 0.2, 0.0, 1.0));
    blendedCol = mix(blendedCol, mix(blendedCol, energyTint, 0.28), smoothstep(0.15, 0.95, activity));

    float relax = mix(u_relax_calm, u_relax_active, activity);
    vec3 finalCol = mix(blendedCol, restCol, clamp(relax, 0.0, 1.0));
    fragColor = vec4(clamp(finalCol, 0.0, 1.0), 1.0);
}
"""

    /**
     * Full-bleed Oops atmospheric composition shader sampling the dynamically advected & blended
     * color field, frosted micro-grain, private-mode tint, and honey specular rim.
     */
    val DISPLAY_FRAGMENT_SHADER = """#version 300 es
precision highp float;
in vec2 vUv;
uniform sampler2D u_velocity;
uniform sampler2D u_disturbance;
uniform sampler2D u_color;
uniform vec2 u_texel;
uniform vec2 u_resolution;
uniform float u_distortion;
uniform float u_softness;
uniform float u_gloss;
uniform float u_private_alpha;
uniform float u_grain_enabled;
out vec4 fragColor;
$OOPS_ATMOSPHERE_GLSL_HELPERS
void main() {
    float stepScale = 1.0 + u_softness * 4.5;
    vec2 dx = vec2(u_texel.x * stepScale, 0.0);
    vec2 dy = vec2(0.0, u_texel.y * stepScale);

    vec2 vel = texture(u_velocity, vUv).xy;
    float dC = texture(u_disturbance, vUv).r;
    float dR = texture(u_disturbance, vUv + dx).r;
    float dL = texture(u_disturbance, vUv - dx).r;
    float dU = texture(u_disturbance, vUv + dy).r;
    float dD = texture(u_disturbance, vUv - dy).r;
    vec2 grad = vec2(dR - dL, dU - dD);

    vec2 rawWarp = (vel * 0.085 + grad * 0.95) * u_distortion;
    float warpLen = length(rawWarp);
    vec2 warp = warpLen > 0.26 ? rawWarp * (0.26 / warpLen) : rawWarp;
    vec2 warpedUv = clamp(vUv - warp, vec2(0.001), vec2(0.999));

    // Sample the advected color field with shear dispersion blending along distortion waves.
    float gradMag = length(grad);
    float localEnergy = clamp(gradMag * 2.2 + length(vel) * 0.35 + dC * 0.35, 0.0, 1.0);
    vec2 dispOffset = warp * (0.38 * localEnergy);
    vec3 colBase = texture(u_color, warpedUv).rgb;
    vec3 colFwd = texture(u_color, clamp(warpedUv + dispOffset, vec2(0.001), vec2(0.999))).rgb;
    vec3 colBack = texture(u_color, clamp(warpedUv - dispOffset, vec2(0.001), vec2(0.999))).rgb;
    vec3 col = mix(colBase, (colBase + colFwd + colBack) / 3.0, localEnergy * 0.75);

    // Subtle honey specular liquid highlight proportional to local shear & wave slope.
    vec2 slopeDir = gradMag > 0.0001 ? grad / gradMag : vec2(0.0);
    float dirSheen = max(0.0, dot(slopeDir, normalize(vec2(-0.45, 0.85))));
    float shearEnergy = smoothstep(0.015, 0.26, gradMag) * (0.35 + 0.65 * dirSheen);
    float velSheen = smoothstep(0.08, 1.4, length(vel)) * 0.30;
    float spec = clamp((shearEnergy + velSheen) * u_gloss, 0.0, 0.16);
    col = blendPremul(col, vec4(vec3(0.92941, 0.91765, 0.97255) * spec, spec));

    // Private-browsing tint (#280D36 @ 0.24).
    if (u_private_alpha > 0.001) {
        float pAlpha = 0.24 * clamp(u_private_alpha, 0.0, 1.0);
        col = blendPremul(col, vec4(vec3(0.15686, 0.05098, 0.21176) * pAlpha, pAlpha));
    }

    // Subtle frosted micro-grain overlay matching ATMOSPHERIC_GRAIN_AGSL.
    if (u_grain_enabled > 0.5) {
        vec2 p1 = floor(gl_FragCoord.xy);
        vec2 p2 = floor(gl_FragCoord.xy * 0.5);
        float n = mix(hash12(p1), hash12(p2 + 19.7), 0.42);
        float centered = n - 0.5;
        float shade = centered > 0.0 ? 1.0 : 0.0;
        float a = abs(centered) * 0.14;
        col = col * (1.0 - a) + vec3(shade * a);
    }

    fragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
}
"""
}
