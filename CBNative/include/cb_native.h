#ifndef CB_NATIVE_H
#define CB_NATIVE_H

#ifdef __cplusplus
extern "C" {
#endif

#if defined(_WIN32)
  #if defined(CB_NATIVE_BUILD)
    #define CB_API __declspec(dllexport)
  #else
    #define CB_API __declspec(dllimport)
  #endif
#else
  #define CB_API __attribute__((visibility("default")))
#endif

/**
 * Returns the CBNative semantic version as a static UTF-8 string.
 * The caller must not free or modify the returned pointer.
 */
CB_API const char *cb_native_version(void);

/**
 * Checks the conservative CBLoader mod ID format:
 * lowercase ASCII letters, digits, '.', '_' and '-'.
 * Returns 1 when valid, otherwise 0.
 */
CB_API int cb_native_is_valid_mod_id(const char *mod_id);

#ifdef __cplusplus
}
#endif

#endif
