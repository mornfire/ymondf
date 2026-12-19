#version 150

/*
 * 「龙卷风」体积烟幕的顶点着色器。
 *
 * <p>代理是一个**贴在相机前方几格、正对视线的大面片**（不是包围盒）。
 * 这样既保留"用几何体限定像素范围 + 用顶点插值求射线"的稳定做法，
 * 又不会像包围盒那样在巨构档被远裁剪面切掉整块几何。</p>
 */

in vec3 Position;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;

out vec3 localPos;

void main() {
    localPos = Position;
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
}
