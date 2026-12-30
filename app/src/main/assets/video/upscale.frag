precision highp float;
uniform sampler2D source;
uniform vec2 resolution;
varying vec2 uv;

float difference(vec3 a, vec3 b) {
    return dot(abs(a - b), vec3(0.2126, 0.7152, 0.0722));
}

void main() {
    vec2 pixel = uv * resolution - 0.5;
    vec2 f = fract(pixel);
    vec2 base = floor(pixel) + 0.5;
    vec3 a = texture2D(source, base / resolution).rgb;
    vec3 b = texture2D(source, (base + vec2(1.0, 0.0)) / resolution).rgb;
    vec3 c = texture2D(source, (base + vec2(0.0, 1.0)) / resolution).rgb;
    vec3 d = texture2D(source, (base + 1.0) / resolution).rgb;
    float ad = difference(a, d);
    float bc = difference(b, c);
    float direction = (bc - ad) / (ad + bc + 0.04);
    vec2 t = mix(f, smoothstep(vec2(0.0), vec2(1.0), f), 0.36);
    vec3 linearColor = mix(mix(a, b, t.x), mix(c, d, t.x), t.y);
    float alongAD = min(t.x, t.y) - t.x * t.y;
    float alongBC = max(0.0, t.x + t.y - 1.0) - t.x * t.y;
    float correction = max(direction, 0.0) * alongAD + max(-direction, 0.0) * alongBC;
    gl_FragColor = vec4(linearColor + correction * (a + d - b - c), 1.0);
}
