#version 150
uniform sampler2D DiffuseSampler;
uniform vec2 OutSize;
uniform float Power;
uniform float Shock;
uniform float Danger;
uniform float Phase;
in vec2 texCoord;
out vec4 fragColor;

float noiseAt(vec2 xy) {
    vec3 n = fract(vec3(xy.xyx) * vec3(0.1031, 0.1030, 0.0973));
    n += dot(n, n.yzx + 33.33);
    return fract((n.x + n.y) * n.z);
}

void main() {
    vec2 p = texCoord - 0.5;
    float r = length(p);
    float edge = smoothstep(0.12, 0.69, r);
    float beat = pow(0.5 + 0.5 * sin(Phase * 8.6), 4.0);
    float row = noiseAt(vec2(floor(texCoord.y * 76.0), floor(Phase * 13.0)));
    float tear = smoothstep(0.90, 0.98, row) * Danger;
    float ripple = sin(r * 26.0 - 8.0 * (1.0-Shock)) * Shock * 0.037;
    vec2 uv = texCoord + p * (ripple - 0.013 * beat * Danger);
    uv.x += tear * 0.014 * sin(Phase * 59.0);
    vec2 split = p * edge * (0.004 * Power + 0.019 * Shock + 0.011 * Danger);
    split.x += tear * 0.006;
    vec3 rgb = vec3(texture(DiffuseSampler, clamp(uv + split, 0.0, 1.0)).r,
                    texture(DiffuseSampler, clamp(uv, 0.0, 1.0)).g,
                    texture(DiffuseSampler, clamp(uv - split, 0.0, 1.0)).b);
    float luma = dot(rgb, vec3(0.2126, 0.7152, 0.0722));
    vec3 graded = mix(rgb, vec3(luma), 0.22) * vec3(0.76, 1.12, 1.04);
    graded += vec3(0.005, 0.053, 0.089) * (1.0 - luma);
    rgb = mix(rgb, graded, Power);
    rgb += edge * Power * (vec3(0.0,0.085,0.115) - rgb * 0.29);
    float grain = noiseAt(floor(texCoord * OutSize) + floor(Phase * 18.0)) - 0.5;
    rgb += grain * (0.07 * Danger + 0.16 * tear);
    rgb *= 1.0 - vec3(0.03,0.42,0.34) * Danger * (edge + beat * 0.3);
    rgb.r += Danger * edge * (0.15 + 0.18 * beat) + 0.04 * tear;
    fragColor = vec4(rgb,1.0);
}
