#pragma once
// CPU topology discovery, IMA scheduler profiles, thread affinity and system
// telemetry. All values are read from the device at runtime; nothing about the
// Snapdragon 675 is hard-coded.
#include <string>
#include <vector>

namespace ima {

struct CpuCore {
    int id = 0;
    bool online = true;
    int maxFreqKHz = 0;
    int curFreqKHz = 0;
    int capacity = 0;
    int cluster = -1;
    int coreId = -1;
    bool performance = false; // classified P-core
    bool excluded = false;    // reserved for Android / other work
};

struct SchedulerProfile {
    std::string id;
    std::string label;
    std::vector<int> tokenizerPrimary; // Gigatoken workers
    std::vector<int> tokenizerOverflow;
    std::vector<int> trainingSupport;
};

struct CpuTopology {
    int possibleCpus = 0;
    int onlineCpus = 0;
    std::string socModel;
    std::string classification; // "frequency", "capacity", "cluster", "unknown"
    std::vector<CpuCore> cores;
    std::vector<int> pCores;
    std::vector<int> eCores;
    std::vector<int> primaryWorkers; // up to 2 P-cores
    std::vector<int> supportCores;   // E-cores excluding the excluded one
    int excludedCore = -1;
    std::vector<SchedulerProfile> profiles;
    std::string toJson() const;
};

CpuTopology discoverTopology();
// Re-classify after the app selects which E-core to exclude (-1 = automatic).
void applyExclusion(CpuTopology& t, int excludeCore);

// Pins the calling thread to the given Linux CPU ids. Returns false when the
// platform refuses the affinity mask.
bool pinCurrentThread(const std::vector<int>& cpus);

// "Tokenizer priority" (0), "Balanced" (1), "Training priority" (2).
struct Scheduler {
    CpuTopology topology;
    int profile = 1;
    Scheduler();
    void refresh();
    void setProfile(int p);
    int numProfiles() const { return static_cast<int>(topology.profiles.size()); }
    std::string profileId() const;
    const SchedulerProfile& current() const;
    std::string toJson() const;
};

// Telemetry (values that the kernel does not expose are reported as unavailable).
struct SystemTelemetry {
    long memTotalKB = 0;
    long memAvailKB = 0;
    long swapTotalKB = 0;
    double cpuLoad = -1.0; // 0..1, delta since previous sample across all cores, -1 = unknown
    std::vector<double> perCoreLoad;
    std::vector<int> perCoreFreqKHz;
    double maxTempC = -1000.0;
    double batteryTempC = -1000.0;
    std::string toJson() const;
};

class Telemetry {
public:
    Telemetry();
    SystemTelemetry sample();

private:
    std::vector<unsigned long long> prevIdle_, prevTotal_;
    long lastTotalTicks_ = 0;
};

std::string jsonEscape(const std::string& s);

} // namespace ima
