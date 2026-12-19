#version 150

/*
 * 「龙卷风」半分辨率体积结果的放大合成。
 *
 * <p>体积积分的片元开销是掉帧的主因，改画在半分辨率上；这里双线性放大回全分辨率。
 * 采样结果是预乘 alpha（rgb 已乘过覆盖率），原样输出即可。</p>
 */

uniform sampler2D SourceSampler;
uniform vec2 ScreenSize;

out vec4 fragColor;

void main() {
    vec2 uv = gl_FragCoord.xy / ScreenSize;
    fragColor = texture(SourceSampler, uv);
}
