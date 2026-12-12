#version 460 compatibility

in vec2 UV;
flat in vec4 UVRect;
flat in uint Color;
flat in uint Page;
flat in uint Hint;
flat in vec2 VanillaShadowUVOffset;

flat in uvec4 ObfParam0;
flat in uvec4 ObfParam1;
flat in uvec4 ObfParam2;
flat in uvec4 ObfParam3;
flat in uvec4 ObfParam4;
flat in uvec4 ObfParam5;
flat in uvec4 ObfParam6;
flat in uvec4 ObfParam7;

uniform sampler2DArray atlas;
uniform uint sdfSpread;

uniform int KirinoEngine_UI_textEdgeMode = 0;
uniform float KirinoEngine_UI_textSmoothingScale = 1.0;
uniform bool KirinoEngine_UI_textVanillaShadow = true;

out vec4 FragColor;

float sdfCoverage(float dist, float edge, float width)
{
    if (KirinoEngine_UI_textEdgeMode == 1) return step(edge, dist);
    float w = width * KirinoEngine_UI_textSmoothingScale;
    return smoothstep(edge - w, edge + w, dist);
}

vec3 sdfCoverage(vec3 dist, float edge, vec3 width)
{
    if (KirinoEngine_UI_textEdgeMode == 1) return step(vec3(edge), dist);
    vec3 w = width * KirinoEngine_UI_textSmoothingScale;
    return smoothstep(vec3(edge) - w, vec3(edge) + w, dist);
}

const uint TEXT_COLOR_PALETTE_32[32] = uint[32](
    0x000000u, //  0 black
    0x0000AAu, //  1 dark blue
    0x00AA00u, //  2 dark green
    0x00AAAAu, //  3 dark aqua
    0xAA0000u, //  4 dark red
    0xAA00AAu, //  5 dark purple
    0xFFAA00u, //  6 gold
    0xAAAAAAu, //  7 gray
    0x555555u, //  8 dark gray
    0x5555FFu, //  9 blue
    0x55FF55u, // 10 green
    0x55FFFFu, // 11 aqua
    0xFF5555u, // 12 red
    0xFF55FFu, // 13 light purple
    0xFFFF55u, // 14 yellow
    0xFFFFFFu, // 15 white
    0x2B2B2Bu, // 16 charcoal
    0x808080u, // 17 neutral gray
    0xC0C0C0u, // 18 silver
    0xE6E6E6u, // 19 soft white
    0x800000u, // 20 maroon
    0xFF8000u, // 21 orange
    0x808000u, // 22 olive
    0x80FF00u, // 23 lime
    0x008000u, // 24 forest green
    0x008080u, // 25 teal
    0x0080FFu, // 26 sky blue
    0x000080u, // 27 navy
    0x8000FFu, // 28 violet
    0x800080u, // 29 purple
    0xFF0080u, // 30 rose
    0xFF80B5u);// 31 pink

uint decodeTextColor(uint hint)
{
    uint index = hint & 0x1Fu;
    return 0xFF000000u | TEXT_COLOR_PALETTE_32[index];
}

vec2 atlasToGlyphLocal(vec2 atlasUV)
{
    return (atlasUV - UVRect.xy) / (UVRect.zw - UVRect.xy);
}

vec2 glyphLocalToAtlas(vec2 localUV)
{
    return mix(UVRect.xy, UVRect.zw, localUV);
}

vec2 glyphTexelSize()
{
    vec2 atlasSize = vec2(textureSize(atlas, 0).xy);
    return abs(UVRect.zw - UVRect.xy) * atlasSize;
}

float lineSegmentSDF(vec2 localUV, vec2 localA, vec2 localB, vec2 sizePx, float halfThicknessPx)
{
    sizePx = max(sizePx, vec2(1.0));

    vec2 p = localUV * sizePx;
    vec2 a = localA * sizePx;
    vec2 b = localB * sizePx;

    vec2 pa = p - a;
    vec2 ba = b - a;

    float h = clamp(dot(pa, ba) / max(dot(ba, ba), 1e-6), 0.0, 1.0);
    float distancePx = length(pa - ba * h);
    float signedDistancePx = halfThicknessPx - distancePx;

    return clamp(0.5 + signedDistancePx * (0.5 / float(sdfSpread)), 0.0, 1.0);
}

float lineSegmentSDF(vec2 localUV, vec2 localA, vec2 localB, float halfThicknessPx)
{
    return lineSegmentSDF(localUV, localA, localB, glyphTexelSize(), halfThicknessPx);
}

float sampleAtlas(vec2 atlasUV)
{
    bool zeroGlyph = ((Hint & (1u << 31)) != 0u) && ((Hint & (1u << 30)) == 0u); // 10...
    bool emptyGlyph = ((Hint & (1u << 31)) == 0u) && ((Hint & (1u << 30)) != 0u); // 01...
    bool failedGlyph = ((Hint & (1u << 31)) != 0u) && ((Hint & (1u << 30)) != 0u); // 11...

    float dist = 0.0;

    if (zeroGlyph || failedGlyph)
    {
        vec2 localUV = atlasToGlyphLocal(atlasUV);

        if (any(lessThan(localUV, vec2(0.0))) || any(greaterThan(localUV, vec2(1.0))))
        {
            dist = 0.0;
        }
        else
        {
            vec2 sizePx = 1.0 / max(fwidth(localUV), vec2(1e-6));
            dist = max(dist, lineSegmentSDF(localUV, vec2(0.2, 0.2), vec2(0.8, 0.2), sizePx, 1.25));
            dist = max(dist, lineSegmentSDF(localUV, vec2(0.2, 0.8), vec2(0.8, 0.8), sizePx, 1.25));
            dist = max(dist, lineSegmentSDF(localUV, vec2(0.2, 0.2), vec2(0.2, 0.8), sizePx, 1.25));
            dist = max(dist, lineSegmentSDF(localUV, vec2(0.8, 0.2), vec2(0.8, 0.8), sizePx, 1.25));
            dist = max(dist, lineSegmentSDF(localUV, vec2(0.2, 0.2), vec2(0.8, 0.8), sizePx, 1.25));
            dist = max(dist, lineSegmentSDF(localUV, vec2(0.2, 0.8), vec2(0.8, 0.2), sizePx, 1.25));
        }
    }
    else if (!emptyGlyph)
    {
        dist = texture(atlas, vec3(atlasUV, float(Page))).r;
    }

    return dist;
}

vec4 unpackARGB(uint c)
{
    return vec4(
        float((c >> 16u) & 255u) / 255.0,
        float((c >> 8u) & 255u) / 255.0,
        float(c & 255u) / 255.0,
        float((c >> 24u) & 255u) / 255.0);
}

float sampleGlyphLocal(vec2 localUV)
{
    if (any(lessThan(localUV, vec2(0.0))) || any(greaterThan(localUV, vec2(1.0))))
    {
        return 0.0;
    }

    return sampleAtlas(glyphLocalToAtlas(localUV));
}

vec2 mirrorGlyphAcrossAxis(vec2 localUV, vec2 axis)
{
    vec2 sizePx = max(glyphTexelSize(), vec2(1.0));
    vec2 p = localUV * sizePx;
    vec2 center = sizePx * 0.5;
    axis = normalize(axis);
    vec2 relative = p - center;
    vec2 mirrored = center + 2.0 * axis * dot(relative, axis) - relative;
    return mirrored / sizePx;
}

const float BAND_COUNT = 5.0;
const float PRIMARY_SHIFT = 0.34;
const float SECONDARY_SHIFT = 0.14;
const float VERTICAL_SHIFT = 0.12;
const uint CELL_COUNT_X = 3u;
const uint CELL_COUNT_Y = 4u;
const float THRESHOLD_VARIATION = 0.09;

float obfuscatedGlyphRaw(vec2 atlasUV)
{
    bool zeroGlyph = ((Hint & (1u << 31)) != 0u) && ((Hint & (1u << 30)) == 0u); // 10...
    bool emptyGlyph = ((Hint & (1u << 31)) == 0u) && ((Hint & (1u << 30)) != 0u); // 01...
    bool failedGlyph = ((Hint & (1u << 31)) != 0u) && ((Hint & (1u << 30)) != 0u); // 11...

    if (zeroGlyph || failedGlyph)
    {
        return sampleAtlas(atlasUV);
    }
    else if (emptyGlyph)
    {
        return 0.0;
    }

    vec2 localUV = atlasToGlyphLocal(atlasUV);

    if (any(lessThan(localUV, vec2(0.0))) || any(greaterThan(localUV, vec2(1.0))))
    {
        return 0.0;
    }

    uint baseSeed = ObfParam0.x;

    // 0 .. 4
    uint band = min(uint(floor(localUV.y * BAND_COUNT)), uint(BAND_COUNT) - 1u);

    float bandRand = 0.0;
    if (band == 0u)
    {
        bandRand = uintBitsToFloat(ObfParam0.y);
    }
    else if (band == 1u)
    {
        bandRand = uintBitsToFloat(ObfParam0.z);
    }
    else if (band == 2u)
    {
        bandRand = uintBitsToFloat(ObfParam0.w);
    }
    else if (band == 3u)
    {
        bandRand = uintBitsToFloat(ObfParam1.x);
    }
    else if (band == 4u)
    {
        bandRand = uintBitsToFloat(ObfParam1.y);
    }

    vec2 p0 = localUV;
    vec2 p1 = localUV;

    p0.x += (bandRand - 0.5) * PRIMARY_SHIFT;
    float mirrorRand = uintBitsToFloat(ObfParam2.w);
    if (mirrorRand > 0.5)
    {
        p1.x = 1.0 - p1.x;
    }

    float axisRand = uintBitsToFloat(ObfParam3.x);
    float angle = axisRand * 3.14159265359;
    vec2 axis = vec2(cos(angle), sin(angle));
    p0 = mirrorGlyphAcrossAxis(p0, axis);

    float secondBandRand = 0.0;
    if (band == 0u)
    {
        secondBandRand = uintBitsToFloat(ObfParam1.z);
    }
    else if (band == 1u)
    {
        secondBandRand = uintBitsToFloat(ObfParam1.w);
    }
    else if (band == 2u)
    {
        secondBandRand = uintBitsToFloat(ObfParam2.x);
    }
    else if (band == 3u)
    {
        secondBandRand = uintBitsToFloat(ObfParam2.y);
    }
    else if (band == 4u)
    {
        secondBandRand = uintBitsToFloat(ObfParam2.z);
    }

    p1.x += (secondBandRand - 0.5) * SECONDARY_SHIFT;

    float verticalRand = uintBitsToFloat(ObfParam3.y);
    p1.y += verticalRand * VERTICAL_SHIFT;

    float a = sampleGlyphLocal(p0);
    float b = sampleGlyphLocal(p1);

    float mode = uintBitsToFloat(ObfParam3.z);

    float sdf;

    if (mode < 0.45)
    {
        sdf = a;
    }
    else if (mode < 0.82)
    {
        sdf = max(a, b);
    }
    else
    {
        sdf = min(a, b);
    }

    uint cellX = min(uint(floor(localUV.x * float(CELL_COUNT_X))), CELL_COUNT_X - 1u);
    uint cellY = min(uint(floor(localUV.y * float(CELL_COUNT_Y))), CELL_COUNT_Y - 1u);

    // 0 .. 11
    uint cellIndex = cellX + cellY * CELL_COUNT_X;

    float cellRand = 0.0;
    if (cellIndex == 0u)
    {
        cellRand = uintBitsToFloat(ObfParam3.w);
    }
    else if (cellIndex == 1u)
    {
        cellRand = uintBitsToFloat(ObfParam4.x);
    }
    else if (cellIndex == 2u)
    {
        cellRand = uintBitsToFloat(ObfParam4.y);
    }
    else if (cellIndex == 3u)
    {
        cellRand = uintBitsToFloat(ObfParam4.z);
    }
    else if (cellIndex == 4u)
    {
        cellRand = uintBitsToFloat(ObfParam4.w);
    }
    else if (cellIndex == 5u)
    {
        cellRand = uintBitsToFloat(ObfParam5.x);
    }
    else if (cellIndex == 6u)
    {
        cellRand = uintBitsToFloat(ObfParam5.y);
    }
    else if (cellIndex == 7u)
    {
        cellRand = uintBitsToFloat(ObfParam5.z);
    }
    else if (cellIndex == 8u)
    {
        cellRand = uintBitsToFloat(ObfParam5.w);
    }
    else if (cellIndex == 9u)
    {
        cellRand = uintBitsToFloat(ObfParam6.x);
    }
    else if (cellIndex == 10u)
    {
        cellRand = uintBitsToFloat(ObfParam6.y);
    }
    else if (cellIndex == 11u)
    {
        cellRand = uintBitsToFloat(ObfParam6.z);
    }

    float thresholdOffset = (cellRand - 0.5) * THRESHOLD_VARIATION;

    sdf -= thresholdOffset;

    float addStroke = uintBitsToFloat(ObfParam6.w);
    if (addStroke > 0.84)
    {
        float x0 = uintBitsToFloat(ObfParam7.x);
        float tilt = uintBitsToFloat(ObfParam7.y);
        vec2 start = vec2(x0 - tilt, 0.18);
        vec2 end = vec2(x0 + tilt, 0.82);
        float stroke = lineSegmentSDF(localUV, start, end, 1.25);
        sdf = max(sdf, stroke);
    }

    float addBar = uintBitsToFloat(ObfParam7.z);
    if (addBar > 0.74)
    {
        float y = uintBitsToFloat(ObfParam7.w);
        float bar = lineSegmentSDF(localUV, vec2(0.22, y), vec2(0.78, y), 1.25);
        sdf = max(sdf, bar);
    }

    return clamp(sdf, 0.0, 1.0);
}

void sort2(inout float a, inout float b)
{
    if (a > b)
    {
        float t = a;
        a = b;
        b = t;
    }
}

float median5(float a, float b, float c, float d, float e)
{
    sort2(a, b);
    sort2(d, e);
    sort2(c, e);
    sort2(c, d);
    sort2(a, d);
    sort2(a, c);
    sort2(b, e);
    sort2(b, d);
    sort2(b, c);

    return c;
}

float obfuscatedGlyph(vec2 atlasUV)
{
    bool zeroGlyph = ((Hint & (1u << 31)) != 0u) && ((Hint & (1u << 30)) == 0u); // 10...
    bool emptyGlyph = ((Hint & (1u << 31)) == 0u) && ((Hint & (1u << 30)) != 0u); // 01...
    bool failedGlyph = ((Hint & (1u << 31)) != 0u) && ((Hint & (1u << 30)) != 0u); // 11...

    if (zeroGlyph || emptyGlyph || failedGlyph)
    {
        return obfuscatedGlyphRaw(atlasUV);
    }

    vec2 texel = 1.0 / vec2(textureSize(atlas, 0).xy);

    vec2 dx = vec2(texel.x, 0.0);
    vec2 dy = vec2(0.0, texel.y);

    float c = obfuscatedGlyphRaw(atlasUV);
    float l = obfuscatedGlyphRaw(atlasUV - dx);
    float r = obfuscatedGlyphRaw(atlasUV + dx);
    float u = obfuscatedGlyphRaw(atlasUV - dy);
    float d = obfuscatedGlyphRaw(atlasUV + dy);

    float m = median5(c, l, r, u, d);
    float cleaned = min(c, m);

    return mix(cleaned, max(cleaned, m), 0.2);
}

float obfuscatedMask(vec2 atlasUV, float edge, float w)
{
    float dist = obfuscatedGlyphRaw(atlasUV);
    return sdfCoverage(dist, edge, w);
}

float obfuscatedShadowMask(vec2 atlasUV, float edge, float w)
{
    vec2 texel = 1.0 / vec2(textureSize(atlas, 0).xy);

    vec2 dx = vec2(texel.x, 0.0);
    vec2 dy = vec2(0.0, texel.y);

    float c = obfuscatedMask(atlasUV, edge, w);
    float l = obfuscatedMask(atlasUV - dx, edge, w);
    float r = obfuscatedMask(atlasUV + dx, edge, w);
    float u = obfuscatedMask(atlasUV - dy, edge, w);
    float d = obfuscatedMask(atlasUV + dy, edge, w);

    float support = (c + l + r + u + d) * 0.2;

    return c * smoothstep(0.35, 0.65, support);
}

float directionalShadow(bool enableObfuscated, vec2 atlasUV, vec2 texel, float fillEdge, float w)
{
    const vec2 SHADOW_DIR = normalize(vec2(1.0, 1.0));
    const float SHADOW_LENGTH = 6.0;

    int shadowSteps = enableObfuscated ? 5 : 20;
    float stepSize = (SHADOW_LENGTH - 1.0) / float(shadowSteps);
    vec2 sideUV = vec2(-SHADOW_DIR.y, SHADOW_DIR.x) * texel;

    vec3 shadow = vec3(0.0);

    for (int i = 0; i <= shadowSteps; i++)
    {
        float shadowDistance = 1.0 + float(i) * stepSize;
        vec2 shadowUV = atlasUV - SHADOW_DIR * texel * shadowDistance;

        vec3 mask;
        if (enableObfuscated)
        {
            mask = vec3(obfuscatedShadowMask(shadowUV, fillEdge, w));
        }
        else
        {
            vec3 dist = vec3(
                sampleAtlas(shadowUV),
                sampleAtlas(shadowUV - sideUV),
                sampleAtlas(shadowUV + sideUV));
            vec3 width = max(fwidth(dist), vec3(0.001));
            mask = sdfCoverage(dist, fillEdge, width);
        }

        float t = clamp((shadowDistance - 1.0) / (SHADOW_LENGTH - 1.0), 0.0, 1.0);
        float weight = mix(1.0, 0.55, pow(t, 1.5));
        shadow = max(shadow, mask * weight);
    }

    return max(shadow.x, min(shadow.y, shadow.z));
}

float vanillaGlyph(bool enableObfuscated, vec2 atlasUV)
{
    vec2 localUV = atlasToGlyphLocal(atlasUV);
    if (any(lessThan(localUV, vec2(0.0))) || any(greaterThan(localUV, vec2(1.0)))) return 0.0;
    return enableObfuscated ? obfuscatedGlyph(atlasUV) : sampleAtlas(atlasUV);
}

void main()
{
    bool enableBold = (Hint & (1u << 25)) != 0u;
    bool enableOutline = (Hint & (1u << 16)) != 0u;
    bool enableShadow = (Hint & (1u << 29)) != 0u;
    bool enableObfuscated = (Hint & (1u << 24)) != 0u;

    vec4 color = unpackARGB(Color);
    vec4 outlineColor = enableOutline ? vec4(unpackARGB(decodeTextColor(Hint)).xyz, color.a) : vec4(0.0, 0.0, 0.0, color.a);
    vec4 shadowColor = KirinoEngine_UI_textVanillaShadow
        ? unpackARGB(((Color & 0x00FCFCFCu) >> 2u) | (Color & 0xFF000000u))
        : vec4(0.0, 0.0, 0.0, color.a * 0.525);
    float boldness = enableBold ? 0.1 : 0.0;

    vec2 texel = 1.0 / vec2(textureSize(atlas, 0).xy);
    float dist = KirinoEngine_UI_textVanillaShadow
        ? vanillaGlyph(enableObfuscated, UV)
        : (enableObfuscated
            ? obfuscatedGlyph(UV)
            : sampleAtlas(UV));
    float w = max(fwidth(dist), 0.001);

    float edge = 0.5;
    float outlineThickness = enableOutline ? 0.05 : 0.0;

    float fillEdge = edge - boldness;
    float outerEdge = fillEdge - outlineThickness;

    float fill = sdfCoverage(dist, fillEdge, w);
    float outer = enableOutline ? sdfCoverage(dist, outerEdge, w) : fill;
    float stroke = enableOutline ? max(outer - fill, 0.0) : 0.0;

    float shadow = 0.0;
    if (enableShadow)
    {
        if (KirinoEngine_UI_textVanillaShadow)
        {
            float shadowDist = vanillaGlyph(enableObfuscated, UV - VanillaShadowUVOffset);
            float shadowWidth = max(fwidth(shadowDist), 0.001);
            shadow = sdfCoverage(shadowDist, fillEdge, shadowWidth);
        }
        else
        {
            shadow = directionalShadow(enableObfuscated, UV, texel, fillEdge, w);
        }
    }

    float fillAlpha = fill * color.a;
    float outlineAlpha = stroke * outlineColor.a;

    vec3 mainPremulRgb = color.rgb * fillAlpha + outlineColor.rgb * outlineAlpha * (1.0 - fillAlpha);
    float mainAlpha = fillAlpha + outlineAlpha * (1.0 - fillAlpha);
    float shadowAlpha = shadow * shadowColor.a;
    vec3 premulRgb = mainPremulRgb + shadowColor.rgb * shadowAlpha * (1.0 - mainAlpha);

    float alpha = mainAlpha + shadowAlpha * (1.0 - mainAlpha);
    vec3 rgb = alpha > 0.0 ? premulRgb / alpha : vec3(0.0);

    FragColor = vec4(rgb, alpha);
}
