#version 150

// The Rift Destabilizer's bubble, as a lens. Anything seen THROUGH the bubble's skin is bent: from outside, whatever
// is inside it or beyond it; from inside, the whole world outside. Things on your own side of the skin are left alone.
// The pattern is fixed to the bubble, not to the screen, so it stays put as you look around and slides past as you
// walk. All directions are in world axes with the camera at the origin.

uniform sampler2D DiffuseSampler;
uniform sampler2D DepthSampler;

uniform float CentreX;   // the bubble's centre, relative to the camera
uniform float CentreY;
uniform float CentreZ;
uniform float BubbleR;
uniform float Strength;  // 0..1
uniform float WarpTime;  // seconds
uniform float TanX;      // tangent of half the field of view, across and up
uniform float TanY;
uniform float Near;
uniform float Far;
uniform float RightX;    // the camera's axes in the world
uniform float RightY;
uniform float RightZ;
uniform float UpX;
uniform float UpY;
uniform float UpZ;
uniform float FwdX;
uniform float FwdY;
uniform float FwdZ;

in vec2 texCoord;
out vec4 fragColor;

float hash(vec2 p) {
    return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453);
}

float noise(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), f.x), mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), f.x), f.y);
}

void main() {
    vec4 base = texture(DiffuseSampler, texCoord);
    fragColor = vec4(base.rgb, 1.0);
    if (Strength <= 0.002) return;

    vec2 ndc = texCoord * 2.0 - 1.0;
    vec3 right = vec3(RightX, RightY, RightZ), up = vec3(UpX, UpY, UpZ), fwd = vec3(FwdX, FwdY, FwdZ);
    vec3 ray = right * (ndc.x * TanX) + up * (ndc.y * TanY) + fwd;
    float rayLen = length(ray);
    vec3 dir = ray / rayLen;

    // does this line of sight cross the bubble's skin, and where?
    vec3 c = vec3(CentreX, CentreY, CentreZ);
    float b = dot(dir, c);
    float cc = dot(c, c) - BubbleR * BubbleR;
    float disc = b * b - cc;
    if (disc <= 0.0) return;
    float sq = sqrt(disc);
    bool inside = cc < 0.0;
    float skin = inside ? b + sq : b - sq;      // the first crossing along the ray
    if (skin <= 0.0) return;

    // how far away is what this pixel shows? Only what lies beyond the skin is seen through it.
    float zn = texture(DepthSampler, texCoord).r * 2.0 - 1.0;
    float sceneDist = 2.0 * Near * Far / (Far + Near - zn * (Far - Near)) * rayLen;
    float through = smoothstep(0.0, 2.5, sceneDist - skin);
    if (through <= 0.0) return;

    vec3 n = (dir * skin - c) / BubbleR;        // where on the skin, as a direction out from the centre
    float graze = 1.0 - abs(dot(dir, n));       // 0 looking square through it, 1 skimming along its edge
    float t = WarpTime;

    // a slow boil across the skin: fine ripples riding on great lazy swells
    float k = 5.0;
    vec2 boil = vec2(
            noise(n.xy * k + vec2(t * 0.21, 0.0)) + noise(n.yz * k + vec2(0.0, t * 0.17)),
            noise(n.zx * k + vec2(t * 0.19, 3.1)) + noise(n.xy * k * 1.7 - vec2(t * 0.13, 1.7))) - 1.0;
    vec2 swell = vec2(
            noise(n.xz * 1.6 + vec2(t * 0.07, 5.0)) + noise(n.yx * 1.3 + vec2(2.0, t * 0.06)),
            noise(n.zy * 1.5 + vec2(t * 0.065, 9.0)) + noise(n.xz * 1.2 - vec2(t * 0.05, 4.0))) - 1.0;
    // rings rolling over it, like a struck soap bubble
    float ringA = sin(dot(n, vec3(0.3, 0.9, 0.2)) * 18.0 - t * 1.6);
    float ringB = sin(dot(n, vec3(-0.7, 0.2, 0.6)) * 11.0 + t * 1.1);
    vec2 ring = vec2(ringA + ringB, ringA - ringB) * 0.25;

    // bends harder edge-on, and less when the bubble is far off and small on the screen
    float size = clamp(BubbleR / (skin + BubbleR * 0.25), 0.12, 1.0);
    // 2.104: kept mostly to a narrow band at the rim; looking straight through the middle barely wobbles
    float rim = smoothstep(0.55, 1.0, graze);
    float amp = Strength * through * size * (0.004 + 0.03 * rim * rim);
    // From inside, the skin fills the whole view, so bending it at full strength made the entire world swim, which is
    // sickening to stand in. In here it is only a faint shimmer on the far distance.
    if (inside) amp *= 0.12;
    vec2 off = (boil * 0.6 + swell * 1.5 + ring * 0.8) * amp;

    // from outside it is a lens: the rim drags the picture in towards the middle
    float ahead = dot(c, fwd);
    if (!inside && ahead > 0.0) {
        vec2 mid = vec2(dot(c, right) / (TanX * ahead), dot(c, up) / (TanY * ahead)) * 0.5 + 0.5;
        vec2 toMid = mid - texCoord;
        off += toMid * 0.08 * rim * rim * rim * Strength * through;
        // and the whole picture inside it turns slowly one way, then the other
        off += vec2(-toMid.y, toMid.x) * 0.03 * sin(t * 0.23 + n.y * 3.0) * rim * Strength * through;
    }

    // time slips: now and then a band round the bubble jumps sideways for a moment, and jumps back
    float band = floor(n.y * 9.0 + t * 0.05);
    float tick = floor(t * 1.5);
    if (!inside && hash(vec2(band, tick)) > 0.94) {   // never from inside: a jumping horizon is hard on the stomach
        off.x += (hash(vec2(band, tick + 7.0)) - 0.5) * 0.02 * rim * Strength * through * size;
    }

    off.x *= TanY / TanX;                        // the same bend across as up, whatever the window's shape

    // the colours don't all bend alike
    vec2 uvR = clamp(texCoord + off * 1.3, 0.001, 0.999);
    vec2 uvG = clamp(texCoord + off, 0.001, 0.999);
    vec2 uvB = clamp(texCoord + off * 0.7, 0.001, 0.999);
    vec3 col = vec3(texture(DiffuseSampler, uvR).r, texture(DiffuseSampler, uvG).g, texture(DiffuseSampler, uvB).b);

    // a violet cast, a shimmer where the rings pass, and a bright edge where the skin is seen side-on
    float mixT = 0.3 * Strength * through;
    col = mix(col, col * vec3(0.88, 0.82, 1.1) + vec3(0.025, 0.0, 0.05), mixT);
    col += vec3(0.5, 0.3, 0.9) * (0.035 * max(0.0, ringA) + 0.42 * pow(graze, 7.0)) * Strength * through * size;

    fragColor = vec4(mix(base.rgb, col, through), 1.0);
}
