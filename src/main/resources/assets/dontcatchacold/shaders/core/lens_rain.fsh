#version 330

uniform sampler2D InSampler;

layout(std140) uniform LensRain {
    vec2 ScreenSize;
    float Time;      // seconds
    float Intensity; // 0 = dry, 1 = thunderstorm
};

in vec2 texCoord;

out vec4 fragColor;

vec3 hash3(vec3 p) {
    p = fract(p * vec3(0.1031, 0.1030, 0.0973));
    p += dot(p, p.yxz + 33.33);
    return fract((p.xxy + p.yxx) * p.zyx);
}

// All layers return (slope.x, slope.y, mask). The slope has a length of 0 in the center and 1 at the rim of a drop.

vec3 drop(vec2 offset, float radius) {
    float dist = length(offset) / max(radius, 1e-4);
    return vec3(offset / max(radius, 1e-4), 1.0) * smoothstep(1.0, 0.85, dist);
}

vec3 combine(vec3 below, vec3 above) {
    return mix(below, above, above.z);
}

// Drops that hit the lens, stay for a while and dry up
vec3 restingDrops(vec2 pos, float cells, float seed, float density) {
    vec2 grid = pos * cells;
    vec2 id = floor(grid);
    vec3 cell = hash3(vec3(id, seed));

    // Every drop has its own lifetime, and comes back at another place
    float cycles = Time / mix(2.5, 7.0, cell.x) + cell.y;
    float phase = fract(cycles);
    vec3 rnd = hash3(vec3(id + 17.0, seed + floor(cycles) * 1.37));

    if (rnd.z > density) {
        return vec3(0.0);
    }

    float radius = mix(0.14, 0.38, fract(rnd.z * 57.31 + cell.z));
    radius *= smoothstep(0.0, 0.03, phase) * sqrt(1.0 - phase);
    vec2 offset = fract(grid) - mix(vec2(0.42), vec2(0.58), rnd.xy);

    // Not perfectly round
    float angle = atan(offset.y, offset.x);
    radius *= 1.0 + 0.10 * sin(angle * 2.0 + cell.z * 6.28) + 0.06 * sin(angle * 3.0 + rnd.x * 6.28);
    return drop(offset * vec2(1.0, 0.88), radius);
}

// Heavy drops that run down and leave a trail of small ones behind
vec3 runningDrops(vec2 pos, float columns, float seed, float density) {
    float column = floor(pos.x * columns);
    vec3 col = hash3(vec3(column, seed, 5.0));

    float scroll = pos.y * 1.3 + Time * mix(0.10, 0.24, col.x) + col.y * 10.0;
    float row = floor(scroll);
    vec3 rnd = hash3(vec3(column, row, seed));

    if (rnd.z > density) {
        return vec3(0.0);
    }

    float x = fract(pos.x * columns) - 0.5;
    float y = fract(scroll);

    // They stick to the glass and slip further again
    float slip = Time * mix(0.35, 0.6, col.z) + rnd.x * 6.28;
    float head = 0.30 + 0.14 * (sin(slip) + 0.35 * sin(slip * 2.7));
    float path = (rnd.y - 0.5) * 0.30 + 0.10 * sin(y * 9.0 + rnd.x * 6.28) + 0.04 * sin(y * 23.0);
    float unitsPerColumn = columns / 1.3;

    vec2 headOffset = vec2(x - path, (y - head) * unitsPerColumn);
    float size = mix(0.13, 0.21, rnd.x);
    // Pointed at the top
    headOffset.x *= 1.0 + max(headOffset.y, 0.0) * 1.6;
    headOffset.y *= headOffset.y > 0.0 ? 0.62 : 1.0;
    vec3 result = drop(headOffset, size);

    float behind = y - head;

    if (behind > 0.0) {
        float fade = smoothstep(0.55, 0.05, behind) * smoothstep(1.0, 0.9, y);
        float beadCount = 26.0;
        float beadId = floor(y * beadCount);
        vec3 bead = hash3(vec3(beadId, column * 3.1 + row, seed + 2.0));
        vec2 beadOffset = vec2(x - path - (bead.x - 0.5) * 0.10, (fract(y * beadCount) - 0.5) * unitsPerColumn / beadCount);
        vec3 beads = drop(beadOffset, mix(0.03, 0.085, bead.y) * fade) * step(0.25, bead.z);
        result = combine(beads, result);
    }

    return result;
}

float luminance(vec3 color) {
    return dot(color, vec3(0.299, 0.587, 0.114));
}

void main() {
    vec4 scene = texture(InSampler, texCoord);
    vec2 pos = vec2(texCoord.x * ScreenSize.x / ScreenSize.y, texCoord.y);
    float amount = clamp(Intensity, 0.0, 1.0);

    vec3 water = restingDrops(pos, 30.0, 1.0, amount * 0.75);
    water = combine(water, restingDrops(pos + 3.7, 17.0, 2.0, amount * 0.65));
    water = combine(water, restingDrops(pos + 9.2, 9.0, 3.0, amount * 0.50));
    water = combine(water, runningDrops(pos, 8.0, 4.0, amount * 0.85));
    water = combine(water, runningDrops(pos + 5.3, 13.0, 5.0, amount * 0.65));

    if (water.z <= 0.0) {
        fragColor = vec4(scene.rgb, 1.0);
        return;
    }

    vec2 slope = water.xy;
    float steepness = min(dot(slope, slope), 1.0);

    // A drop works like a tiny fisheye lens: it shows a wide, upside down picture of the scene
    vec2 bend = slope * (0.05 + 0.10 * steepness) * vec2(ScreenSize.y / ScreenSize.x, 1.0);
    vec2 uv = texCoord - bend;
    uv = 1.0 - abs(1.0 - abs(uv)); // mirror at the borders of the screen
    vec2 blur = 1.5 / ScreenSize;
    vec3 color = 0.25 * (
        texture(InSampler, uv + blur).rgb
        + texture(InSampler, uv - blur).rgb
        + texture(InSampler, uv + vec2(blur.x, -blur.y)).rgb
        + texture(InSampler, uv + vec2(-blur.x, blur.y)).rgb
    );

    // Reflections depend on the brightness of the scene, so that drops do not glow in the dark
    float light = luminance(color) * 0.7 + luminance(scene.rgb) * 0.5;
    color *= 1.0 - 0.55 * steepness * smoothstep(-0.5, 0.9, slope.y);
    color += light * 0.30 * steepness * smoothstep(0.1, -0.9, slope.y);
    color += light * 0.95 * smoothstep(0.30, 0.08, length(slope - vec2(-0.38, 0.42)));

    fragColor = vec4(mix(scene.rgb, color, water.z), 1.0);
}
