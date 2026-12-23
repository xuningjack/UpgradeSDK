/*-
 * Based on bspatch.c (BSDIFF40):
 * Copyright 2003-2005 Colin Percival
 * All rights reserved
 *
 * Security hardening & Android JNI adaptation:
 * Copyright (c) 2026 Jack
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted providing that the following conditions
 * are met:
 * 1. Redistributions of source code must retain the above copyright
 *    notice, this list of conditions and the following disclaimer.
 * 2. Redistributions in binary form must reproduce the above copyright
 *    notice, this list of conditions and the following disclaimer in the
 *    documentation and/or other materials provided with the distribution.
 *
 * THIS SOFTWARE IS PROVIDED BY THE AUTHOR ``AS IS'' AND ANY EXPRESS OR
 * IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED
 * WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE
 * ARE DISCLAIMED.
 */

#include <android/log.h>
#include <fcntl.h>
#include <jni.h>
#include <limits.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/stat.h>
#include <unistd.h>

#include "bzlib.h"

#define LOG_TAG "JackPatcher"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

#define MAX_SUPPORTED_APK_SIZE (1024LL * 1024LL * 1024LL) /* 1 GiB safety cap */

static int64_t offtin(const uint8_t *buf) {
    int64_t y = buf[7] & 0x7F;
    y = y * 256 + buf[6];
    y = y * 256 + buf[5];
    y = y * 256 + buf[4];
    y = y * 256 + buf[3];
    y = y * 256 + buf[2];
    y = y * 256 + buf[1];
    y = y * 256 + buf[0];

    if (buf[7] & 0x80) {
        y = -y;
    }
    return y;
}

static int read_exact(int fd, uint8_t *buf, size_t size) {
    size_t total = 0;
    while (total < size) {
        ssize_t n = read(fd, buf + total, size - total);
        if (n <= 0) {
            return -1;
        }
        total += (size_t) n;
    }
    return 0;
}

static int write_exact(int fd, const uint8_t *buf, size_t size) {
    size_t total = 0;
    while (total < size) {
        ssize_t n = write(fd, buf + total, size - total);
        if (n <= 0) {
            return -1;
        }
        total += (size_t) n;
    }
    return 0;
}

static int apply_bspatch(const char *old_path, const char *new_path, const char *patch_path) {
    FILE *f = NULL;
    FILE *cpf = NULL;
    FILE *dpf = NULL;
    FILE *epf = NULL;
    BZFILE *cpfbz2 = NULL;
    BZFILE *dpfbz2 = NULL;
    BZFILE *epfbz2 = NULL;
    int cbz2err = BZ_OK;
    int dbz2err = BZ_OK;
    int ebz2err = BZ_OK;
    int old_fd = -1;
    int new_fd = -1;
    uint8_t *old_buf = NULL;
    uint8_t *new_buf = NULL;
    int ret = -1;

    uint8_t header[32];
    uint8_t buf[8];
    int64_t oldsize = 0;
    int64_t newsize = 0;
    int64_t bzctrllen = 0;
    int64_t bzdatalen = 0;
    int64_t oldpos = 0;
    int64_t newpos = 0;
    int64_t ctrl[3];

    if (old_path == NULL || new_path == NULL || patch_path == NULL) {
        LOGE("Invalid null path argument");
        return -1;
    }

    f = fopen(patch_path, "rb");
    if (f == NULL) {
        LOGE("Failed to open patch file: %s", patch_path);
        ret = -2;
        goto cleanup;
    }

    if (fread(header, 1, sizeof(header), f) < sizeof(header)) {
        LOGE("Corrupt patch header: %s", patch_path);
        ret = -3;
        goto cleanup;
    }

    if (memcmp(header, "BSDIFF40", 8) != 0) {
        LOGE("Invalid BSDIFF40 magic");
        ret = -3;
        goto cleanup;
    }

    bzctrllen = offtin(header + 8);
    bzdatalen = offtin(header + 16);
    newsize = offtin(header + 24);
    if (bzctrllen < 0 || bzdatalen < 0 || newsize <= 0 || newsize > MAX_SUPPORTED_APK_SIZE) {
        LOGE("Invalid patch lengths: ctrl=%lld data=%lld newsize=%lld",
             (long long) bzctrllen, (long long) bzdatalen, (long long) newsize);
        ret = -3;
        goto cleanup;
    }

    fclose(f);
    f = NULL;

    cpf = fopen(patch_path, "rb");
    if (cpf == NULL || fseeko(cpf, 32, SEEK_SET) != 0) {
        LOGE("Failed to seek control block");
        ret = -4;
        goto cleanup;
    }
    cpfbz2 = BZ2_bzReadOpen(&cbz2err, cpf, 0, 0, NULL, 0);
    if (cpfbz2 == NULL) {
        LOGE("BZ2_bzReadOpen control failed: %d", cbz2err);
        ret = -4;
        goto cleanup;
    }

    dpf = fopen(patch_path, "rb");
    if (dpf == NULL || fseeko(dpf, (off_t) (32 + bzctrllen), SEEK_SET) != 0) {
        LOGE("Failed to seek diff block");
        ret = -4;
        goto cleanup;
    }
    dpfbz2 = BZ2_bzReadOpen(&dbz2err, dpf, 0, 0, NULL, 0);
    if (dpfbz2 == NULL) {
        LOGE("BZ2_bzReadOpen diff failed: %d", dbz2err);
        ret = -4;
        goto cleanup;
    }

    epf = fopen(patch_path, "rb");
    if (epf == NULL || fseeko(epf, (off_t) (32 + bzctrllen + bzdatalen), SEEK_SET) != 0) {
        LOGE("Failed to seek extra block");
        ret = -4;
        goto cleanup;
    }
    epfbz2 = BZ2_bzReadOpen(&ebz2err, epf, 0, 0, NULL, 0);
    if (epfbz2 == NULL) {
        LOGE("BZ2_bzReadOpen extra failed: %d", ebz2err);
        ret = -4;
        goto cleanup;
    }

    old_fd = open(old_path, O_RDONLY);
    if (old_fd < 0) {
        LOGE("Failed to open old APK: %s", old_path);
        ret = -5;
        goto cleanup;
    }

    struct stat old_stat;
    if (fstat(old_fd, &old_stat) != 0 || old_stat.st_size < 0 || old_stat.st_size > MAX_SUPPORTED_APK_SIZE) {
        LOGE("Invalid old APK size");
        ret = -5;
        goto cleanup;
    }
    oldsize = (int64_t) old_stat.st_size;

    old_buf = (uint8_t *) malloc((size_t) oldsize + 1);
    if (old_buf == NULL) {
        LOGE("Out of memory allocating old_buf (%lld bytes)", (long long) oldsize);
        ret = -6;
        goto cleanup;
    }
    if (oldsize > 0 && read_exact(old_fd, old_buf, (size_t) oldsize) != 0) {
        LOGE("Failed to read old APK");
        ret = -5;
        goto cleanup;
    }
    close(old_fd);
    old_fd = -1;

    new_buf = (uint8_t *) malloc((size_t) newsize + 1);
    if (new_buf == NULL) {
        LOGE("Out of memory allocating new_buf (%lld bytes)", (long long) newsize);
        ret = -6;
        goto cleanup;
    }

    while (newpos < newsize) {
        for (int i = 0; i <= 2; i++) {
            int lenread = BZ2_bzRead(&cbz2err, cpfbz2, buf, 8);
            if (lenread < 8 || (cbz2err != BZ_OK && cbz2err != BZ_STREAM_END)) {
                LOGE("Corrupt control stream (bz2err=%d)", cbz2err);
                ret = -7;
                goto cleanup;
            }
            ctrl[i] = offtin(buf);
        }

        if (ctrl[0] < 0 || ctrl[1] < 0 || ctrl[0] > newsize - newpos) {
            LOGE("Patch control block out of bounds");
            ret = -7;
            goto cleanup;
        }

        if (ctrl[0] > 0) {
            int64_t remaining = ctrl[0];
            int64_t offset = 0;
            while (remaining > 0) {
                int chunk = remaining > INT_MAX ? INT_MAX : (int) remaining;
                int lenread = BZ2_bzRead(&dbz2err, dpfbz2, new_buf + newpos + offset, chunk);
                if (lenread < chunk || (dbz2err != BZ_OK && dbz2err != BZ_STREAM_END)) {
                    LOGE("Corrupt diff stream (bz2err=%d)", dbz2err);
                    ret = -7;
                    goto cleanup;
                }
                remaining -= chunk;
                offset += chunk;
            }
        }

        for (int64_t i = 0; i < ctrl[0]; i++) {
            if (oldpos + i >= 0 && oldpos + i < oldsize) {
                new_buf[newpos + i] = (uint8_t) (new_buf[newpos + i] + old_buf[oldpos + i]);
            }
        }

        newpos += ctrl[0];
        oldpos += ctrl[0];

        if (ctrl[1] > newsize - newpos) {
            LOGE("Patch extra block out of bounds");
            ret = -7;
            goto cleanup;
        }

        if (ctrl[1] > 0) {
            int64_t remaining = ctrl[1];
            int64_t offset = 0;
            while (remaining > 0) {
                int chunk = remaining > INT_MAX ? INT_MAX : (int) remaining;
                int lenread = BZ2_bzRead(&ebz2err, epfbz2, new_buf + newpos + offset, chunk);
                if (lenread < chunk || (ebz2err != BZ_OK && ebz2err != BZ_STREAM_END)) {
                    LOGE("Corrupt extra stream (bz2err=%d)", ebz2err);
                    ret = -7;
                    goto cleanup;
                }
                remaining -= chunk;
                offset += chunk;
            }
        }

        newpos += ctrl[1];
        oldpos += ctrl[2];
    }

    new_fd = open(new_path, O_CREAT | O_TRUNC | O_WRONLY, 0644);
    if (new_fd < 0) {
        LOGE("Failed to open output APK: %s", new_path);
        ret = -8;
        goto cleanup;
    }
    if (write_exact(new_fd, new_buf, (size_t) newsize) != 0) {
        LOGE("Failed to write output APK: %s", new_path);
        ret = -8;
        goto cleanup;
    }
    if (fsync(new_fd) != 0) {
        LOGE("Failed to fsync output APK: %s", new_path);
        ret = -8;
        goto cleanup;
    }
    if (close(new_fd) != 0) {
        new_fd = -1;
        LOGE("Failed to close output APK: %s", new_path);
        ret = -8;
        goto cleanup;
    }
    new_fd = -1;
    ret = 0;

cleanup:
    if (cpfbz2 != NULL) BZ2_bzReadClose(&cbz2err, cpfbz2);
    if (dpfbz2 != NULL) BZ2_bzReadClose(&dbz2err, dpfbz2);
    if (epfbz2 != NULL) BZ2_bzReadClose(&ebz2err, epfbz2);
    if (f != NULL) fclose(f);
    if (cpf != NULL) fclose(cpf);
    if (dpf != NULL) fclose(dpf);
    if (epf != NULL) fclose(epf);
    if (old_fd >= 0) close(old_fd);
    if (new_fd >= 0) close(new_fd);
    free(new_buf);
    free(old_buf);
    return ret;
}

JNIEXPORT jint JNICALL
Java_com_jack_upgrade_utils_PatchUtils_patch(
    JNIEnv *env,
    jclass clazz,
    jstring oldApkPath,
    jstring newApkPath,
    jstring patchPath
) {
    (void) clazz;
    if (oldApkPath == NULL || newApkPath == NULL || patchPath == NULL) {
        LOGE("JNI patch received null string argument");
        return -1;
    }

    const char *old_path = (*env)->GetStringUTFChars(env, oldApkPath, NULL);
    const char *new_path = (*env)->GetStringUTFChars(env, newApkPath, NULL);
    const char *patch_path = (*env)->GetStringUTFChars(env, patchPath, NULL);

    int ret = -1;
    if (old_path != NULL && new_path != NULL && patch_path != NULL) {
        LOGI("Applying patch: old=%s new=%s patch=%s", old_path, new_path, patch_path);
        ret = apply_bspatch(old_path, new_path, patch_path);
        LOGI("apply_bspatch finished with code=%d", ret);
    } else {
        LOGE("GetStringUTFChars failed");
    }

    if (old_path != NULL) (*env)->ReleaseStringUTFChars(env, oldApkPath, old_path);
    if (new_path != NULL) (*env)->ReleaseStringUTFChars(env, newApkPath, new_path);
    if (patch_path != NULL) (*env)->ReleaseStringUTFChars(env, patchPath, patch_path);

    return (jint) ret;
}
