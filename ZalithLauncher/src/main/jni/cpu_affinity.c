/*
 * Plag Launcher CPU affinity for the Minecraft render thread.
 * Adapted from Cryogenic Launcher by RussoViller.
 * Copyright (C) 2026 RussoViller
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * Only the GLFW/Minecraft render thread receives the high-performance CPU mask.
 * The JVM launcher thread and all worker/GC/compiler threads keep Android's
 * original cpuset so the scheduler can distribute work across all available CPUs.
 */
#define _GNU_SOURCE
#include <sched.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <unistd.h>
#include <errno.h>
#include <sys/syscall.h>

static int parse_cores(const char *list, cpu_set_t *set) {
    CPU_ZERO(set);
    if (list == NULL || *list == '\0') return 0;
    int count = 0;
    const char *p = list;
    while (*p) {
        char *end = NULL;
        long core = strtol(p, &end, 10);
        if (end == p) break;
        if (core >= 0 && core < CPU_SETSIZE && !CPU_ISSET((int) core, set)) {
            CPU_SET((int) core, set);
            count++;
        }
        p = (*end == ',') ? end + 1 : end;
    }
    return count;
}

static int intersect_allowed(cpu_set_t *candidate) {
    cpu_set_t allowed;
    if (sched_getaffinity(0, sizeof(allowed), &allowed) != 0) return 0;
    int count = 0;
    for (int i = 0; i < CPU_SETSIZE; i++) {
        if (CPU_ISSET(i, candidate) && !CPU_ISSET(i, &allowed)) CPU_CLR(i, candidate);
        if (CPU_ISSET(i, candidate)) count++;
    }
    return count;
}

/* Called from pojavInit() on the actual GLFW/render thread. */
void plag_affinity_mark_render_thread(void) {
    cpu_set_t render_set;
    int requested = parse_cores(getenv("PLAG_AFFINITY_RENDER"), &render_set);
    if (requested == 0) return;

    int allowed = intersect_allowed(&render_set);
    if (allowed == 0) {
        printf("[PlagCPU] Render affinity unavailable in Android cpuset; default scheduler retained.\n");
        return;
    }

    if (sched_setaffinity(0, sizeof(render_set), &render_set) == 0) {
        printf("[PlagCPU] Render thread assigned to %d high-performance CPU(s); JVM workers remain unrestricted.\n", allowed);
    } else {
        printf("[PlagCPU] Could not set render affinity: %s; default scheduler retained.\n", strerror(errno));
    }
}
