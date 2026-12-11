#ifndef NFSU_ANDROID_INPUT_H
#define NFSU_ANDROID_INPUT_H
#include <stdint.h>
void android_input_poll(void);
int android_input_has_controller(void);
void android_input_set_touch(uint32_t mask);
void android_race_controls_poll(void);

/* Route player-one feedback to the Android vibrator on the native stack. */
void android_device_rumble(unsigned short left, unsigned short right);

/* Types a cheat code for player one after delay_ms: buttons separated by
 * commas (U D L R A B X Y, K = Black, W = White, LT, RT, S = Start, _ = pause). Returns the count. */
int android_input_cheat(const char *sequence, int delay_ms);
/* 0 none yet, 1 typing, 2 finished, 3 cancelled with B. */
int android_input_cheat_state(void);
#endif
