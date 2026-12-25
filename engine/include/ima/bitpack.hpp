// Bit-packed binary storage primitives for IMA.
// One bit = one parameter or activation sign. Bit value 1 maps to +1, bit value 0 maps to -1.
#pragma once

#include <cstdint>
#include <cstddef>
#include <cstring>
#include <vector>
#include <string>
#include <cmath>

namespace ima {

inline int popcount64(uint64_t x) { return __builtin_popcountll(x); }

// Reads 64 bits starting at an arbitrary bit offset. The backing array must have
// at least two zero words past the last stored bit (BitBlob guarantees this).
inline uint64_t load64(const uint64_t* w, uint64_t bit) {
    uint64_t wi = bit >> 6;
    unsigned sh = static_cast<unsigned>(bit & 63u);
    if (sh == 0) return w[wi];
    return (w[wi] >> sh) | (w[wi + 1] << (64u - sh));
}

// Writes n bits (1..64) of val at an arbitrary bit offset without touching bits
// outside [bit, bit+n).
inline void store_bits(uint64_t* w, uint64_t bit, uint64_t val, unsigned n) {
    if (n == 0) return;
    if (n > 64) n = 64;
    uint64_t wi = bit >> 6;
    unsigned sh = static_cast<unsigned>(bit & 63u);
    uint64_t mask = (n == 64) ? ~0ULL : ((1ULL << n) - 1ULL);
    val &= mask;
    uint64_t lo = val << sh;
    uint64_t loMask = mask << sh;
    w[wi] = (w[wi] & ~loMask) | lo;
    if (sh + n > 64) {
        unsigned hiBits = sh + n - 64;
        uint64_t hiMask = (1ULL << hiBits) - 1ULL;
        w[wi + 1] = (w[wi + 1] & ~hiMask) | (val >> (64 - sh));
    }
}

inline bool get_bit(const uint64_t* w, uint64_t bit) {
    return ((w[bit >> 6] >> (bit & 63u)) & 1ULL) != 0;
}

inline void set_bit(uint64_t* w, uint64_t bit, bool v) {
    uint64_t m = 1ULL << (bit & 63u);
    uint64_t& word = w[bit >> 6];
    if (v) word |= m; else word &= ~m;
}

inline void flip_bit(uint64_t* w, uint64_t bit) {
    w[bit >> 6] ^= (1ULL << (bit & 63u));
}

// Binary dot product between a stored row (possibly at an unaligned bit offset)
// and a word-aligned activation sign vector. Returns sum_i w_i * x_i in [-n, n].
inline int dot_bin_row(const uint64_t* blob, uint64_t rowBit, const uint64_t* xBits, int n) {
    int same = 0;
    int j = 0;
    while (j < n) {
        int len = (n - j >= 64) ? 64 : (n - j);
        uint64_t r = load64(blob, rowBit + static_cast<uint64_t>(j));
        uint64_t x = (len == 64) ? xBits[j >> 6] : (xBits[j >> 6] & ((1ULL << len) - 1ULL));
        uint64_t mask = (len == 64) ? ~0ULL : ((1ULL << len) - 1ULL);
        same += popcount64(~(r ^ x) & mask);
        j += 64;
    }
    return 2 * same - n;
}

// Pack sign bits from a float array into a word-aligned buffer (bit=1 when v >= 0).
inline void pack_signs(const float* x, int n, uint64_t* out) {
    int words = (n + 63) / 64;
    for (int wI = 0; wI < words; ++wI) out[wI] = 0;
    for (int i = 0; i < n; ++i) {
        if (x[i] >= 0.0f) out[i >> 6] |= (1ULL << (i & 63));
    }
}

// Unpack sign bits into float +-1 values.
inline void unpack_signs(const uint64_t* bits, int n, float* out) {
    for (int i = 0; i < n; ++i) out[i] = get_bit(bits, static_cast<uint64_t>(i)) ? 1.0f : -1.0f;
}

// Contiguous bit blob. Always keeps two zero guard words past capacity so that
// unaligned 64-bit loads near the end are safe.
class BitBlob {
public:
    BitBlob() : nbits_(0) { words_.assign(2, 0); }
    explicit BitBlob(uint64_t nbits) { resize(nbits); }
    void resize(uint64_t nbits) {
        nbits_ = nbits;
        size_t need = static_cast<size_t>((nbits + 63) / 64) + 2;
        words_.assign(need, 0ULL);
    }
    uint64_t nbits() const { return nbits_; }
    size_t bytes() const { return static_cast<size_t>((nbits_ + 7) / 8); }
    uint64_t* words() { return words_.data(); }
    const uint64_t* words() const { return words_.data(); }
    size_t wordCount() const { return words_.size(); }
    const uint8_t* raw() const { return reinterpret_cast<const uint8_t*>(words_.data()); }
    uint8_t* raw() { return reinterpret_cast<uint8_t*>(words_.data()); }

    bool get(uint64_t bit) const { return get_bit(words_.data(), bit); }
    void set(uint64_t bit, bool v) { set_bit(words_.data(), bit, v); }
    uint64_t load(uint64_t bit) const { return load64(words_.data(), bit); }

private:
    uint64_t nbits_;
    std::vector<uint64_t> words_;
};

// Deterministic 64-bit mix (splitmix64). Used for hashing and reproducible RNG.
inline uint64_t splitmix64(uint64_t& s) {
    uint64_t z = (s += 0x9E3779B97F4A7C15ULL);
    z = (z ^ (z >> 30)) * 0xBF58476D1CE4E5B9ULL;
    z = (z ^ (z >> 27)) * 0x94D049BB133111EBULL;
    return z ^ (z >> 31);
}

inline uint64_t mix64(uint64_t z) {
    z += 0x9E3779B97F4A7C15ULL;
    z = (z ^ (z >> 30)) * 0xBF58476D1CE4E5B9ULL;
    z = (z ^ (z >> 27)) * 0x94D049BB133111EBULL;
    return z ^ (z >> 31);
}

} // namespace ima
