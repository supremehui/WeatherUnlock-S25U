package com.weatherunlock;

import java.util.Locale;

/**
 * v2.0 Unified Multi-Layer Climate AGSL Engine:
 * - Instant on screen wake (zero 6s fog fade-in delay)
 * - Seam-free 32-bit polynomial FBM (3-octave fast GPU path)
 * - Realistic day/sunset/night multi-layer composition:
 *   Sunny, Sunset/Sunrise, Partly Cloudy (half-veiled sun + clouds), Cloudy,
 *   Overcast (dark storm clouds + dim grade), Moonlight + Stars, Cloudy Night (clouds veiling moon),
 *   Overcast Night, Haze/Dust (day & night), Wind (day & night), plus Rain/Snow night & lightning patches.
 */
public final class CustomWeatherShaders {

    private static final String COMMON_HEADER =
            "uniform shader background;\n" +
            "uniform shader blurredBackground;\n" +
            "uniform float2 uvOffsetBgd;\n" +
            "uniform float2 uvScaleBgd;\n" +
            "uniform int deviceAndState;\n" +
            "uniform float timeBackground;\n" +
            "uniform half screenAspectRatio;\n" +
            "uniform half2 screenSize;\n" +
            "uniform float densityBGFactor;\n" +
            "uniform float speedBGFactor;\n" +
            "uniform float resetFog;\n" +
            "uniform float resetTime;\n" +
            "\n" +
            "const int DEVICE_FLIP_FLIPPED = 1;\n" +
            "const int DEVICE_FOLD_OPEN = 4;\n" +
            "\n" +
            "float hash21(float2 p) {\n" +
            "    float3 p3 = fract(float3(p.xyx) * 0.1031);\n" +
            "    p3 += dot(p3, p3.yzx + 33.33);\n" +
            "    return fract((p3.x + p3.y) * p3.z);\n" +
            "}\n" +
            "\n" +
            "float valueNoise(float2 uv) {\n" +
            "    float2 gv = fract(uv);\n" +
            "    float2 id = floor(uv);\n" +
            "    gv = gv * gv * gv * (gv * (gv * 6.0 - 15.0) + 10.0);\n" +
            "    float a = hash21(id);\n" +
            "    float b = hash21(id + float2(1.0, 0.0));\n" +
            "    float c = hash21(id + float2(0.0, 1.0));\n" +
            "    float d = hash21(id + float2(1.0, 1.0));\n" +
            "    return mix(mix(a, b, gv.x), mix(c, d, gv.x), gv.y);\n" +
            "}\n" +
            "\n" +
            "float fbm3(float2 uv) {\n" +
            "    float v = 0.0;\n" +
            "    float amp = 0.54;\n" +
            "    float2x2 rot = float2x2(0.80, 0.60, -0.60, 0.80);\n" +
            "    for (int i = 0; i < 3; i++) {\n" +
            "        v += valueNoise(uv) * amp;\n" +
            "        uv = rot * uv * 2.05 + float2(17.3, 9.2);\n" +
            "        amp *= 0.50;\n" +
            "    }\n" +
            "    return v;\n" +
            "}\n" +
            "\n" +
            "vec3 applyNightGrade(vec3 rgb, float2 uv, float dk) {\n" +
            "    if (dk <= 0.001) return rgb;\n" +
            "    float luma = dot(rgb, vec3(0.299, 0.587, 0.114));\n" +
            "    vec3 muted = mix(rgb, vec3(luma), 0.42 * dk);\n" +
            "    vec3 graded = pow(max(muted, vec3(0.0001)), vec3(1.0 + 0.70 * dk));\n" +
            "    float skyW = smoothstep(0.95, 0.05, uv.y);\n" +
            "    vec3 tint = mix(vec3(0.32, 0.40, 0.58), vec3(0.16, 0.24, 0.48), skyW);\n" +
            "    vec3 outCol = graded * mix(vec3(1.0), tint, dk);\n" +
            "    return mix(outCol, vec3(0.03, 0.06, 0.15), 0.40 * skyW * dk);\n" +
            "}\n" +
            "\n" +
            "vec3 applyOvercastGrade(vec3 rgb, float2 uv, float amt) {\n" +
            "    if (amt <= 0.001) return rgb;\n" +
            "    float luma = dot(rgb, vec3(0.299, 0.587, 0.114));\n" +
            "    vec3 desat = mix(rgb, vec3(luma), 0.48 * amt);\n" +
            "    vec3 dim = pow(max(desat, vec3(0.0001)), vec3(1.0 + 0.45 * amt));\n" +
            "    float skyW = smoothstep(0.95, 0.05, uv.y);\n" +
            "    vec3 coolGray = mix(vec3(0.76, 0.79, 0.84), vec3(0.54, 0.58, 0.65), skyW);\n" +
            "    return dim * mix(vec3(1.0), coolGray, amt);\n" +
            "}\n" +
            "\n" +
            "vec3 applyTwilightGrade(vec3 rgb, float2 uv, float amt) {\n" +
            "    if (amt <= 0.001) return rgb;\n" +
            "    float skyW = smoothstep(0.90, 0.0, uv.y);\n" +
            "    vec3 warmCol = mix(rgb, rgb * vec3(1.06, 0.82, 0.66), 0.48 * amt * skyW);\n" +
            "    vec3 grad = mix(vec3(1.0, 0.54, 0.26), vec3(0.42, 0.22, 0.40), smoothstep(0.38, 0.0, uv.y));\n" +
            "    return warmCol + (1.0 - warmCol) * grad * (0.24 * amt * skyW);\n" +
            "}\n";

    private static float clamp(float v, float lo, float hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static String f(float v) {
        return String.format(Locale.US, "%.4f", v);
    }

    /**
     * Unified Sky Composer for Sunny / Sunset / Partly Cloudy / Cloudy / Overcast (Day & Night).
     *
     * @param celestialType 0=none, 1=day sun, 2=sunset sun, 3=moon
     * @param cloudAmount   0.0 (clear) .. 1.0 (heavy overcast)
     * @param cloudDarkness 0.0 (bright white clouds) .. 1.0 (dark storm/night clouds)
     * @param cloudSpeed    cloud drift speed multiplier
     * @param skyHeight     vertical coverage of clouds (0.3..1.0)
     * @param glow          sun/moon halo intensity
     * @param stars         star density/brightness (0 for day)
     * @param starSpeed     twinkle/ray speed
     * @param nightDarkness day-for-night grading strength (0 for day)
     * @param overcastDim   daytime overcast darkening strength (0..1)
     */
    public static String buildUnifiedSkyAgsl(
            int celestialType,
            float cloudAmount,
            float cloudDarkness,
            float cloudSpeed,
            float skyHeight,
            float glow,
            float stars,
            float starSpeed,
            float nightDarkness,
            float overcastDim
    ) {
        float cAmt = clamp(cloudAmount, 0.0f, 1.0f);
        float cDark = clamp(cloudDarkness, 0.0f, 1.0f);
        float cSpd = clamp(cloudSpeed, 0.15f, 3.5f);
        float sh = clamp(skyHeight, 0.30f, 1.05f);
        float gl = clamp(glow, 0.05f, 1.0f);
        float st = clamp(stars, 0.0f, 1.0f);
        float sp = clamp(starSpeed, 0.20f, 3.0f);
        float dk = clamp(nightDarkness, 0.0f, 1.0f);
        float ov = clamp(overcastDim, 0.0f, 1.0f);
        float starThreshold = 0.965f - st * 0.055f;

        StringBuilder sb = new StringBuilder(4096);
        sb.append(COMMON_HEADER);
        sb.append("vec4 main(float2 fragCoord) {\n");
        sb.append("    float2 res = max(float2(screenSize), float2(1.0));\n");
        sb.append("    float2 uv = fragCoord / res;\n");
        sb.append("    float2 p = fragCoord / res.x;\n");
        sb.append("    float aspect = res.x / res.y;\n");
        sb.append("    vec4 col = background.eval(fragCoord * uvScaleBgd + uvOffsetBgd);\n");

        // 1. Base atmospheric color grading (night / overcast / sunset warm wash)
        if (dk > 0.001f) {
            sb.append("    col.rgb = applyNightGrade(col.rgb, uv, ").append(f(dk)).append(");\n");
        }
        if (ov > 0.001f) {
            sb.append("    col.rgb = applyOvercastGrade(col.rgb, uv, ").append(f(ov)).append(");\n");
        }
        if (celestialType == 2) {
            // Sunset / Sunrise warm golden-orange & violet twilight wash
            sb.append("    float sunsetSky = smoothstep(0.85, 0.0, uv.y);\n");
            sb.append("    vec3 sunsetGrad = mix(vec3(1.0, 0.56, 0.28), vec3(0.45, 0.24, 0.42), smoothstep(0.35, 0.0, uv.y));\n");
            sb.append("    col.rgb = mix(col.rgb, col.rgb * vec3(1.08, 0.84, 0.68), 0.45 * sunsetSky);\n");
            sb.append("    col.rgb = col.rgb + (1.0 - col.rgb) * sunsetGrad * (0.28 * sunsetSky * ").append(f(gl)).append(");\n");
        }

        // 2. Precompute cloud density if enabled (so clouds can realistically VEIL sun/moon/stars!)
        sb.append("    float cloudAlpha = 0.0;\n");
        sb.append("    float cloudDetail = 0.5;\n");
        if (cAmt > 0.01f) {
            sb.append("    if (uv.y < ").append(f(sh)).append(") {\n");
            sb.append("        float ct = timeBackground * 0.12 * ").append(f(cSpd)).append(" * max(0.5, speedBGFactor * 0.4);\n");
            sb.append("        float n1 = fbm3(float2(p.x * 1.35 - ct * 0.45, p.y * 2.4 + ct * 0.03));\n");
            sb.append("        float n2 = fbm3(float2(p.x * 2.25 - ct * 0.85 + 4.2, p.y * 3.4 - ct * 0.04) + float2(n1 * 0.5, n1 * 0.25));\n");
            sb.append("        cloudDetail = n2;\n");
            // Higher cloudAmount lowers threshold for fuller coverage
            float loEdge = clamp(0.48f - cAmt * 0.24f, 0.18f, 0.48f);
            float hiEdge = clamp(0.82f - cAmt * 0.14f, 0.58f, 0.82f);
            sb.append("        float rawCloud = smoothstep(").append(f(loEdge)).append(", ").append(f(hiEdge)).append(", n1 * 0.55 + n2 * 0.55);\n");
            sb.append("        float skyMask = smoothstep(").append(f(sh)).append(", 0.05, uv.y);\n");
            sb.append("        cloudAlpha = clamp(rawCloud * skyMask * ").append(f(cAmt)).append(", 0.0, 0.90);\n");
            sb.append("    }\n");
        }

        // 3. Celestial body (Sun / Sunset Sun / Moon) + Stars — occluded behind clouds!
        if (celestialType == 1 || celestialType == 2) {
            boolean isSunset = (celestialType == 2);
            sb.append("    float stime = timeBackground * 0.35 * ").append(f(sp)).append(";\n");
            sb.append("    float2 sunPos = float2(").append(isSunset ? "0.80" : "0.83")
              .append(" + 0.008 * sin(stime * 0.35), ").append(isSunset ? "0.17" : "0.115")
              .append(" + 0.005 * cos(stime * 0.28));\n");
            sb.append("    float2 dp = (uv - sunPos) * float2(aspect, 1.0);\n");
            sb.append("    float dist = length(dp);\n");
            sb.append("    float sunR = ").append(isSunset ? "0.046" : "0.040").append(";\n");
            sb.append("    float disc = smoothstep(sunR + 0.007, sunR - 0.004, dist);\n");
            sb.append("    float limb = smoothstep(sunR, 0.0, dist);\n");
            sb.append("    vec3 discColor = ").append(isSunset
                    ? "mix(vec3(1.0, 0.48, 0.16), vec3(1.0, 0.92, 0.68), limb);\n"
                    : "mix(vec3(1.0, 0.88, 0.52), vec3(1.0, 0.99, 0.94), limb);\n");
            sb.append("    float corona = exp(-max(0.0, dist - sunR * 0.7) * 14.0) * 0.75;\n");
            sb.append("    float scatter = exp(-dist * 2.4) * 0.40;\n");
            sb.append("    float angle = atan(dp.y, dp.x);\n");
            sb.append("    float rays1 = 0.5 + 0.5 * sin(angle * 8.0 + stime * 0.45);\n");
            sb.append("    float rays2 = 0.5 + 0.5 * sin(angle * 15.0 - stime * 0.28 + 1.3);\n");
            sb.append("    float rays = (rays1 * 0.6 + rays2 * 0.4) * exp(-dist * 2.8) * smoothstep(sunR * 0.5, sunR * 1.4, dist) * 0.32;\n");
            sb.append("    float cloudAtten = 1.0 - cloudAlpha * 0.78;\n");
            sb.append("    float glowA = clamp((corona + scatter + rays) * ").append(f(gl)).append(" * cloudAtten, 0.0, 0.90);\n");
            sb.append("    vec3 sunTint = ").append(isSunset
                    ? "mix(vec3(1.0, 0.52, 0.22), vec3(1.0, 0.86, 0.55), clamp(corona, 0.0, 1.0));\n"
                    : "mix(vec3(1.0, 0.88, 0.62), vec3(1.0, 0.97, 0.88), clamp(corona, 0.0, 1.0));\n");
            sb.append("    col.rgb = col.rgb + (1.0 - col.rgb) * sunTint * glowA * 0.72;\n");
            sb.append("    col.rgb = mix(col.rgb, discColor, clamp(disc * (0.75 + 0.25 * ").append(f(gl)).append(") * (1.0 - cloudAlpha * 0.85), 0.0, 0.98));\n");
        } else if (celestialType == 3) {
            sb.append("    float mtime = timeBackground * 0.60 * ").append(f(sp)).append(";\n");
            sb.append("    float2 moonPos = float2(0.83, 0.115);\n");
            sb.append("    float2 dp = (uv - moonPos) * float2(aspect, 1.0);\n");
            sb.append("    float dist = length(dp);\n");
            sb.append("    float moonR = 0.036;\n");
            sb.append("    float breathe = 0.93 + 0.07 * sin(mtime * 0.50);\n");
            sb.append("    float innerHalo = exp(-max(0.0, dist - moonR * 0.7) * 15.0) * 0.72;\n");
            sb.append("    float outerHalo = exp(-dist * 2.9) * 0.45;\n");
            sb.append("    float angle = atan(dp.y, dp.x);\n");
            sb.append("    float moonRays = (0.5 + 0.5 * sin(angle * 6.0 + mtime * 0.25)) * exp(-dist * 3.5) * smoothstep(moonR * 0.8, moonR * 1.6, dist) * 0.16;\n");
            sb.append("    float cloudAtten = 1.0 - cloudAlpha * 0.75;\n");
            sb.append("    float haloA = clamp((innerHalo + outerHalo + moonRays) * breathe * ").append(f(gl)).append(" * cloudAtten, 0.0, 0.90);\n");
            sb.append("    col.rgb = col.rgb + (1.0 - col.rgb) * vec3(0.72, 0.85, 1.0) * haloA * 0.66;\n");

            if (st > 0.01f) {
                sb.append("    if (uv.y < 0.68 && dist > moonR * 1.25) {\n");
                sb.append("        float skyFade = smoothstep(0.68, 0.08, uv.y) * (1.0 - cloudAlpha * 0.92);\n");
                sb.append("        if (skyFade > 0.02) {\n");
                sb.append("            float starSum = 0.0;\n");
                sb.append("            float2 sUv1 = p * 22.0;\n");
                sb.append("            float2 sId1 = floor(sUv1); float2 sGv1 = fract(sUv1) - 0.5;\n");
                sb.append("            float r1 = hash21(sId1);\n");
                sb.append("            if (r1 > ").append(f(starThreshold)).append(") {\n");
                sb.append("                float2 off = float2(fract(r1 * 31.7) - 0.5, fract(r1 * 57.3) - 0.5) * 0.62;\n");
                sb.append("                float tw = 0.40 + 0.60 * sin(mtime * (1.8 + fract(r1 * 13.1) * 2.2) + r1 * 62.8);\n");
                sb.append("                starSum += smoothstep(0.11, 0.012, length(sGv1 - off)) * tw;\n");
                sb.append("            }\n");
                sb.append("            float2 sUv2 = p * 38.0 + float2(11.4, 5.7);\n");
                sb.append("            float2 sId2 = floor(sUv2); float2 sGv2 = fract(sUv2) - 0.5;\n");
                sb.append("            float r2 = hash21(sId2);\n");
                sb.append("            if (r2 > ").append(f(starThreshold + 0.01f)).append(") {\n");
                sb.append("                float2 off = float2(fract(r2 * 19.3) - 0.5, fract(r2 * 41.9) - 0.5) * 0.60;\n");
                sb.append("                float tw = 0.35 + 0.65 * sin(mtime * (2.4 + fract(r2 * 17.7) * 2.5) + r2 * 47.1);\n");
                sb.append("                starSum += smoothstep(0.10, 0.015, length(sGv2 - off)) * tw * 0.72;\n");
                sb.append("            }\n");
                sb.append("            col.rgb += vec3(0.90, 0.95, 1.0) * clamp(starSum * skyFade * ").append(f(st)).append(", 0.0, 0.98);\n");
                sb.append("        }\n");
                sb.append("    }\n");
            }

            sb.append("    if (dist < moonR + 0.006) {\n");
            sb.append("        float moonDisc = smoothstep(moonR + 0.005, moonR - 0.003, dist);\n");
            sb.append("        float2 mUv = dp / moonR;\n");
            sb.append("        float z = sqrt(max(0.0, 1.0 - dot(mUv, mUv)));\n");
            sb.append("        float maria = fbm3(mUv * 2.6 + float2(2.3, 1.7));\n");
            sb.append("        float craterMask = smoothstep(0.42, 0.76, maria);\n");
            sb.append("        vec3 moonSurface = mix(vec3(0.96, 0.97, 0.94), vec3(0.72, 0.76, 0.84), craterMask * 0.58);\n");
            sb.append("        float light = clamp(0.72 + 0.28 * dot(normalize(float3(mUv, z)), normalize(float3(0.35, -0.25, 0.9))), 0.52, 1.08);\n");
            sb.append("        moonSurface *= light;\n");
            sb.append("        moonSurface = mix(moonSurface, vec3(0.92, 0.96, 1.0), smoothstep(0.65, 1.0, length(mUv)) * 0.35);\n");
            sb.append("        col.rgb = mix(col.rgb, moonSurface, clamp(moonDisc * (1.0 - cloudAlpha * 0.82), 0.0, 0.95));\n");
            sb.append("    }\n");
        }

        // 4. Composite clouds IN FRONT of sun/moon/stars so clouds realistically veil them!
        if (cAmt > 0.01f) {
            sb.append("    if (cloudAlpha > 0.005) {\n");
            sb.append("        vec4 blurCol = blurredBackground.eval(fragCoord * uvScaleBgd + uvOffsetBgd);\n");
            if (dk > 0.001f) {
                sb.append("        blurCol.rgb = applyNightGrade(blurCol.rgb, uv, ").append(f(dk)).append(");\n");
            }
            sb.append("        col = mix(col, blurCol, cloudAlpha * 0.28);\n");
            // Bright day clouds vs fiery sunset clouds vs dark overcast/night storm clouds
            if (celestialType == 2) {
                sb.append("        vec3 brightCloud = mix(vec3(0.96, 0.62, 0.44), vec3(1.0, 0.86, 0.62), cloudDetail);\n");
                sb.append("        vec3 darkCloud = mix(vec3(0.32, 0.22, 0.34), vec3(0.68, 0.38, 0.34), cloudDetail);\n");
            } else {
                sb.append("        vec3 brightCloud = mix(vec3(0.84, 0.89, 0.96), vec3(0.98, 0.99, 1.0), cloudDetail);\n");
                sb.append("        vec3 darkCloud = mix(vec3(0.14, 0.17, 0.24), vec3(0.34, 0.38, 0.46), cloudDetail);\n");
            }
            sb.append("        vec3 cloudCol = mix(brightCloud, darkCloud, ").append(f(cDark)).append(");\n");
            sb.append("        col.rgb = mix(col.rgb, cloudCol, cloudAlpha);\n");
            sb.append("    }\n");
        }

        sb.append("    return col;\n");
        sb.append("}\n");
        return sb.toString();
    }

    public static String buildHazeAgsl(float density, float speed, float warmth, float nightDarkness, float twilightAmt) {
        float dn = clamp(density, 0.05f, 1.0f);
        float sp = clamp(speed, 0.1f, 3.5f);
        float wm = clamp(warmth, 0.0f, 1.0f);
        float dk = clamp(nightDarkness, 0.0f, 1.0f);
        float tw = clamp(twilightAmt, 0.0f, 1.0f);
        return COMMON_HEADER +
                "vec4 main(float2 fragCoord) {\n" +
                "    float2 res = max(float2(screenSize), float2(1.0));\n" +
                "    float2 uv = fragCoord / res;\n" +
                "    vec4 col = background.eval(fragCoord * uvScaleBgd + uvOffsetBgd);\n" +
                "    vec4 blurCol = blurredBackground.eval(fragCoord * uvScaleBgd + uvOffsetBgd);\n" +
                "    col.rgb = applyTwilightGrade(applyNightGrade(col.rgb, uv, " + f(dk) + "), uv, " + f(tw) + ");\n" +
                "    blurCol.rgb = applyTwilightGrade(applyNightGrade(blurCol.rgb, uv, " + f(dk) + "), uv, " + f(tw) + ");\n" +
                "    float2 p = fragCoord / res.x;\n" +
                "    float t = timeBackground * 0.10 * " + f(sp) + " * max(0.5, speedBGFactor * 0.35);\n" +
                "    float n1 = fbm3(float2(p.x * 1.5 - t * 0.35, p.y * 1.8 + t * 0.06));\n" +
                "    float n2 = fbm3(float2(p.x * 2.5 - t * 0.65 + 7.1, p.y * 2.3 - t * 0.05) + float2(n1 * 0.65, 0.2));\n" +
                "    float haze = smoothstep(0.24, 0.82, n1 * 0.5 + n2 * 0.55);\n" +
                "    float veil = clamp((0.12 + haze * 0.65) * " + f(dn) + ", 0.0, 0.78);\n" +
                "    col = mix(col, blurCol, clamp(haze * 0.50 * " + f(dn) + ", 0.0, 0.55));\n" +
                "    vec3 coolSmog = vec3(0.76, 0.78, 0.80);\n" +
                "    vec3 warmSmog = vec3(0.84, 0.75, 0.58);\n" +
                "    vec3 smogColor = mix(coolSmog, warmSmog, " + f(wm) + ") * mix(0.95, 1.05, uv.y);\n" +
                "    smogColor = mix(smogColor, vec3(0.92, 0.66, 0.46), " + f(tw * 0.45f) + ");\n" +
                "    smogColor = mix(smogColor, smogColor * vec3(0.32, 0.36, 0.46), " + f(dk) + ");\n" +
                "    col.rgb = mix(col.rgb, smogColor, veil);\n" +
                "    return col;\n" +
                "}\n";
    }

    public static String buildWindAgsl(float strength, float speed, float motes, float nightDarkness, float twilightAmt) {
        float st = clamp(strength, 0.05f, 1.0f);
        float sp = clamp(speed, 0.2f, 3.5f);
        float mt = clamp(motes, 0.0f, 1.0f);
        float dk = clamp(nightDarkness, 0.0f, 1.0f);
        float tw = clamp(twilightAmt, 0.0f, 1.0f);
        float moteThreshold = 0.98f - mt * 0.14f;
        return COMMON_HEADER +
                "vec4 main(float2 fragCoord) {\n" +
                "    float2 res = max(float2(screenSize), float2(1.0));\n" +
                "    float2 uv = fragCoord / res;\n" +
                "    vec4 col = background.eval(fragCoord * uvScaleBgd + uvOffsetBgd);\n" +
                "    col.rgb = applyTwilightGrade(applyNightGrade(col.rgb, uv, " + f(dk) + "), uv, " + f(tw) + ");\n" +
                "    float2 p = fragCoord / res.x;\n" +
                "    float t = timeBackground * 0.50 * " + f(sp) + " * max(0.6, speedBGFactor * 0.4);\n" +
                "    float2 wp = float2(p.x * 0.98 + p.y * 0.20, -p.x * 0.20 + p.y * 0.98);\n" +
                "    float wave1 = sin(wp.x * 3.2 - t * 2.0) * 0.055;\n" +
                "    float s1 = fbm3(float2(wp.x * 0.72 - t * 1.4, (wp.y + wave1) * 9.0));\n" +
                "    float s2 = valueNoise(float2(wp.x * 1.35 - t * 2.1 + 5.3, (wp.y - wave1) * 14.0));\n" +
                "    float gustMask = smoothstep(0.32, 0.84, valueNoise(float2(wp.x * 0.55 - t * 0.65, wp.y * 1.6)));\n" +
                "    float ribbons = (smoothstep(0.52, 0.78, s1) * 0.55 + smoothstep(0.60, 0.85, s2) * 0.35) * gustMask;\n" +
                "    float2 mUv = float2(wp.x * 9.5 - t * 6.0, wp.y * 9.5 + sin(wp.x * 3.0 - t) * 0.35);\n" +
                "    float2 mId = floor(mUv); float2 mGv = fract(mUv) - 0.5;\n" +
                "    float rnd = hash21(mId);\n" +
                "    float mote = 0.0;\n" +
                "    if (rnd > " + f(moteThreshold) + ") {\n" +
                "        float2 off = float2(fract(rnd * 17.3) - 0.5, fract(rnd * 43.1) - 0.5) * 0.45;\n" +
                "        float2 d = mGv - off; d.x *= 0.32;\n" +
                "        mote = smoothstep(0.11, 0.02, length(d)) * 0.55 * " + f(mt) + ";\n" +
                "    }\n" +
                "    float windAlpha = clamp(ribbons * " + f(st) + " + mote, 0.0, 0.78);\n" +
                "    vec3 windColor = mix(vec3(0.92, 0.96, 1.0), vec3(1.0, 0.84, 0.70), " + f(tw * 0.6f) + ");\n" +
                "    windColor = mix(windColor, vec3(0.65, 0.76, 0.94), " + f(dk) + ");\n" +
                "    col.rgb = mix(col.rgb, windColor, windAlpha);\n" +
                "    return col;\n" +
                "}\n";
    }

    public static String buildAtmospherePostSnippet(float overcastDim, float nightDarkness, float twilightAmt, boolean enableLightning) {
        StringBuilder sb = new StringBuilder();
        if (twilightAmt > 0.01f) {
            float tw = clamp(twilightAmt, 0.0f, 1.0f);
            sb.append("{\n");
            sb.append("    float2 _tuv = fragCoord / max(screenSize, float2(1.0));\n");
            sb.append("    float _twW = smoothstep(0.90, 0.0, _tuv.y);\n");
            sb.append("    color.rgb = mix(color.rgb, color.rgb * vec3(1.06, 0.84, 0.68), ").append(f(0.42f * tw)).append(" * _twW);\n");
            sb.append("    color.rgb += (1.0 - color.rgb) * vec3(0.95, 0.52, 0.26) * (").append(f(0.16f * tw)).append(" * _twW);\n");
            sb.append("}\n");
        }
        if (overcastDim > 0.01f) {
            float ov = clamp(overcastDim, 0.0f, 1.0f);
            sb.append("{\n");
            sb.append("    float _luma = dot(color.rgb, vec3(0.299, 0.587, 0.114));\n");
            sb.append("    vec3 _desat = mix(color.rgb, vec3(_luma), ").append(f(0.35f * ov)).append(");\n");
            sb.append("    color.rgb = _desat * mix(vec3(1.0), vec3(0.68, 0.72, 0.80), ").append(f(ov)).append(");\n");
            sb.append("}\n");
        }
        if (nightDarkness > 0.01f) {
            float dk = clamp(nightDarkness, 0.0f, 1.0f);
            sb.append("{\n");
            sb.append("    float _luma = dot(color.rgb, vec3(0.299, 0.587, 0.114));\n");
            sb.append("    vec3 _muted = mix(color.rgb, vec3(_luma), ").append(f(0.35f * dk)).append(");\n");
            sb.append("    vec3 _graded = pow(max(_muted, vec3(0.0001)), vec3(").append(f(1.0f + 0.55f * dk)).append("));\n");
            sb.append("    color.rgb = _graded * mix(vec3(1.0), vec3(0.32, 0.40, 0.60), ").append(f(dk)).append(");\n");
            sb.append("}\n");
        }
        if (enableLightning) {
            // Periodic double-flash sky illumination + jagged bolt streak in upper sky (zero FPS cost!)
            sb.append("{\n");
            sb.append("    float _cyc = mod(time, 6.5);\n");
            sb.append("    float _f1 = exp(-pow((_cyc - 1.20) * 14.0, 2.0));\n");
            sb.append("    float _f2 = exp(-pow((_cyc - 1.44) * 18.0, 2.0)) * 0.85;\n");
            sb.append("    float _flash = clamp(_f1 + _f2, 0.0, 1.0);\n");
            sb.append("    if (_flash > 0.01) {\n");
            sb.append("        float2 _luv = fragCoord / max(screenSize, float2(1.0));\n");
            sb.append("        float _skyGlow = smoothstep(0.90, 0.0, _luv.y);\n");
            sb.append("        // Jagged bolt near upper-right/center\n");
            sb.append("        float _boltX = 0.64 + 0.04 * sin(_luv.y * 28.0) + 0.02 * sin(_luv.y * 71.0);\n");
            sb.append("        float _bolt = smoothstep(0.012, 0.001, abs(_luv.x - _boltX)) * smoothstep(0.52, 0.05, _luv.y);\n");
            sb.append("        color.rgb += vec3(0.75, 0.84, 1.0) * (_flash * 0.42 * _skyGlow);\n");
            sb.append("        color.rgb += vec3(0.96, 0.98, 1.0) * (_flash * _bolt * 1.4);\n");
            sb.append("    }\n");
            sb.append("}\n");
        }
        return sb.toString();
    }

    private CustomWeatherShaders() {
    }
}
