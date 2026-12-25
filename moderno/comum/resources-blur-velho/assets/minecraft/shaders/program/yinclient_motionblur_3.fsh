#version 150

uniform sampler2D DiffuseSampler;
uniform sampler2D PrevSampler;

in vec2 texCoord;

out vec4 fragColor;

void main() {
    vec4 now = texture(DiffuseSampler, texCoord);
    vec4 before = texture(PrevSampler, texCoord);
    fragColor = vec4(max(before.rgb * 0.85, now.rgb), 1.0);
}
