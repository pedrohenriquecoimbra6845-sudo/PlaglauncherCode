/*
 * Plag Launcher CPU affinity MAX.
 * Adapted from Cryogenic Launcher cpu_affinity.c by RussoViller.
 * Copyright (C) 2026 RussoViller
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * PLAG_AFFINITY_GAME   = selected high-performance CPUs
 * PLAG_AFFINITY_RENDER = optional CPUs reserved for the Minecraft render thread
 *
 * The launcher thread is pinned before JVM creation so JVM threads inherit the
 * selected mask. A monitor handles newly-created JVM threads after the render
 * thread is identified by pojavInit(). Existing Android/launcher threads are
 * deliberately left untouched. All masks are intersected with the process cpuset.
 */
#define _GNU_SOURCE
#include <sched.h>
#include <pthread.h>
#include <dirent.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <unistd.h>
#include <errno.h>
#include <sys/syscall.h>

#define PLAG_MAX_PREEXISTING 1024

static cpu_set_t g_game_set, g_render_set, g_worker_set;
static int g_game_count = 0, g_render_count = 0;
static volatile pid_t g_render_tid = 0;
static pid_t g_preexisting[PLAG_MAX_PREEXISTING];
static int g_preexisting_count = 0;
static pid_t g_monitor_tid = 0;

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

static int is_preexisting(pid_t tid) {
    for (int i = 0; i < g_preexisting_count; i++) {
        if (g_preexisting[i] == tid) return 1;
    }
    return 0;
}

static void snapshot_threads(void) {
    DIR *dir = opendir("/proc/self/task");
    if (dir == NULL) return;
    struct dirent *entry;
    while ((entry = readdir(dir)) != NULL && g_preexisting_count < PLAG_MAX_PREEXISTING) {
        if (entry->d_name[0] < '0' || entry->d_name[0] > '9') continue;
        g_preexisting[g_preexisting_count++] = (pid_t) atoi(entry->d_name);
    }
    closedir(dir);
}

static void apply_monitor_pass(void) {
    DIR *dir = opendir("/proc/self/task");
    if (dir == NULL) return;
    const pid_t render = g_render_tid;
    struct dirent *entry;
    while ((entry = readdir(dir)) != NULL) {
        if (entry->d_name[0] < '0' || entry->d_name[0] > '9') continue;
        const pid_t tid = (pid_t) atoi(entry->d_name);
        if (tid == g_monitor_tid || is_preexisting(tid)) continue;

        cpu_set_t current;
        if (sched_getaffinity(tid, sizeof(current), &current) != 0) continue;
        const cpu_set_t *wanted = (tid == render) ? &g_render_set : &g_worker_set;
        if (memcmp(&current, wanted, sizeof(cpu_set_t)) != 0) {
            (void) sched_setaffinity(tid, sizeof(cpu_set_t), wanted);
        }
    }
    closedir(dir);
}

static void *monitor_main(void *unused) {
    (void) unused;
    g_monitor_tid = (pid_t) syscall(SYS_gettid);
    (void) sched_setaffinity(0, sizeof(cpu_set_t), &g_worker_set);
    for (;;) {
        if (g_render_tid != 0) apply_monitor_pass();
        sleep(2);
    }
    return NULL;
}

/* Called on the JVM-launching thread before JLI_Launch(). */
void plag_affinity_apply_launch(void) {
    g_game_count = parse_cores(getenv("PLAG_AFFINITY_GAME"), &g_game_set);
    if (g_game_count == 0) return;

    g_render_count = parse_cores(getenv("PLAG_AFFINITY_RENDER"), &g_render_set);
    g_game_count = intersect_allowed(&g_game_set);
    if (g_game_count == 0) {
        printf("[PlagCPU] No requested performance cores are allowed by Android cpuset.\n");
        return;
    }

    g_render_count = intersect_allowed(&g_render_set);
    for (int i = 0; i < CPU_SETSIZE; i++) {
        if (CPU_ISSET(i, &g_render_set) && !CPU_ISSET(i, &g_game_set)) {
            CPU_CLR(i, &g_render_set);
        }
    }
    g_render_count = 0;
    for (int i = 0; i < CPU_SETSIZE; i++) if (CPU_ISSET(i, &g_render_set)) g_render_count++;

    snapshot_threads();
    if (sched_setaffinity(0, sizeof(cpu_set_t), &g_game_set) != 0) {
        printf("[PlagCPU] Could not apply game affinity: %s\n", strerror(errno));
        g_game_count = 0;
        return;
    }
    printf("[PlagCPU] MAX active: %d performance CPU(s).\n", g_game_count);

    if (g_render_count > 0) {
        CPU_ZERO(&g_worker_set);
        int workers = 0;
        for (int i = 0; i < CPU_SETSIZE; i++) {
            if (CPU_ISSET(i, &g_game_set) && !CPU_ISSET(i, &g_render_set)) {
                CPU_SET(i, &g_worker_set);
                workers++;
            }
        }
        if (workers < 2) {
            g_render_count = 0;
            g_worker_set = g_game_set;
            return;
        }
        pthread_t monitor;
        if (pthread_create(&monitor, NULL, monitor_main, NULL) == 0) {
            pthread_detach(monitor);
        } else {
            g_render_count = 0;
        }
    }
}

/* Called from pojavInit() on the GLFW/render thread. */
void plag_affinity_mark_render_thread(void) {
    if (g_game_count == 0 || g_render_count == 0) return;
    g_render_tid = (pid_t) syscall(SYS_gettid);
    if (sched_setaffinity(0, sizeof(cpu_set_t), &g_render_set) == 0) {
        printf("[PlagCPU] Render thread assigned to reserved performance CPU(s).\n");
    } else {
        printf("[PlagCPU] Could not reserve render CPU: %s\n", strerror(errno));
    }
}
