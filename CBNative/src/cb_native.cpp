#include "cb_native.h"

#include <cstddef>
#include <cstring>

namespace {
constexpr char kVersion[] = "0.1.0";

bool is_allowed_character(char value) {
    return (value >= 'a' && value <= 'z') ||
           (value >= '0' && value <= '9') ||
           value == '.' || value == '_' || value == '-';
}
} // namespace

extern "C" {

const char *cb_native_version(void) {
    return kVersion;
}

int cb_native_is_valid_mod_id(const char *mod_id) {
    if (mod_id == nullptr || mod_id[0] == '\0') {
        return 0;
    }

    const std::size_t length = std::strlen(mod_id);
    if (length > 128) {
        return 0;
    }

    for (std::size_t index = 0; index < length; ++index) {
        if (!is_allowed_character(mod_id[index])) {
            return 0;
        }
    }

    return 1;
}

} // extern "C"
