#version 330

uniform sampler2D BlurSampler; // the scene in a lower resolution

layout(std140) uniform EyeWater {
    vec2 ScreenSize;
    float Time; // seconds
    float Blur; // 0 = clear, 1 = eyes full of water
    float Lids; // 0 = open, 1 = closed
};

in vec2 texCoord;

out vec4 fragColor;

const int SAMPLES = 32;
const float GOLDEN_ANGLE = 2.39996323;

// Drawn over the sharp scene with alpha blending
void main() {
    vec2 aspect = vec2(ScreenSize.y / ScreenSize.x, 1.0);
    vec2 pos = texCoord / aspect;

    // The water moves around in the eye, so some places are more blurry and the picture swims a little
    vec2 wave = vec2(
        sin(pos.y * 5.0 + Time * 1.9) + 0.5 * sin(pos.x * 9.0 - Time * 1.3),
        sin(pos.x * 4.0 - Time * 1.6) + 0.5 * sin(pos.y * 8.0 + Time * 2.1)
    );
    float amount = Blur * (0.85 + 0.1 * wave.x * wave.y);
    vec2 center = texCoord + wave * 0.006 * Blur * aspect;
    vec2 radius = 0.035 * amount * aspect;

    vec3 sum = vec3(0.0);
    float weights = 0.0;

    for (int i = 0; i < SAMPLES; i++) {
        float dist = sqrt((float(i) + 0.5) / float(SAMPLES));
        float angle = float(i) * GOLDEN_ANGLE;
        float weight = exp(-1.5 * dist * dist);
        sum += texture(BlurSampler, clamp(center + vec2(cos(angle), sin(angle)) * dist * radius, 0.0, 1.0)).rgb * weight;
        weights += weight;
    }

    // Curved eyelids that meet in the middle of the screen
    vec2 view = texCoord * 2.0 - 1.0;
    float gap = 1.36 * (1.0 - Lids) - 0.3 * view.x * view.x;
    float lid = smoothstep(gap - 0.06, gap, abs(view.y));

    float blurAlpha = smoothstep(0.0, 0.4, Blur);
    // Black lids above the blurred picture, combined into one layer
    float alpha = lid + blurAlpha * (1.0 - lid);
    fragColor = vec4(sum / weights * blurAlpha * (1.0 - lid) / max(alpha, 1e-4), alpha);
}
