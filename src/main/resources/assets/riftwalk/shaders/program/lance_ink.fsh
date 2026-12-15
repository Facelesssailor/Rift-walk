#version 150

// Rift Walk screen light (lance, spire and other big rift effects).
// Wash 0..1: the strike floods the lower scene with warm light round where it lands, while the sky cools
// and the edges darken, so the strike is the warmest, brightest thing on screen (as in the reference panels).
// Ink 1 or 2 (optional, off by default): two comic-book negative frames at the moment of impact.

uniform sampler2D DiffuseSampler;
uniform vec2 OutSize;
uniform float Ink;
uniform float Wash;
uniform float CX;    // the strike on screen, 0..1
uniform float CY;
uniform float TintR;   // the light's colour
uniform float TintG;
uniform float TintB;
uniform float Heat;    // heat shimmer beside a beam: amount, the beam's ends on screen (0..1) and half width
uniform float HeatAX;
uniform float HeatAY;
uniform float HeatBX;
uniform float HeatBY;
uniform float HeatW;
uniform float Time;
uniform float Hatch;   // 2.108.1: manhwa focus lines, 0..1: ink speed lines slamming in round the event (CX, CY)

in vec2 texCoord;
out vec4 fragColor;

const vec3 PAPER = vec3(0.957, 0.937, 0.914);
const vec3 INKC  = vec3(0.035, 0.020, 0.028);

float lum(vec2 uv) { return dot(texture(DiffuseSampler, uv).rgb, vec3(0.299, 0.587, 0.114)); }

// How far the air bends here: strongest just outside the beam, fading out over a few widths, rippling upward.
vec2 shimmer(vec2 uv) {
    if (Heat <= 0.0) return vec2(0.0);
    float asp = OutSize.x / OutSize.y;
    vec2 p = vec2(uv.x * asp, uv.y), a = vec2(HeatAX * asp, HeatAY), b = vec2(HeatBX * asp, HeatBY);
    vec2 ab = b - a;
    float t = clamp(dot(p - a, ab) / max(dot(ab, ab), 1e-6), 0.0, 1.0);
    float d = length(p - (a + ab * t)) / HeatW;
    float band = smoothstep(0.6, 1.4, d) * exp(-pow(max(d - 1.0, 0.0) / 2.4, 2.0));
    if (band < 0.002) return vec2(0.0);
    vec2 q = uv * OutSize / 9.0;
    float n1 = sin(q.y * 1.7 + Time * 7.0 + sin(q.x * 1.3 + Time * 2.1) * 1.6);
    float n2 = sin(q.x * 2.1 - Time * 5.3 + sin(q.y * 0.9 - Time * 3.0) * 1.4);
    return vec2(n1, n2) * band * Heat * 0.0035;
}

float h1(float n) { return fract(sin(n * 12.9898) * 43758.5453); }

// Ink focus lines: wedge-shaped strokes radiating from the event, starting some way out and thickening toward the
// screen edge, re-drawn a dozen times a second like hand-inked panels. Where = event on screen (falls back to centre).
vec3 hatch(vec3 col, vec2 uv) {
    if (Hatch <= 0.002) return col;
    vec2 c = (CX < -1.0 || CY < -1.0) ? vec2(0.5, 0.5) : vec2(CX, CY);
    vec2 d = uv - c;
    d.x *= OutSize.x / OutSize.y;
    float r = length(d);
    float a = atan(d.y, d.x) / 6.2831853 + 0.5;
    float frame = floor(Time * 12.0);
    float n = 150.0;
    float fi = floor(a * n);
    float fr = fract(a * n);
    float s1 = h1(fi + frame * 37.0), s2 = h1(fi * 3.1 + frame * 11.0), s3 = h1(fi * 7.7 + 5.0);
    float on = step(0.32, s1);
    float start = 0.22 + 0.32 * s2 + 0.25 * (1.0 - Hatch);
    float width = (0.18 + 0.55 * s3) * smoothstep(start, start + 0.5, r);
    float line = 1.0 - smoothstep(width * 0.55, width, abs(fr - 0.5) * 2.0);
    line *= smoothstep(start, start + 0.06, r) * on;
    // a soft ink vignette under the lines so they sit in a darkened frame
    float vig = smoothstep(0.35, 0.95, r) * 0.35;
    col = mix(col, INKC, clamp(vig * Hatch, 0.0, 1.0));
    return mix(col, INKC, clamp(line * Hatch * 0.9, 0.0, 1.0));
}

void main() {
    vec3 col = texture(DiffuseSampler, texCoord + shimmer(texCoord)).rgb;
    if (Ink < 0.5) {
        float sky = smoothstep(0.4, 1.0, texCoord.y);
        vec2 d = texCoord - vec2(CX, CY);
        d.x *= OutSize.x / OutSize.y;
        float near = exp(-dot(d, d) / 0.22);
        vec2 e = texCoord - 0.5;
        float edge = smoothstep(0.25, 0.75, length(e * vec2(1.0, 1.2)));
        // cool the sky, darken the edges
        col *= mix(vec3(1.0), vec3(0.6, 0.67, 1.0), sky * Wash * 0.85);
        col *= 1.0 - 0.35 * Wash * edge;
        // warm the ground and pour light out from the strike
        vec3 tint = vec3(TintR, TintG, TintB);
        col *= mix(vec3(1.0), 0.72 + 0.46 * tint, (1.0 - sky) * Wash * 0.4);
        col += tint * Wash * 0.38 * near;
        fragColor = vec4(hatch(col, texCoord), 1.0);
        return;
    }
    float avg = 0.0;
    for (int i = 0; i < 5; i++) for (int j = 0; j < 4; j++) avg += lum(vec2((float(i) + 0.5) / 5.0, (float(j) + 0.5) / 4.0));
    avg /= 20.0;
    float l = dot(col, vec3(0.299, 0.587, 0.114));
    vec2 px = 1.5 / OutSize;
    float gx = lum(texCoord + vec2(px.x, 0.0)) - lum(texCoord - vec2(px.x, 0.0));
    float gy = lum(texCoord + vec2(0.0, px.y)) - lum(texCoord - vec2(0.0, px.y));
    float ink = max(step(l, clamp(avg * 0.7, 0.035, 0.42)), step(0.16, length(vec2(gx, gy))));
    ink = max(ink, step(0.92, l));
    vec3 a = mix(PAPER, INKC, ink);
    fragColor = vec4(Ink < 1.5 ? a : (PAPER + INKC) - a, 1.0);
}
