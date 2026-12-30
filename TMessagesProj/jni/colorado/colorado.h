#include <stdbool.h>

#ifdef NDEBUG
#define LOG_DISABLED
#endif

#ifdef __cplusplus
extern "C" {
#endif

bool check_signature();

#ifdef __cplusplus
}
#endif