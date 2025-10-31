package com.example.empty.gl

/**
 * 着色器代码管理
 */
object ShaderCode {

    /**
     * 顶点着色器（通用）
     */
    const val VERTEX_SHADER = """
        attribute vec4 aPosition;
        attribute vec4 aTextureCoord;
        varying vec2 vTextureCoord;

        void main() {
            gl_Position = aPosition;
            vTextureCoord = aTextureCoord.xy;
        }
    """

    /**
     * 片段着色器 - 原图
     */
    const val FRAGMENT_SHADER_NONE = """
        #extension GL_OES_EGL_image_external : require
        precision mediump float;
        varying vec2 vTextureCoord;
        uniform samplerExternalOES sTexture;

        void main() {
            gl_FragColor = texture2D(sTexture, vTextureCoord);
        }
    """

    /**
     * 片段着色器 - 黑白滤镜
     */
    const val FRAGMENT_SHADER_GRAYSCALE = """
        #extension GL_OES_EGL_image_external : require
        precision mediump float;
        varying vec2 vTextureCoord;
        uniform samplerExternalOES sTexture;

        void main() {
            vec4 color = texture2D(sTexture, vTextureCoord);
            float gray = dot(color.rgb, vec3(0.299, 0.587, 0.114));
            gl_FragColor = vec4(gray, gray, gray, color.a);
        }
    """

    /**
     * 片段着色器 - 怀旧滤镜（Sepia）
     */
    const val FRAGMENT_SHADER_SEPIA = """
        #extension GL_OES_EGL_image_external : require
        precision mediump float;
        varying vec2 vTextureCoord;
        uniform samplerExternalOES sTexture;

        void main() {
            vec4 color = texture2D(sTexture, vTextureCoord);
            float r = color.r * 0.393 + color.g * 0.769 + color.b * 0.189;
            float g = color.r * 0.349 + color.g * 0.686 + color.b * 0.168;
            float b = color.r * 0.272 + color.g * 0.534 + color.b * 0.131;
            gl_FragColor = vec4(r, g, b, color.a);
        }
    """

    /**
     * 片段着色器 - 冷色调
     */
    const val FRAGMENT_SHADER_COOL = """
        #extension GL_OES_EGL_image_external : require
        precision mediump float;
        varying vec2 vTextureCoord;
        uniform samplerExternalOES sTexture;

        void main() {
            vec4 color = texture2D(sTexture, vTextureCoord);
            float r = color.r * 0.9;
            float g = color.g * 0.9;
            float b = min(color.b * 1.2 + 0.039, 1.0);
            gl_FragColor = vec4(r, g, b, color.a);
        }
    """

    /**
     * 片段着色器 - 暖色调
     */
    const val FRAGMENT_SHADER_WARM = """
        #extension GL_OES_EGL_image_external : require
        precision mediump float;
        varying vec2 vTextureCoord;
        uniform samplerExternalOES sTexture;

        void main() {
            vec4 color = texture2D(sTexture, vTextureCoord);
            float r = min(color.r * 1.2 + 0.039, 1.0);
            float g = min(color.g * 1.1 + 0.039, 1.0);
            float b = color.b * 0.9;
            gl_FragColor = vec4(r, g, b, color.a);
        }
    """

    /**
     * 片段着色器 - 高对比度
     */
    const val FRAGMENT_SHADER_HIGH_CONTRAST = """
        #extension GL_OES_EGL_image_external : require
        precision mediump float;
        varying vec2 vTextureCoord;
        uniform samplerExternalOES sTexture;

        void main() {
            vec4 color = texture2D(sTexture, vTextureCoord);
            float contrast = 1.5;
            float translate = ((-0.5 * contrast) + 0.5);
            float r = color.r * contrast + translate;
            float g = color.g * contrast + translate;
            float b = color.b * contrast + translate;
            gl_FragColor = vec4(r, g, b, color.a);
        }
    """

    /**
     * 片段着色器 - 复古滤镜
     */
    const val FRAGMENT_SHADER_VINTAGE = """
        #extension GL_OES_EGL_image_external : require
        precision mediump float;
        varying vec2 vTextureCoord;
        uniform samplerExternalOES sTexture;

        void main() {
            vec4 color = texture2D(sTexture, vTextureCoord);

            // 降低饱和度
            float gray = dot(color.rgb, vec3(0.299, 0.587, 0.114));
            vec3 grayColor = vec3(gray);
            vec3 saturated = mix(grayColor, color.rgb, 0.7);

            // 应用棕色调
            float r = saturated.r * 0.9 + saturated.g * 0.5 + saturated.b * 0.1;
            float g = saturated.r * 0.3 + saturated.g * 0.8 + saturated.b * 0.1;
            float b = saturated.r * 0.2 + saturated.g * 0.3 + saturated.b * 0.5;

            gl_FragColor = vec4(r, g, b, color.a);
        }
    """

    /**
     * 片段着色器 - 反色
     */
    const val FRAGMENT_SHADER_INVERT = """
        #extension GL_OES_EGL_image_external : require
        precision mediump float;
        varying vec2 vTextureCoord;
        uniform samplerExternalOES sTexture;

        void main() {
            vec4 color = texture2D(sTexture, vTextureCoord);
            gl_FragColor = vec4(1.0 - color.rgb, color.a);
        }
    """
}
