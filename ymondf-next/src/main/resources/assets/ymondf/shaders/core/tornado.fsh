#version 150

/**
 * 测试用「龙卷风」的体积烟幕。
 *
 * <p>代理盒只负责限定像素范围，真正的形状全部由 {@link #density} 在光线步进里算出来：
 * 因此没有面片、没有轮廓线、没有分层色带，烟是连续的一团。</p>
 *
 * <p>密度由三部分叠成：贴着漏斗表面的一层壳（内外都变淡）、贴地摊开的尘埃盘、
 * 顶部向外张开的云底。噪声在"绕轴旋转过"的坐标里采样，所以纹理会螺旋上升。</p>
 */

uniform sampler2D DepthSampler;
uniform vec2 ScreenSize;
/** 相机在**物体空间**的位置（物体空间 = 以龙卷落点为原点）。 */
uniform vec3 CameraPos;
/** 秒。 */
uniform float Time;
/** 整体淡出（1 = 完整，0 = 消失）：寿命末尾用。 */
uniform float Fade;
/** 1 = 用不透明场景深度做地形遮挡；0 = 不遮挡（光影包启用时）。 */
uniform float UseDepth;
/** 1 = 深度缓冲是反向的（近 = 1，远 = 0）。由 Java 侧按 GL_DEPTH_FUNC 自动判断。 */
uniform float DepthReversed;
/** 相机在物体空间的视线方向。 */
uniform vec3 ViewDir;
/** 近 / 远裁剪面：从 Minecraft 的 getDepthFar() 公式直接给出。 */
uniform float Near;
uniform float Far;

/** 屏幕像素 → 物体空间射线要用。 */
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;

/** 漏斗总高（格）。 */
uniform float Height;
/** 云底半径（格）。 */
uniform float Radius;
/** 每格的消光系数，由 Java 侧按尺寸换算，保证大小档位的浓淡一致。 */
uniform float Sigma;

in vec3 localPos;

out vec4 fragColor;

/** 步进次数。够用即可：噪声本身会盖掉剩余的台阶。 */
const int STEPS = 56;
/** 诊断开关：1 = 左半屏把"深度 → 距离"画成伪彩色（蓝近红远），右半屏正常。 */
const float DEBUG_VIEW = 0.0;
const vec3 COLD = vec3(0.19, 0.16, 0.30);
const vec3 HOT = vec3(0.97, 0.95, 1.00);

float hash13(vec3 p) {
    p = fract(p * 0.1031);
    p += dot(p, p.yzx + 33.33);
    return fract((p.x + p.y) * p.z);
}

/** 三维值噪声：8 个角点哈希 + 平滑插值。 */
float valueNoise(vec3 p) {
    vec3 i = floor(p);
    vec3 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float n000 = hash13(i);
    float n100 = hash13(i + vec3(1.0, 0.0, 0.0));
    float n010 = hash13(i + vec3(0.0, 1.0, 0.0));
    float n110 = hash13(i + vec3(1.0, 1.0, 0.0));
    float n001 = hash13(i + vec3(0.0, 0.0, 1.0));
    float n101 = hash13(i + vec3(1.0, 0.0, 1.0));
    float n011 = hash13(i + vec3(0.0, 1.0, 1.0));
    float n111 = hash13(i + vec3(1.0, 1.0, 1.0));
    return mix(
        mix(mix(n000, n100, f.x), mix(n010, n110, f.x), f.y),
        mix(mix(n001, n101, f.x), mix(n011, n111, f.x), f.y),
        f.z);
}

float fbm(vec3 p) {
    // 三层：低频给"大团"，中频给"翻滚"，高频只补一点边缘的碎。
    return valueNoise(p) * 0.55
         + valueNoise(p * 2.03 + 7.31) * 0.30
         + valueNoise(p * 4.11 + 3.17) * 0.15;
}

/** 漏斗半径：底部收窄、往上张开，最下段再向外翻一点。 */
float funnelRadius(float h) {
    float g = smoothstep(0.08, 1.0, h);
    return Radius * (0.16 + 0.84 * pow(g, 1.20)) + Radius * 0.18 * exp(-h * 14.0);
}

/** 旋涡坐标：把采样点绕轴转一个随高度与时间推进的角度，噪声就会螺旋上升。 */
vec3 swirl(vec3 p, float r, float h) {
    float ang = atan(p.z, p.x);
    float spin = Time * 0.55 + h * 2.60;
    float scale = 2.30 / max(Radius * 0.36, 0.55);
    return vec3(cos(ang + spin) * r, p.y * 0.50, sin(ang + spin) * r) * scale;
}

/**
 * 体积密度（含噪声）。
 *
 * @param h 归一化高度（0 = 落点，1 = 漏斗顶端）
 * @param r 到中轴的水平距离
 * @param n 噪声值（供光照复用，避免重复采样）
 */
float density(vec3 p, out float h, out float r, out float n) {
    h = p.y / Height;
    r = length(p.xz);
    n = 0.0;
    if (h < -0.06 || h > 1.18) {
        return 0.0;
    }

    float base = max(0.25, funnelRadius(clamp(h, 0.0, 1.0)));

    // 主体：贴着漏斗表面的一层壳，向内外都平滑变淡；轴心留空，避免看起来像实心圆锥。
    float shell = (r - base) / max(base * 0.62, 0.35);
    float body = exp(-shell * shell * 1.70);
    body *= 0.34 + 0.66 * smoothstep(0.0, base * 0.95, r);
    float vfade = (1.0 - smoothstep(0.80, 1.18, h)) * smoothstep(-0.04, 0.10, h);
    float d = body * vfade;

    // 贴地尘埃盘：很薄但很宽，被抽起来向中心收拢。
    // 厚度按"格"算而不是按比例算，否则小档位的尘盘会薄成一张纸。
    float groundThickness = max(0.7, Radius * 0.16);
    float groundHeight = exp(-max(0.0, h) * Height / groundThickness) * smoothstep(-0.05, 0.0, h + 0.05);
    float groundRadius = 1.0 - smoothstep(0.10 * Radius, 1.80 * Radius, r);
    d += groundHeight * groundRadius * 0.55;

    // 尘盘上方的一层低雾：让"地面扬尘"是一团而不是一张贴图。
    d += exp(-max(0.0, h) * 3.5) * (1.0 - smoothstep(0.20 * Radius, 1.70 * Radius, r)) * 0.20;

    // 贴地一圈立起来的"裙"：把柱脚和地面接起来，而不是一根棍子插在地上。
    d += exp(-max(0.0, h) * 8.0) * (1.0 - smoothstep(Radius * 0.55, Radius * 1.40, r)) * 0.45;

    // 顶部云底：h > 0.84 向外张开成喇叭，越外越淡。
    float cloudHeight = smoothstep(0.84, 1.00, h) * (1.0 - smoothstep(1.06, 1.18, h));
    float cloudRadius = 1.0 - smoothstep(Radius * 0.90, Radius * 2.75, r);
    d += cloudHeight * cloudRadius * 0.85;

    if (d <= 0.001) {
        return 0.0;
    }

    n = fbm(swirl(p, r, h));
    d *= 0.18 + 1.45 * n;
    return max(d, 0.0);
}

/**
 * 假光照：轴心附近更亮、掠射边缘更亮、贴地层被地面反光照亮、越往上越沉。
 * 不是真实散射，但足以让烟有"厚度"而不是一片均匀的紫。
 */
float lightAt(vec3 p, float h, float r, float n, vec3 rd) {
    float base = max(0.30, funnelRadius(clamp(h, 0.0, 1.0)));
    float inward = exp(-r / (base * 1.15 + 0.40));
    vec2 radialDir = r > 0.001 ? p.xz / r : vec2(0.0, 1.0);
    vec2 viewDir = normalize(rd.xz + vec2(1.0e-4, 0.0));
    float rim = pow(1.0 - abs(dot(radialDir, viewDir)), 2.0);
    float light = 0.30 + 0.52 * inward + 0.34 * rim + 0.30 * n;
    light *= 1.0 - 0.50 * smoothstep(0.50, 1.12, h);
    light += 0.30 * exp(-max(0.0, h) * 16.0);
    return clamp(light, 0.0, 1.25);
}

void main() {
    vec3 ro = CameraPos;
    // 射线直接由代理面片插值出来的世界位置给出：不依赖任何矩阵求逆，
    // 也就不会出现"Iris 下反投影结果和场景对不上、烟钉在屏幕上随视角漂"的问题。
    vec3 rd = normalize(localPos - ro);

    vec3 boxMin = vec3(-Radius * 2.9, -0.60, -Radius * 2.9);
    vec3 boxMax = vec3(Radius * 2.9, Height * 1.18, Radius * 2.9);
    vec3 invD = 1.0 / rd;
    vec3 t0 = (boxMin - ro) * invD;
    vec3 t1 = (boxMax - ro) * invD;
    vec3 tmin = min(t0, t1);
    vec3 tmax = max(t0, t1);
    float tNear = max(max(tmin.x, tmin.y), max(tmin.z, 0.0));
    float tFar = min(min(tmax.x, tmax.y), tmax.z);
    if (tFar <= tNear + 0.01) {
        discard;
    }

    // 地形遮挡：采样**主帧缓冲自己的深度纹理**（这一趟渲染到离屏，不写主缓冲，读它没有反馈问题）。
    //
    // <p>深度 → 距离用标准透视反解：先把 [0,1] 的深度还原成视线上点的距离
    // `2nf / ((n+f) - ndcZ(f-n))`，再除以当前射线与视线的余弦，得到沿这条射线的距离。
    // 不涉及任何矩阵求逆，近远面直接用 Minecraft 自己的 0.05 / renderDistance×4。</p>
    float sceneDist = 1.0e9;
    if (UseDepth > 0.5) {
        // UV 用**顶点位置经同一套矩阵投影**得到，不依赖 gl_FragCoord / 视口 / ScreenSize。
        // 这一趟画在半分辨率离屏里，只要视口与 ScreenSize 有一点不一致，gl_FragCoord 就会错位，
        // 采到的是屏幕别处的深度——表现就是"某一高度以下整段被切"。投影法没有这个前提。
        vec4 clipPos = ProjMat * ModelViewMat * vec4(localPos, 1.0);
        vec2 uv = abs(clipPos.w) > 1.0e-6
                ? (clipPos.xy / clipPos.w * 0.5 + 0.5)
                : vec2(0.5);
        // 统一成"近 = 0，远 = 1"：反向深度（近 = 1）时翻转。
        float rawDepth = texture(DepthSampler, uv).r;
        float depth = mix(rawDepth, 1.0 - rawDepth, DepthReversed);
        if (depth < 0.9999999) {
            float ndcZ = depth * 2.0 - 1.0;
            float axisDist = 2.0 * Near * Far / max((Near + Far) - ndcZ * (Far - Near), 1.0e-4);
            float cosine = max(dot(rd, ViewDir), 0.10);
            sceneDist = axisDist / cosine;
            tFar = min(tFar, sceneDist);
        }

        // 诊断：左半屏叠加"距离伪彩色"，蓝 = 近、红 = 远（每 160 格走完一整条色带）。
        if (DEBUG_VIEW > 0.5 && uv.x < 0.5) {
            float s = depth >= 0.9999999
                    ? 1.0
                    : clamp(sceneDist / 160.0, 0.0, 1.0);
            vec3 tint = mix(vec3(0.10, 0.35, 1.00), vec3(1.00, 0.15, 0.08), s);
            fragColor = vec4(tint, 0.85);
            return;
        }
    }
    if (tFar <= tNear) {
        discard;
    }
    // 步长跟着尺寸走：太小浪费，太大就会出现条带。上限压得比噪声尺度小，避免"大块色斑"。
    float dt = min((tFar - tNear) / float(STEPS), max(Radius * 0.05, 0.04)) * 1.3;
    float jitter = hash13(vec3(gl_FragCoord.xy, 0.37));
    float t = tNear + jitter * dt;

    vec3 scatter = vec3(0.0);
    float transmittance = 1.0;
    for (int i = 0; i < STEPS; i++) {
        if (t > tFar) {
            break;
        }
        vec3 p = ro + rd * t;
        float h;
        float r;
        float n;
        float d = density(p, h, r, n);
        if (d > 0.002) {
            // 相机贴脸时淡出：站在龙卷里时近处整屏糊成一片的观感最差。
            d *= smoothstep(0.8, 4.5, t);
            // 地形边界 3 格柔和过渡：硬切会在地形轮廓上留下"投影"。
            d *= clamp((sceneDist - t) / 3.0, 0.0, 1.0);
            float sigma = d * Sigma;
            float a = 1.0 - exp(-sigma * dt);
            vec3 c = mix(COLD, HOT, clamp(lightAt(p, h, r, n, rd), 0.0, 1.0));
            scatter += transmittance * a * c;
            transmittance *= 1.0 - a;
            if (transmittance < 0.02) {
                break;
            }
        }
        t += dt;
    }

    float alpha = 1.0 - transmittance;
    if (alpha < 0.002) {
        discard;
    }
    // 预乘 alpha：半分辨率那一趟直接写进透明底色的离屏，放大时才能正确过滤边缘。
    fragColor = vec4(scatter * Fade, alpha * Fade);
}
