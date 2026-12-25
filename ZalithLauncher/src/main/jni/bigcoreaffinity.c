//
// Created by maks on 19.06.2023.
//

#define _GNU_SOURCE // we are GNU GPLv3

#include <linux/limits.h>
#include <unistd.h>
#include <stdio.h>
#include <fcntl.h>
#include <stdlib.h>
#include <sched.h>
#include <string.h>
#include <errno.h>
#include <jni.h>

#define FREQ_MAX 256
void bigcore_format_cpu_path(char* buffer, unsigned int cpu_core) {
    snprintf(buffer, PATH_MAX, "/sys/devices/system/cpu/cpu%i/cpufreq/cpuinfo_max_freq", cpu_core);
}

void bigcore_set_affinity() {
    char path_buffer[PATH_MAX];
    char freq_buffer[FREQ_MAX];
    char* discard;
    unsigned long core_freq;
    unsigned long max_freq = 0;
    unsigned int corecnt = 0;
    unsigned int big_core_id = 0;
    while(1) {
        bigcore_format_cpu_path(path_buffer, corecnt);
        int corefreqfd = open(path_buffer, O_RDONLY);
        if(corefreqfd != -1) {
            ssize_t read_count = read(corefreqfd, freq_buffer, FREQ_MAX);
            close(corefreqfd);
            freq_buffer[read_count] = 0;
            core_freq = strtoul(freq_buffer, &discard, 10);
            if(core_freq >= max_freq) {
                max_freq = core_freq;
                big_core_id = corecnt;
            }
        }else{
            break;
        }
        corecnt++;
    }
    printf("bigcore: big CPU number is %u, frequency %lu Hz\n", big_core_id, max_freq);
    cpu_set_t bigcore_affinity_set;
    CPU_ZERO(&bigcore_affinity_set);
    CPU_SET_S(big_core_id, CPU_SETSIZE, &bigcore_affinity_set);
    int result = sched_setaffinity(0, CPU_SETSIZE, &bigcore_affinity_set);
    if(result != 0) {
        printf("bigcore: setting affinity failed: %s\n", strerror(result));
    }else{
        printf("bigcore: forced current thread onto big core\n");
    }
}

/**
 * Plag Launcher: pins ONE thread of this process (tid) to the cores of a bit mask (bit n = cpu n). Used to keep the threads that
 * build and generate chunks on the weaker cores, so the strong core stays free for the thread that draws the frames.
 * Returns 0 when it worked, or the errno.
 */
JNIEXPORT jint JNICALL Java_com_movtery_zalithlauncher_bridge_ZLBridge_setThreadCpuMask(JNIEnv* env, jclass clazz, jint tid, jlong mask) {
    cpu_set_t set;
    CPU_ZERO(&set);
    int count = 0;
    for (int i = 0; i < 63; i++) {
        if ((((unsigned long long) mask) >> i) & 1ULL) {
            CPU_SET(i, &set);
            count++;
        }
    }
    if (count == 0) return EINVAL;
    if (sched_setaffinity((pid_t) tid, sizeof(set), &set) != 0) return errno;
    return 0;
}

/** The cores that a thread of this process may run on, as a bit mask (0 when it could not be read) */
JNIEXPORT jlong JNICALL Java_com_movtery_zalithlauncher_bridge_ZLBridge_getThreadCpuMask(JNIEnv* env, jclass clazz, jint tid) {
    cpu_set_t set;
    CPU_ZERO(&set);
    if (sched_getaffinity((pid_t) tid, sizeof(set), &set) != 0) return 0;
    unsigned long long mask = 0;
    for (int i = 0; i < 63; i++) {
        if (CPU_ISSET(i, &set)) mask |= (1ULL << i);
    }
    return (jlong) mask;
}
