#pragma once
#include "../sprite.h"
/* Android display-only interpolation. No entity record is written. */
void smooth_reset(void);
void smooth_capture(const Viewport *vp);
bool smooth_view(double alpha, Viewport *out);
const Sprite *smooth_sprite(const Sprite *source, Sprite *copy);
void smooth_end(void);
unsigned smooth_serial(void);
