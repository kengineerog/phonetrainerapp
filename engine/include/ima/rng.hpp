// Small reproducible RNG (xoshiro256++ seeded with splitmix64).
#pragma once
#include <cstdint>

namespace ima {

class Rng {
public:
    explicit Rng(uint64_t seed = 0x1A11CE5EEDULL) { reseed(seed); }
    void reseed(uint64_t seed) {
        uint64_t s = seed;
        for (int i = 0; i < 4; ++i) s_[i] = splitmix64_local(s);
        // avoid all-zero state
        if ((s_[0] | s_[1] | s_[2] | s_[3]) == 0) s_[0] = 0x9E3779B97F4A7C15ULL;
    }
    uint64_t next() {
        const uint64_t result = rotl(s_[0] + s_[3], 23) + s_[0];
        const uint64_t t = s_[1] << 17;
        s_[2] ^= s_[0];
        s_[3] ^= s_[1];
        s_[1] ^= s_[2];
        s_[0] ^= s_[3];
        s_[2] ^= t;
        s_[3] = rotl(s_[3], 45);
        return result;
    }
    // Uniform float in [0,1).
    float uniform() { return static_cast<float>(next() >> 40) * (1.0f / 16777216.0f); }
    // Symmetric sign: +1 or -1.
    float sign() { return (next() & 1ULL) ? 1.0f : -1.0f; }
    uint64_t nextMask() { return next(); }

private:
    static uint64_t rotl(uint64_t x, int k) { return (x << k) | (x >> (64 - k)); }
    static uint64_t splitmix64_local(uint64_t& x) {
        uint64_t z = (x += 0x9E3779B97F4A7C15ULL);
        z = (z ^ (z >> 30)) * 0xBF58476D1CE4E5B9ULL;
        z = (z ^ (z >> 27)) * 0x94D049BB133111EBULL;
        return z ^ (z >> 31);
    }
    uint64_t s_[4];
};

} // namespace ima
