#ifdef GL_ES
precision mediump float;
#endif

varying vec4 v_color;
varying vec2 v_texCoords;

uniform sampler2D u_texture;     // room terrain FBO
uniform vec2 u_screenSize;       // physical screen pixels
uniform vec4 u_gameRect;         // x, y, width, height in physical screen pixels
uniform float u_roomHeightFrac;  // room height / full game viewport height
uniform float u_intensity;

void main() {
    vec2 screen = gl_FragCoord.xy;
    float gameLeft = u_gameRect.x;
    float gameRight = u_gameRect.x + u_gameRect.z;
    float gameBottom = u_gameRect.y;

    float dist;
    float barWidth;
    float edgeX;
    float dir;
    if (screen.x < gameLeft) {
        dist = gameLeft - screen.x;
        barWidth = gameLeft;
        edgeX = 0.0;
        dir = 1.0;
    } else if (screen.x > gameRight) {
        dist = screen.x - gameRight;
        barWidth = u_screenSize.x - gameRight;
        edgeX = 1.0;
        dir = -1.0;
    } else {
        discard;
    }
    if (dist < 0.0 || barWidth <= 1.0) discard;

    float edgeFade = pow(clamp(1.0 - dist / barWidth, 0.0, 1.0), 1.45);

    // Room FBO covers the bottom 144px of the 168px game viewport. Above it
    // (HUD row on the sides) and below it (safe-area or very bottom), mirror
    // the sample Y around the nearest edge so the aura reflects the room
    // instead of smearing the clamped edge row.
    float scaledRoomH = u_gameRect.w * u_roomHeightFrac;
    float roomY = (screen.y - gameBottom) / scaledRoomH;
    float verticalFade = smoothstep(-0.16, 0.04, roomY) * (1.0 - smoothstep(1.10, 1.36, roomY));
    if (roomY > 1.0)      roomY = 2.0 - roomY;   // mirror over top edge
    else if (roomY < 0.0) roomY = -roomY;        // mirror over bottom edge
    roomY = clamp(roomY, 0.0, 1.0);

    float mirrorPx = dist / u_gameRect.z;
    float baseX = edgeX + dir * mirrorPx;

    float sampleY = roomY;
    float blur = mix(0.008, 0.090, clamp(dist / barWidth, 0.0, 1.0));
    vec4 color = vec4(0.0);
    color += texture2D(u_texture, vec2(clamp(baseX - blur * 2.8, 0.0, 1.0), sampleY)) * 0.07;
    color += texture2D(u_texture, vec2(clamp(baseX - blur * 1.7, 0.0, 1.0), sampleY)) * 0.12;
    color += texture2D(u_texture, vec2(clamp(baseX - blur * 0.8, 0.0, 1.0), sampleY)) * 0.18;
    color += texture2D(u_texture, vec2(clamp(baseX,              0.0, 1.0), sampleY)) * 0.26;
    color += texture2D(u_texture, vec2(clamp(baseX + blur * 0.8, 0.0, 1.0), sampleY)) * 0.18;
    color += texture2D(u_texture, vec2(clamp(baseX + blur * 1.7, 0.0, 1.0), sampleY)) * 0.12;
    color += texture2D(u_texture, vec2(clamp(baseX + blur * 2.8, 0.0, 1.0), sampleY)) * 0.07;

    float alpha = edgeFade * verticalFade * u_intensity;
    gl_FragColor = vec4(color.rgb, alpha) * v_color;
}
