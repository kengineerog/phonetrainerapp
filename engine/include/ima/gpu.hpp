#pragma once
// GPU capability probing for Android 10 devices. IMA v1 never assumes that a
// graphics-capable GPU can run compute workloads: it probes the OpenCL and
// Vulkan loaders at runtime, attempts to build a real binary-matvec OpenCL
// kernel, and otherwise reports CPU fallback honestly.
#include <cstdint>
#include <string>
#include <vector>

namespace ima {

struct GpuProbeResult {
    bool openclLoader = false;
    bool openclDevice = false;
    bool openclKernelBuild = false;
    bool openclKernelRan = false;
    double openclMatvecMs = -1.0;
    bool openclMatvecCorrect = false;
    std::string openclDeviceName;
    std::string openclVersion;
    std::string openclBuildLog;
    int openclComputeUnits = 0;
    long openclGlobalMemMB = 0;
    bool vulkanLoader = false;
    int vulkanDevices = 0;
    std::string vulkanDeviceName;
    std::string selectedBackend = "cpu";
    std::string note;
    std::string toJson() const;
};

GpuProbeResult probeGpu();

} // namespace ima
