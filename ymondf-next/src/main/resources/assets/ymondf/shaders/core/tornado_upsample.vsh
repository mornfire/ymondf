#version 150

/*
 * 「龙卷风」半分辨率体积结果的放大合成。
 *
 * <p>顶点已经是 NDC 坐标（Java 侧画一个覆盖全屏的三角对），直接透传，不需要任何矩阵。
 * 输出保留预乘 alpha，混合用 {@code ONE, ONE_MINUS_SRC_ALPHA}。</p>
 */

in vec3 Position;

void main() {
    gl_Position = vec4(Position, 1.0);
}
