#include <string_view>
#include <dirent.h>
#include <unistd.h>
#include <openssl/sha.h>
#include <signal.h>
#include <limits.h>
#include <cstdlib>

#include "colorado.h"
#include "logging.h"
#include "obfs-string.h"
#include "utils.h"

static bool matches_signer(const std::string &certificate) {
    if (certificate.empty()) return false;
    unsigned char digest[SHA256_DIGEST_LENGTH];
    SHA256(reinterpret_cast<const unsigned char *>(certificate.data()), certificate.size(), digest);
    constexpr char hex[] = "0123456789abcdef";
    constexpr std::string_view expected = NEBULA_SIGNER;
    static_assert(expected.size() == 2 * sizeof(digest));
    for (size_t i = 0; i < sizeof(digest); ++i) {
        if (expected[2 * i] != hex[digest[i] >> 4] ||
            expected[2 * i + 1] != hex[digest[i] & 15]) return false;
    }
    return true;
}

void kill_self() {
    kill(getpid(), SIGKILL);
}

bool check_signature() {
    DIR *dir = opendir("/proc/self/fd"_iobfs.c_str());
    if (!dir) return false;
    int dir_fd = dirfd(dir);
    struct dirent *ent;
    char buf[PATH_MAX];
    bool checked = false;
    while ((ent = readdir(dir)) != nullptr) {
        if (ent->d_name[0] == '.') continue;

        ssize_t len = readlinkat(dir_fd, ent->d_name, buf, PATH_MAX);
        if (len <= 0) {
            continue;
        }

        std::string_view real_path(buf, len);
        if (!starts_with(real_path, "/data/app/"_iobfs.c_str()) ||
            !ends_with(real_path, ".apk"_iobfs.c_str()) ||
            !contains(real_path, "/" NEBULA_PACKAGE "-")) {
            continue;
        }

        checked = matches_signer(read_certificate(atoi(ent->d_name)));
        if (!checked) break;
    }
    closedir(dir);
    if (!checked) {
        kill_self();
    }
    return checked;
}
