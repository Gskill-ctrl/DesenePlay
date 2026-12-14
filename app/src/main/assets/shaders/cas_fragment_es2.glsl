#version 100

// Contrast Adaptive Sharpening — AMD FidelityFX CAS, non-scaling filter.
//
// One pass, five taps, same input and output size. The weight comes from how
// much headroom the local neighbourhood has before it clips, so flat fills and
// gradients pass through untouched while real edges gain contrast. A fixed
// unsharp mask cannot make that distinction and rings around ink lines.
//
// Algorithm: AMD FidelityFX CAS (MIT). This is a close implementation of its
// non-scaling path — headroom-derived amplitude, FidelityFX's peak mapping —
// not a bit-exact port of ffx_cas.h.
//
// The vertex stage is Media3's own `shaders/vertex_shader_transformation_es2.glsl`
// (merged into the APK from the media3-effect AAR), which exports
// `vTexSamplingCoord`; the uniforms come from CasShaderProgram in
// `ui/tvx/player/CasEffect.kt`.

precision highp float;

uniform sampler2D uTexSampler;
uniform vec2 uTexelSize;
// Peak weight: -0.125 for a calm pass, -0.2 for the strongest.
uniform float uPeak;
varying vec2 vTexSamplingCoord;

// Rec. 709 luma: CAS decides per-pixel strength from brightness, not per channel.
float luma(vec3 color) {
  return dot(color, vec3(0.2126, 0.7152, 0.0722));
}

void main() {
  vec2 uv = vTexSamplingCoord;
  vec2 dx = vec2(uTexelSize.x, 0.0);
  vec2 dy = vec2(0.0, uTexelSize.y);

  vec4 center = texture2D(uTexSampler, uv);
  vec3 left = texture2D(uTexSampler, uv - dx).rgb;
  vec3 right = texture2D(uTexSampler, uv + dx).rgb;
  vec3 down = texture2D(uTexSampler, uv - dy).rgb;
  vec3 up = texture2D(uTexSampler, uv + dy).rgb;

  float darkest = min(min(luma(left), luma(right)), min(luma(down), luma(up)));
  float brightest = max(max(luma(left), luma(right)), max(luma(down), luma(up)));

  // Headroom between the neighbours, per the published core: the darkest
  // neighbour bounds how far a shadow can be pushed, `1 - brightest` how far a
  // highlight can. Both terms are live for values in [0, 1]; an earlier port of
  // this wrote `2 - brightest` there, which never binds and drops the highlight
  // protection. The weight is largest where the neighbourhood is uniform and
  // shrinks towards real edges, which is what keeps CAS from ringing.
  // The sqrt is FidelityFX's: it widens the band where sharpening is gentle
  // instead of all-or-nothing.
  float amplitude = clamp(
      min(darkest, 1.0 - brightest) / max(brightest, 1e-5), 0.0, 1.0);
  amplitude = sqrt(amplitude);

  float weight = amplitude * uPeak;
  vec3 sharpened =
      (weight * (left + right + down + up) + center.rgb) / (4.0 * weight + 1.0);

  gl_FragColor = vec4(sharpened, center.a);
}
