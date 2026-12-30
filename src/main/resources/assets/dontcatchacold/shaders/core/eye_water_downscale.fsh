#version 330

uniform sampler2D InSampler;

out vec4 fragColor;

const int SCALE = 4;

void main() {
    ivec2 origin = ivec2(gl_FragCoord.xy) * SCALE;
    ivec2 last = textureSize(InSampler, 0) - 1;
    vec3 sum = vec3(0.0);

    for (int x = 0; x < SCALE; x++) {
        for (int y = 0; y < SCALE; y++) {
            sum += texelFetch(InSampler, min(origin + ivec2(x, y), last), 0).rgb;
        }
    }

    fragColor = vec4(sum / float(SCALE * SCALE), 1.0);
}
