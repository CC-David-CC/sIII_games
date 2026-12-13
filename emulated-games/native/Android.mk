# SPDX-License-Identifier: GPL-2.0-only
LOCAL_PATH := $(call my-dir)
ROOT_DIR := $(LOCAL_PATH)/../build/core
CORE_DIR := $(ROOT_DIR)/libgambatte/src
HAVE_NETWORK := 0
include $(ROOT_DIR)/Makefile.common

include $(CLEAR_VARS)
LOCAL_MODULE := cartridge
LOCAL_SRC_FILES := front.cpp $(SOURCES_CXX) $(SOURCES_C)
LOCAL_CFLAGS := $(INCFLAGS) -DINLINE=inline -DHAVE_STDINT_H -DHAVE_INTTYPES_H \
  -D__LIBRETRO__ -DVIDEO_RGB565 -DCC_RESAMPLER_NO_HIGHPASS -DHAVE_NO_LANGEXTRA \
  -fvisibility=hidden -O3
LOCAL_CPPFLAGS := -Wno-c++11-narrowing -fvisibility-inlines-hidden
LOCAL_LDFLAGS := -Wl,-z,max-page-size=16384
include $(BUILD_SHARED_LIBRARY)
