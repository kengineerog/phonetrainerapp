#include "ima/gpu.hpp"
#include "ima/bitpack.hpp"
#include "ima/platform.hpp"
#include <chrono>
#include <cstdlib>
#include <cstring>
#include <dlfcn.h>
#include <sstream>
#include <vector>

namespace ima {

namespace {

typedef int cl_int;
typedef unsigned int cl_uint;
typedef uint64_t cl_ulong;
typedef void* cl_platform_id;
typedef void* cl_device_id;
typedef void* cl_context;
typedef void* cl_command_queue;
typedef void* cl_program;
typedef void* cl_kernel;
typedef void* cl_mem;

constexpr cl_uint CL_SUCCESS = 0;
constexpr cl_uint CL_DEVICE_TYPE_GPU = 4;
constexpr cl_uint CL_DEVICE_NAME = 0x102B;
constexpr cl_uint CL_DEVICE_VERSION = 0x102F;
constexpr cl_uint CL_DEVICE_MAX_COMPUTE_UNITS = 0x1002;
constexpr cl_uint CL_DEVICE_GLOBAL_MEM_SIZE = 0x101F;
constexpr cl_uint CL_DEVICE_EXTENSIONS = 0x1030;
constexpr cl_ulong CL_MEM_READ_ONLY = 1 << 2;
constexpr cl_ulong CL_MEM_WRITE_ONLY = 1 << 1;
constexpr cl_ulong CL_MEM_COPY_HOST_PTR = 1 << 5;
constexpr cl_ulong CL_TRUE = 1;
constexpr cl_uint CL_PROGRAM_BUILD_LOG = 0x1183;

const char* kKernelSource = R"CLC(
inline int pc(unsigned int x) {
    x = x - ((x >> 1) & 0x55555555u);
    x = (x & 0x33333333u) + ((x >> 2) & 0x33333333u);
    x = (x + (x >> 4)) & 0x0F0F0F0Fu;
    return (int)((x * 0x01010101u) >> 24);
}
// Packed 1-bit matvec: out[r] = sum_bits (2 * matches - 1) over colsBits bits.
__kernel void bin_matvec(__global const uint* w, __global const uint* x, __global int* out,
                         uint colsWords, uint colsBits) {
    uint r = get_global_id(0);
    __global const uint* row = w + (ulong)r * colsWords;
    int same = 0;
    for (uint i = 0; i < colsWords; ++i) {
        unsigned int eq = ~(row[i] ^ x[i]);
        if (i + 1 == colsWords && (colsBits & 31u)) eq &= (1u << (colsBits & 31u)) - 1u;
        same += pc(eq);
    }
    out[r] = 2 * same - (int)colsBits;
}
)CLC";

struct OpenCl {
    void* lib = nullptr;
    cl_int (*GetPlatformIDs)(cl_uint, cl_platform_id*, cl_uint*) = nullptr;
    cl_int (*GetDeviceIDs)(cl_platform_id, cl_ulong, cl_uint, cl_device_id*, cl_uint*) = nullptr;
    cl_int (*GetDeviceInfo)(cl_device_id, cl_uint, size_t, void*, size_t*) = nullptr;
    cl_context (*CreateContext)(const intptr_t*, cl_uint, const cl_device_id*, void*, void*, cl_int*) = nullptr;
    cl_command_queue (*CreateCommandQueue)(cl_context, cl_device_id, cl_ulong, cl_int*) = nullptr;
    cl_program (*CreateProgramWithSource)(cl_context, cl_uint, const char**, const size_t*, cl_int*) = nullptr;
    cl_int (*BuildProgram)(cl_program, cl_uint, const cl_device_id*, const char*, void*, void*) = nullptr;
    cl_int (*GetProgramBuildInfo)(cl_program, cl_device_id, cl_uint, size_t, void*, size_t*) = nullptr;
    cl_kernel (*CreateKernel)(cl_program, const char*, cl_int*) = nullptr;
    cl_mem (*CreateBuffer)(cl_context, cl_ulong, size_t, void*, cl_int*) = nullptr;
    cl_int (*SetKernelArg)(cl_kernel, cl_uint, size_t, const void*) = nullptr;
    cl_int (*EnqueueNDRangeKernel)(cl_command_queue, cl_kernel, cl_uint, const size_t*, const size_t*, const size_t*, cl_uint, const void*, void*) = nullptr;
    cl_int (*Finish)(cl_command_queue) = nullptr;
    cl_int (*EnqueueReadBuffer)(cl_command_queue, cl_mem, cl_uint, size_t, size_t, void*, cl_uint, const void*, void*) = nullptr;
    cl_int (*ReleaseMemObject)(cl_mem) = nullptr;
    cl_int (*ReleaseKernel)(cl_kernel) = nullptr;
    cl_int (*ReleaseProgram)(cl_program) = nullptr;
    cl_int (*ReleaseCommandQueue)(cl_command_queue) = nullptr;
    cl_int (*ReleaseContext)(cl_context) = nullptr;

    bool load() {
        const char* names[] = {"libOpenCL.so", "libOpenCL.so.1", "libOpenCL-pixel.so"};
        for (const char* n : names) {
            lib = dlopen(n, RTLD_NOW | RTLD_LOCAL);
            if (lib) break;
        }
        if (!lib) return false;
#define IMA_CL(fn) fn = reinterpret_cast<decltype(fn)>(dlsym(lib, #fn)); if (!fn) return false
        IMA_CL(GetPlatformIDs);
        IMA_CL(GetDeviceIDs);
        IMA_CL(GetDeviceInfo);
        IMA_CL(CreateContext);
        IMA_CL(CreateCommandQueue);
        IMA_CL(CreateProgramWithSource);
        IMA_CL(BuildProgram);
        IMA_CL(GetProgramBuildInfo);
        IMA_CL(CreateKernel);
        IMA_CL(CreateBuffer);
        IMA_CL(SetKernelArg);
        IMA_CL(EnqueueNDRangeKernel);
        IMA_CL(Finish);
        IMA_CL(EnqueueReadBuffer);
        IMA_CL(ReleaseMemObject);
        IMA_CL(ReleaseKernel);
        IMA_CL(ReleaseProgram);
        IMA_CL(ReleaseCommandQueue);
        IMA_CL(ReleaseContext);
#undef IMA_CL
        return true;
    }
};

void probeOpenCl(GpuProbeResult& r) {
    OpenCl cl;
    if (!cl.load()) {
        r.openclLoader = false;
        return;
    }
    r.openclLoader = true;
    cl_uint nPlat = 0;
    if (cl.GetPlatformIDs(0, nullptr, &nPlat) != CL_SUCCESS || nPlat == 0) return;
    std::vector<cl_platform_id> plats(nPlat);
    if (cl.GetPlatformIDs(nPlat, plats.data(), &nPlat) != CL_SUCCESS) return;
    cl_device_id dev = nullptr;
    for (cl_uint p = 0; p < nPlat && !dev; ++p) {
        cl_uint nDev = 0;
        if (cl.GetDeviceIDs(plats[p], CL_DEVICE_TYPE_GPU, 0, nullptr, &nDev) == CL_SUCCESS && nDev > 0) {
            std::vector<cl_device_id> devs(nDev);
            if (cl.GetDeviceIDs(plats[p], CL_DEVICE_TYPE_GPU, nDev, devs.data(), &nDev) == CL_SUCCESS && nDev > 0) {
                dev = devs[0];
            }
        }
    }
    if (!dev) return;
    r.openclDevice = true;
    char name[256] = {0};
    size_t sz = 0;
    if (cl.GetDeviceInfo(dev, CL_DEVICE_NAME, sizeof(name), name, &sz) == CL_SUCCESS) r.openclDeviceName = name;
    char ver[128] = {0};
    if (cl.GetDeviceInfo(dev, CL_DEVICE_VERSION, sizeof(ver), ver, &sz) == CL_SUCCESS) r.openclVersion = ver;
    cl_uint cu = 0;
    if (cl.GetDeviceInfo(dev, CL_DEVICE_MAX_COMPUTE_UNITS, sizeof(cu), &cu, &sz) == CL_SUCCESS) r.openclComputeUnits = static_cast<int>(cu);
    cl_ulong gm = 0;
    if (cl.GetDeviceInfo(dev, CL_DEVICE_GLOBAL_MEM_SIZE, sizeof(gm), &gm, &sz) == CL_SUCCESS) r.openclGlobalMemMB = static_cast<long>(gm / (1024 * 1024));
    char ext[4096] = {0};
    bool fp16 = false;
    if (cl.GetDeviceInfo(dev, CL_DEVICE_EXTENSIONS, sizeof(ext), ext, &sz) == CL_SUCCESS) {
        fp16 = std::strstr(ext, "cl_khr_fp16") != nullptr;
    }

    cl_int err = 0;
    cl_context ctx = cl.CreateContext(nullptr, 1, &dev, nullptr, nullptr, &err);
    if (!ctx || err != CL_SUCCESS) {
        r.openclBuildLog = "clCreateContext failed";
        return;
    }
    cl_command_queue q = cl.CreateCommandQueue(ctx, dev, 0, &err);
    if (!q) {
        cl.ReleaseContext(ctx);
        return;
    }
    const char* src = kKernelSource;
    cl_program prog = cl.CreateProgramWithSource(ctx, 1, &src, nullptr, &err);
    bool built = false;
    if (prog) {
        cl_int berr = cl.BuildProgram(prog, 1, &dev, "", nullptr, nullptr);
        size_t logLen = 0;
        if (cl.GetProgramBuildInfo(prog, dev, CL_PROGRAM_BUILD_LOG, 0, nullptr, &logLen) == CL_SUCCESS && logLen > 1) {
            std::vector<char> log(logLen + 1, 0);
            cl.GetProgramBuildInfo(prog, dev, CL_PROGRAM_BUILD_LOG, logLen, log.data(), nullptr);
            r.openclBuildLog = std::string(log.data());
            if (r.openclBuildLog.size() > 600) r.openclBuildLog.resize(600);
        }
        built = (berr == CL_SUCCESS);
    }
    r.openclKernelBuild = built;
    if (built && prog) {
        // Real binary matvec benchmark: 8192 x 768 packed weights (768 KB) vs CPU reference.
        const uint32_t rows = 8192, cols = 768;
        const uint32_t colWords = cols / 32; // 24 u32 words per row
        const uint32_t colWords64 = (cols + 63) / 64;
        std::vector<uint32_t> w(rows * colWords);
        uint64_t s = 0x1234ABCDULL;
        for (auto& v : w) { s = splitmix64(s); v = static_cast<uint32_t>(s >> 32); }
        std::vector<uint64_t> x64(colWords64);
        for (auto& v : x64) { s = splitmix64(s); v = splitmix64(s); }
        std::vector<uint32_t> x32(colWords);
        for (uint32_t i = 0; i < colWords; ++i) x32[i] = static_cast<uint32_t>(x64[(i * 32) / 64] >> (((i * 32) % 64)));
        cl_kernel k = cl.CreateKernel(prog, "bin_matvec", &err);
        if (k) {
            cl_mem wb = cl.CreateBuffer(ctx, CL_MEM_READ_ONLY | CL_MEM_COPY_HOST_PTR, w.size() * sizeof(uint32_t), w.data(), &err);
            cl_mem xb = cl.CreateBuffer(ctx, CL_MEM_READ_ONLY | CL_MEM_COPY_HOST_PTR, x32.size() * sizeof(uint32_t), x32.data(), &err);
            cl_mem ob = cl.CreateBuffer(ctx, CL_MEM_WRITE_ONLY, rows * sizeof(int32_t), nullptr, &err);
            if (wb && xb && ob) {
                uint32_t cw = colWords, cb = cols;
                cl.SetKernelArg(k, 0, sizeof(cl_mem), &wb);
                cl.SetKernelArg(k, 1, sizeof(cl_mem), &xb);
                cl.SetKernelArg(k, 2, sizeof(cl_mem), &ob);
                cl.SetKernelArg(k, 3, sizeof(uint32_t), &cw);
                cl.SetKernelArg(k, 4, sizeof(uint32_t), &cb);
                size_t gsize = rows;
                auto t0 = std::chrono::steady_clock::now();
                cl_int e = cl.EnqueueNDRangeKernel(q, k, 1, nullptr, &gsize, nullptr, 0, nullptr, nullptr);
                if (e == CL_SUCCESS) e = cl.Finish(q);
                auto t1 = std::chrono::steady_clock::now();
                std::vector<int32_t> out(rows, 0);
                if (e == CL_SUCCESS) e = cl.EnqueueReadBuffer(q, ob, CL_TRUE, 0, rows * sizeof(int32_t), out.data(), 0, nullptr, nullptr);
                if (e == CL_SUCCESS) {
                    r.openclKernelRan = true;
                    r.openclMatvecMs = std::chrono::duration<double, std::milli>(t1 - t0).count();
                    // CPU reference for the first 32 rows.
                    bool ok = true;
                    for (uint32_t rr = 0; rr < 32 && ok; ++rr) {
                        int dot = 0;
                        for (uint32_t cc = 0; cc < cols; ++cc) {
                            uint32_t bit = (w[rr * colWords + cc / 32] >> (cc % 32)) & 1u;
                            uint32_t xb2 = (x32[cc / 32] >> (cc % 32)) & 1u;
                            dot += (bit == xb2) ? 1 : -1;
                        }
                        if (dot != out[rr]) ok = false;
                    }
                    r.openclMatvecCorrect = ok;
                }
            }
            if (ob) cl.ReleaseMemObject(ob);
            if (xb) cl.ReleaseMemObject(xb);
            if (wb) cl.ReleaseMemObject(wb);
            cl.ReleaseKernel(k);
        }
    }
    if (prog) cl.ReleaseProgram(prog);
    cl.ReleaseCommandQueue(q);
    cl.ReleaseContext(ctx);
    (void)fp16;
}

void probeVulkan(GpuProbeResult& r) {
    void* lib = nullptr;
    const char* names[] = {"libvulkan.so", "libvulkan.so.1"};
    for (const char* n : names) {
        lib = dlopen(n, RTLD_NOW | RTLD_LOCAL);
        if (lib) break;
    }
    if (!lib) return;
    r.vulkanLoader = true;
    typedef int32_t (*PFN_vkCreateInstance)(const void*, const void*, void**);
    typedef void (*PFN_vkDestroyInstance)(void*, const void*);
    typedef int32_t (*PFN_vkEnumeratePhysicalDevices)(void*, uint32_t*, void**);
    typedef void (*PFN_vkGetPhysicalDeviceProperties)(void*, void*);
    auto createInstance = reinterpret_cast<PFN_vkCreateInstance>(dlsym(lib, "vkCreateInstance"));
    auto destroyInstance = reinterpret_cast<PFN_vkDestroyInstance>(dlsym(lib, "vkDestroyInstance"));
    auto enumDevices = reinterpret_cast<PFN_vkEnumeratePhysicalDevices>(dlsym(lib, "vkEnumeratePhysicalDevices"));
    auto getProps = reinterpret_cast<PFN_vkGetPhysicalDeviceProperties>(dlsym(lib, "vkGetPhysicalDeviceProperties"));
    if (!createInstance || !enumDevices || !destroyInstance) return;
    struct AppInfo {
        uint32_t sType; const void* pNext; const char* appName; uint32_t appVer;
        const char* engineName; uint32_t engineVer; uint32_t apiVersion;
    };
    struct InstanceCreateInfo {
        uint32_t sType; const void* pNext; uint32_t flags; const AppInfo* pApp;
        uint32_t layerCount; const void* layers; uint32_t extCount; const void* exts;
    };
    AppInfo app{0, nullptr, "IMA", 1, "IMA", 1, (1u << 22) | (1u << 12)}; // Vulkan 1.1
    InstanceCreateInfo ci{1, nullptr, 0, &app, 0, nullptr, 0, nullptr};
    void* inst = nullptr;
    if (createInstance(&ci, nullptr, &inst) != 0 || !inst) return;
    uint32_t count = 0;
    if (enumDevices(inst, &count, nullptr) == 0 && count > 0) {
        r.vulkanDevices = static_cast<int>(count);
        std::vector<void*> devs(count, nullptr);
        if (enumDevices(inst, &count, devs.data()) == 0 && count > 0 && getProps) {
            std::vector<unsigned char> props(4096, 0);
            getProps(devs[0], props.data());
            r.vulkanDeviceName = reinterpret_cast<const char*>(props.data() + 20);
        }
    }
    destroyInstance(inst, nullptr);
}

} // namespace

GpuProbeResult probeGpu() {
    GpuProbeResult r;
    probeOpenCl(r);
    probeVulkan(r);
    if (r.openclKernelRan && r.openclMatvecCorrect) {
        r.selectedBackend = "opencl-experimental";
        r.note = "OpenCL binary matvec kernel compiled and matched the CPU reference on a synthetic benchmark. "
                 "IMA v1 still runs training/inference on the CPU backend; OpenCL is experimental.";
    } else if (r.openclLoader || r.vulkanLoader) {
        r.selectedBackend = "cpu";
        r.note = "GPU compute loaders were found but no verified binary-matvec compute path is available. "
                 "CPU fallback is active. On Android 10 (API 29) OpenCL is usually absent and Vulkan compute is not used by IMA v1.";
    } else {
        r.selectedBackend = "cpu";
        r.note = "No OpenCL or Vulkan loader is exposed to apps. CPU fallback is active.";
    }
    return r;
}

std::string GpuProbeResult::toJson() const {
    std::ostringstream os;
    os << "{\"selectedBackend\":\"" << selectedBackend << "\",\"note\":\"" << jsonEscape(note) << "\","
       << "\"opencl\":{\"loader\":" << (openclLoader ? "true" : "false")
       << ",\"device\":" << (openclDevice ? "true" : "false")
       << ",\"deviceName\":\"" << jsonEscape(openclDeviceName) << "\",\"version\":\"" << jsonEscape(openclVersion)
       << "\",\"computeUnits\":" << openclComputeUnits << ",\"globalMemMB\":" << openclGlobalMemMB
       << ",\"kernelBuild\":" << (openclKernelBuild ? "true" : "false")
       << ",\"kernelRan\":" << (openclKernelRan ? "true" : "false")
       << ",\"kernelCorrect\":" << (openclMatvecCorrect ? "true" : "false")
       << ",\"matvecMs\":" << openclMatvecMs << ",\"buildLog\":\"" << jsonEscape(openclBuildLog) << "\"},"
       << "\"vulkan\":{\"loader\":" << (vulkanLoader ? "true" : "false") << ",\"devices\":" << vulkanDevices
       << ",\"deviceName\":\"" << jsonEscape(vulkanDeviceName)
       << "\",\"computeBackend\":false}}";
    return os.str();
}

} // namespace ima
