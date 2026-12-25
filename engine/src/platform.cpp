#include "ima/platform.hpp"
#include <algorithm>
#include <chrono>
#include <cmath>
#include <cstdlib>
#include <cstring>
#include <fstream>
#include <map>
#include <set>
#include <sstream>
#if defined(__linux__)
#include <pthread.h>
#include <sched.h>
#endif

namespace ima {

std::string jsonEscape(const std::string& s) {
    std::string o;
    o.reserve(s.size() + 8);
    for (char c : s) {
        switch (c) {
            case '"': o += "\\\""; break;
            case '\\': o += "\\\\"; break;
            case '\n': o += "\\n"; break;
            case '\r': o += "\\r"; break;
            case '\t': o += "\\t"; break;
            default:
                if (static_cast<unsigned char>(c) < 0x20) {
                    char buf[8];
                    std::snprintf(buf, sizeof(buf), "\\u%04x", c);
                    o += buf;
                } else {
                    o += c;
                }
        }
    }
    return o;
}

static std::string readSmallFile(const std::string& path) {
    std::ifstream f(path);
    if (!f) return std::string();
    std::string s;
    std::getline(f, s);
    while (!s.empty() && (s.back() == '\n' || s.back() == '\r' || s.back() == ' ')) s.pop_back();
    return s;
}

static int readIntFile(const std::string& path, int def = 0) {
    std::string s = readSmallFile(path);
    if (s.empty()) return def;
    char* end = nullptr;
    long v = std::strtol(s.c_str(), &end, 10);
    if (end == s.c_str()) return def;
    return static_cast<int>(v);
}

static std::vector<int> parseCpuList(const std::string& s) {
    std::vector<int> out;
    size_t i = 0;
    while (i < s.size()) {
        size_t dash = s.find('-', i);
        size_t comma = s.find(',', i);
        size_t end = std::min(dash == std::string::npos ? s.size() : dash,
                              comma == std::string::npos ? s.size() : comma);
        int a = std::atoi(s.substr(i, end - i).c_str());
        if (dash != std::string::npos && (comma == std::string::npos || dash < comma)) {
            size_t e2 = comma == std::string::npos ? s.size() : comma;
            int b = std::atoi(s.substr(dash + 1, e2 - dash - 1).c_str());
            for (int v = a; v <= b && v <= 1024; ++v) out.push_back(v);
            i = e2 + 1;
        } else {
            out.push_back(a);
            i = (comma == std::string::npos) ? s.size() : comma + 1;
        }
    }
    return out;
}

static void buildProfiles(CpuTopology& t) {
    t.profiles.clear();
    std::vector<int> p = t.primaryWorkers;
    std::vector<int> e = t.supportCores;
    auto take = [](const std::vector<int>& v, size_t from, size_t count) {
        std::vector<int> r;
        for (size_t i = from; i < v.size() && r.size() < count; ++i) r.push_back(v[i]);
        return r;
    };
    SchedulerProfile tok;
    tok.id = "tokenizer_priority";
    tok.label = "Tokenizer priority";
    tok.tokenizerPrimary = p;
    tok.tokenizerOverflow = take(e, 0, 3);
    tok.trainingSupport = take(e, 3, e.size());
    t.profiles.push_back(tok);

    SchedulerProfile bal;
    bal.id = "balanced";
    bal.label = "Balanced";
    bal.tokenizerPrimary = p;
    bal.tokenizerOverflow = take(e, 0, 2);
    bal.trainingSupport = take(e, 2, e.size());
    t.profiles.push_back(bal);

    SchedulerProfile trn;
    trn.id = "training_priority";
    trn.label = "Training priority";
    trn.tokenizerPrimary = p;
    trn.tokenizerOverflow = take(e, 0, 1);
    trn.trainingSupport = take(e, 1, e.size());
    t.profiles.push_back(trn);
}

void applyExclusion(CpuTopology& t, int excludeCore) {
    for (auto& c : t.cores) c.excluded = false;
    t.excludedCore = -1;
    if (excludeCore >= 0) {
        for (auto& c : t.cores) {
            if (c.id == excludeCore) {
                c.excluded = true;
                t.excludedCore = excludeCore;
            }
        }
    }
    if (t.excludedCore < 0 && !t.eCores.empty()) {
        // Default: reserve the highest-numbered efficiency core for Android.
        int last = t.eCores.back();
        for (auto& c : t.cores) {
            if (c.id == last) {
                c.excluded = true;
                t.excludedCore = last;
            }
        }
    }
    t.primaryWorkers.clear();
    for (size_t i = 0; i < t.pCores.size() && i < 2; ++i) t.primaryWorkers.push_back(t.pCores[i]);
    t.supportCores.clear();
    for (int c : t.eCores) if (c != t.excludedCore) t.supportCores.push_back(c);
    buildProfiles(t);
    // Keep the profile choice valid if profiles were rebuilt.
    for (auto& p : t.profiles) {
        if (p.tokenizerPrimary.empty()) p.tokenizerPrimary = t.pCores;
    }
}

CpuTopology discoverTopology() {
    CpuTopology t;
    std::string present = readSmallFile("/sys/devices/system/cpu/present");
    std::vector<int> ids = parseCpuList(present);
    if (ids.empty()) {
        for (int i = 0; i < 64; ++i) {
            std::ifstream f("/sys/devices/system/cpu/cpu" + std::to_string(i) + "/online");
            if (f) ids.push_back(i);
        }
    }
    if (ids.empty()) {
        ids.push_back(0);
    }
    t.socModel = readSmallFile("/sys/devices/soc0/machine");
    if (t.socModel.empty()) t.socModel = readSmallFile("/proc/device-tree/model");
    if (t.socModel.empty()) t.socModel = "unknown";

    bool anyFreq = false, anyCap = false, anyCluster = false;
    for (int id : ids) {
        std::string base = "/sys/devices/system/cpu/cpu" + std::to_string(id);
        CpuCore c;
        c.id = id;
        std::string onl = readSmallFile(base + "/online");
        c.online = onl.empty() ? true : (onl != "0");
        c.maxFreqKHz = readIntFile(base + "/cpufreq/cpuinfo_max_freq");
        if (c.maxFreqKHz <= 0) c.maxFreqKHz = readIntFile(base + "/cpufreq/scaling_max_freq");
        c.curFreqKHz = readIntFile(base + "/cpufreq/scaling_cur_freq");
        c.capacity = readIntFile(base + "/cpu_capacity");
        c.cluster = readIntFile(base + "/topology/cluster_id", -1);
        c.coreId = readIntFile(base + "/topology/core_id", -1);
        if (c.maxFreqKHz > 0) anyFreq = true;
        if (c.capacity > 0) anyCap = true;
        if (c.cluster >= 0) anyCluster = true;
        t.cores.push_back(c);
        if (c.online) t.onlineCpus++;
    }
    t.possibleCpus = static_cast<int>(ids.size());

    auto splitByScore = [&](bool useCapacity, bool useClusterOnly) {
        int best = 0;
        for (const auto& c : t.cores) {
            int s = useCapacity ? c.capacity : c.maxFreqKHz;
            if (s > best) best = s;
        }
        for (auto& c : t.cores) {
            bool perf = false;
            if (useClusterOnly) {
                // Without capacity/frequency data, treat the highest cluster id as P-cores.
                int maxCluster = -1;
                for (const auto& x : t.cores) maxCluster = std::max(maxCluster, x.cluster);
                perf = (maxCluster > 0 && c.cluster == maxCluster);
            } else {
                int s = useCapacity ? c.capacity : c.maxFreqKHz;
                perf = (best > 0 && s * 4 >= best * 3);
            }
            c.performance = perf;
        }
    };
    if (anyFreq) {
        t.classification = "frequency";
        splitByScore(false, false);
    } else if (anyCap) {
        t.classification = "capacity";
        splitByScore(true, false);
    } else if (anyCluster) {
        t.classification = "cluster";
        splitByScore(false, true);
    } else {
        t.classification = "unknown";
    }

    t.pCores.clear();
    t.eCores.clear();
    for (const auto& c : t.cores) {
        if (!c.online) continue;
        if (c.performance) t.pCores.push_back(c.id);
        else t.eCores.push_back(c.id);
    }
    if (t.pCores.empty() && !t.cores.empty()) {
        // Unknown topology fallback: keep the first two online cores as primary workers.
        for (const auto& c : t.cores) {
            if (c.online && t.pCores.size() < 2) t.pCores.push_back(c.id);
            else if (c.online) t.eCores.push_back(c.id);
        }
        for (auto& c : t.cores) c.performance = std::find(t.pCores.begin(), t.pCores.end(), c.id) != t.pCores.end();
        t.classification = "fallback-first-two";
    }
    if (t.eCores.empty() && t.pCores.size() > 2) {
        // No distinct E-cores found: keep two P-cores as workers and treat the rest as support.
        std::vector<int> rest(t.pCores.begin() + 2, t.pCores.end());
        t.eCores = rest;
        t.pCores.resize(2);
        for (auto& c : t.cores) {
            if (std::find(rest.begin(), rest.end(), c.id) != rest.end()) c.performance = false;
        }
    }
    applyExclusion(t, -1);
    return t;
}

std::string CpuTopology::toJson() const {
    std::ostringstream os;
    auto arr = [&](const std::vector<int>& v) {
        os << "[";
        for (size_t i = 0; i < v.size(); ++i) { if (i) os << ","; os << v[i]; }
        os << "]";
    };
    os << "{\"soc\":\"" << jsonEscape(socModel) << "\",\"possibleCpus\":" << possibleCpus
       << ",\"onlineCpus\":" << onlineCpus << ",\"classification\":\"" << classification << "\",\"cores\":[";
    for (size_t i = 0; i < cores.size(); ++i) {
        const auto& c = cores[i];
        if (i) os << ",";
        os << "{\"id\":" << c.id << ",\"online\":" << (c.online ? "true" : "false")
           << ",\"maxFreqKHz\":" << c.maxFreqKHz << ",\"capacity\":" << c.capacity
           << ",\"cluster\":" << c.cluster << ",\"performance\":" << (c.performance ? "true" : "false")
           << ",\"excluded\":" << (c.excluded ? "true" : "false") << "}";
    }
    os << "],\"pCores\":"; arr(pCores);
    os << ",\"eCores\":"; arr(eCores);
    os << ",\"primaryWorkers\":"; arr(primaryWorkers);
    os << ",\"supportCores\":"; arr(supportCores);
    os << ",\"excludedCore\":" << excludedCore << ",\"profiles\":[";
    for (size_t i = 0; i < profiles.size(); ++i) {
        const auto& p = profiles[i];
        if (i) os << ",";
        os << "{\"id\":\"" << p.id << "\",\"label\":\"" << jsonEscape(p.label) << "\",\"tokenizerPrimary\":";
        arr(p.tokenizerPrimary);
        os << ",\"tokenizerOverflow\":"; arr(p.tokenizerOverflow);
        os << ",\"trainingSupport\":"; arr(p.trainingSupport);
        os << "}";
    }
    os << "],\"exclusiveOwnership\":false}";
    return os.str();
}

bool pinCurrentThread(const std::vector<int>& cpus) {
#if defined(__linux__)
    if (cpus.empty()) return false;
    cpu_set_t set;
    CPU_ZERO(&set);
    for (int c : cpus) {
        if (c >= 0 && c < CPU_SETSIZE) CPU_SET(c, &set);
    }
    return sched_setaffinity(0, sizeof(set), &set) == 0;
#else
    (void)cpus;
    return false;
#endif
}

Scheduler::Scheduler() {
    refresh();
}

void Scheduler::refresh() {
    int keep = profile;
    topology = discoverTopology();
    profile = std::clamp(keep, 0, std::max(0, numProfiles() - 1));
}

void Scheduler::setProfile(int p) {
    if (numProfiles() > 0) profile = std::clamp(p, 0, numProfiles() - 1);
}

std::string Scheduler::profileId() const {
    return numProfiles() > 0 ? topology.profiles[static_cast<size_t>(profile)].id : "none";
}

const SchedulerProfile& Scheduler::current() const {
    static SchedulerProfile empty;
    if (numProfiles() == 0) return empty;
    return topology.profiles[static_cast<size_t>(profile)];
}

std::string Scheduler::toJson() const {
    std::ostringstream os;
    os << "{\"activeProfile\":" << profile << ",\"activeProfileId\":\"" << profileId()
       << "\",\"topology\":" << topology.toJson() << "}";
    return os.str();
}

// ---------------------------------------------------------------------------
// Telemetry
// ---------------------------------------------------------------------------

Telemetry::Telemetry() {}

SystemTelemetry Telemetry::sample() {
    SystemTelemetry s;
    // /proc/meminfo
    {
        std::ifstream f("/proc/meminfo");
        std::string line;
        while (std::getline(f, line)) {
            long v = 0;
            if (std::sscanf(line.c_str(), "MemTotal: %ld kB", &v) == 1) s.memTotalKB = v;
            else if (std::sscanf(line.c_str(), "MemAvailable: %ld kB", &v) == 1) s.memAvailKB = v;
            else if (std::sscanf(line.c_str(), "SwapTotal: %ld kB", &v) == 1) s.swapTotalKB = v;
        }
    }
    // /proc/stat
    {
        std::ifstream f("/proc/stat");
        std::string line;
        std::vector<unsigned long long> idle, total, idleCore, totalCore;
        while (std::getline(f, line)) {
            if (line.rfind("cpu", 0) != 0) break;
            std::istringstream is(line);
            std::string name;
            is >> name;
            unsigned long long vals[10] = {0};
            int n = 0;
            while (n < 10 && (is >> vals[n])) n++;
            if (n < 4) continue;
            unsigned long long t = 0;
            for (int i = 0; i < std::min(n, 8); ++i) t += vals[i];
            unsigned long long idl = vals[3] + (n > 4 ? vals[4] : 0);
            if (name == "cpu") {
                idle.push_back(idl);
                total.push_back(t);
            } else {
                idleCore.push_back(idl);
                totalCore.push_back(t);
            }
        }
        auto deltaLoad = [](const std::vector<unsigned long long>& pi, const std::vector<unsigned long long>& pt,
                            const std::vector<unsigned long long>& ci, const std::vector<unsigned long long>& ct,
                            double& out) {
            out = -1.0;
            if (pi.size() != ci.size() || pt.size() != ct.size() || pi.empty()) return;
            unsigned long long di = 0, dt = 0;
            for (size_t i = 0; i < pi.size(); ++i) {
                if (ci[i] >= pi[i] && ct[i] >= pt[i]) {
                    di += ci[i] - pi[i];
                    dt += ct[i] - pt[i];
                }
            }
            if (dt > 0) out = std::clamp(1.0 - static_cast<double>(di) / static_cast<double>(dt), 0.0, 1.0);
        };
        if (!prevTotal_.empty()) {
            deltaLoad(prevIdle_, prevTotal_, idle, total, s.cpuLoad);
        }
        prevIdle_ = idle;
        prevTotal_ = total;
        s.perCoreLoad.assign(totalCore.size(), -1.0);
        // Per-core snapshot needs two samples; expose instantaneous busy fraction vs boot not useful,
        // so keep only aggregate delta here and let callers sample repeatedly.
        for (size_t i = 0; i < totalCore.size(); ++i) {
            s.perCoreLoad[i] = -1.0;
        }
        // Frequency snapshot of the cores.
        for (int i = 0; i < 64; ++i) {
            int f = readIntFile("/sys/devices/system/cpu/cpu" + std::to_string(i) + "/cpufreq/scaling_cur_freq");
            if (f > 0) s.perCoreFreqKHz.push_back(f);
        }
    }
    // thermal zones
    for (int z = 0; z < 32; ++z) {
        std::string base = "/sys/class/thermal/thermal_zone" + std::to_string(z);
        std::string type = readSmallFile(base + "/type");
        int raw = readIntFile(base + "/temp", -100000);
        if (type.empty() || raw == -100000) continue;
        double c = raw > 1000 ? raw / 1000.0 : raw / 10.0;
        if (c > 150.0 || c < -40.0) continue;
        std::string tl = type;
        std::transform(tl.begin(), tl.end(), tl.begin(), [](unsigned char ch) { return static_cast<char>(std::tolower(ch)); });
        if (tl.find("batt") != std::string::npos) {
            s.batteryTempC = std::max(s.batteryTempC, c);
        } else if (tl.find("cpu") != std::string::npos || tl.find("soc") != std::string::npos ||
                   tl.find("gpu") != std::string::npos || tl.find("tsens") != std::string::npos ||
                   tl.find("pm") != std::string::npos) {
            s.maxTempC = std::max(s.maxTempC, c);
        }
    }
    return s;
}

std::string SystemTelemetry::toJson() const {
    std::ostringstream os;
    os << "{\"memTotalKB\":" << memTotalKB << ",\"memAvailKB\":" << memAvailKB
       << ",\"swapTotalKB\":" << swapTotalKB << ",\"cpuLoad\":" << cpuLoad << ",\"maxTempC\":"
       << (maxTempC < -100 ? -1.0 : maxTempC) << ",\"batteryTempC\":" << (batteryTempC < -100 ? -1.0 : batteryTempC)
       << ",\"coreFreqKHz\":[";
    for (size_t i = 0; i < perCoreFreqKHz.size(); ++i) { if (i) os << ","; os << perCoreFreqKHz[i]; }
    os << "]}";
    return os.str();
}

} // namespace ima
