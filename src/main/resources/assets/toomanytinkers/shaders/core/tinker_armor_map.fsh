#version 150

#moj_import <fog.glsl>

uniform sampler2D Sampler0;
uniform sampler2D Sampler3;
uniform vec4 ColorModulator;
uniform vec4 ArmorTint;
uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;
uniform vec2 MapSize;

in float vertexDistance;
in vec4 vertexColor;
in vec4 lightMapColor;
in vec4 overlayColor;
flat in vec4 mappingData;
in vec2 texCoord0;

out vec4 fragColor;

void main() {
    vec4 source = texture(Sampler0, texCoord0);
    if (source.a < 0.1) {
        discard;
    }

    ivec4 data = ivec4(floor(mappingData * 255.0 + 0.5));
    vec4 color;
    if (data.a >= 128) {
        color = source * mappingData;
    } else {
        float sourceGrey = max(source.r, max(source.g, source.b));
        int grey = int(floor(sourceGrey * 255.0 + 0.5));
        ivec2 palettePixel;
        if ((data.a & 64) != 0) {
            palettePixel = data.rg * 256 + ivec2(grey, data.b);
        } else {
            // Armor UVs refer to a standalone texture, not to the item atlas.
            ivec2 sourcePixel = ivec2(floor(texCoord0 * vec2(textureSize(Sampler0, 0))));
            int unit = data.r * (int(MapSize.y) / 256) + data.g;
            if ((data.a & 16) == 0) {
                // 32x palettes occupy four 16x tiles, in column-major order.
                ivec2 quadrant = (sourcePixel / 16) % 2;
                unit += quadrant.x * 2 + quadrant.y;
            }
            int unitsHigh = int(MapSize.y) / 256;
            ivec2 paletteUnit = ivec2(unit / unitsHigh, unit % unitsHigh);
            palettePixel = paletteUnit * 256 + ivec2(grey / 16, grey % 16) * 16 + sourcePixel % 16;
        }
        color = texelFetch(Sampler3, palettePixel, 0);
        // Match GreyToColorMapping.scaleColor: preserve non-grey source tint.
        // For black source pixels all channels equal grey=0, so no division is needed.
        if (grey > 0) {
            color.rgb *= source.rgb / sourceGrey;
        }
        color.a *= source.a;
    }

    color *= vertexColor * ColorModulator * ArmorTint;
    color.rgb = mix(overlayColor.rgb, color.rgb, overlayColor.a);
    color *= lightMapColor;
    if (color.a < 0.1) {
        discard;
    }
    fragColor = linear_fog(color, vertexDistance, FogStart, FogEnd, FogColor);
}
