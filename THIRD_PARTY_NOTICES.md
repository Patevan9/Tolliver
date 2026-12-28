# Third-Party Notices

Open source libraries and models bundled with Tolliver.
Also surfaced in-app under Settings → Extras & Support → Licenses.

---

## llama.cpp
- Source: https://github.com/ggerganov/llama.cpp
- License: MIT License
- Copyright (c) 2023 Georgi Gerganov
- Used for: on-device inference of the offline brain via the native LlamaEngine JNI bridge.
- Bundled as: libllama.so, libggml.so, libggml-base.so, libggml-cpu-android_armv8.2_2.so, libllama-common.so

## Qwen2.5 1.5B Instruct (GGUF)
- Source: https://github.com/QwenLM/Qwen2.5
- License: Apache 2.0
- Copyright (c) Alibaba Cloud, Qwen Team
- Used for: Tolliver's offline brain. Delivered by download on first run (not bundled).

## AuraFace v1
- File: app/src/main/assets/auraface_v1_int8.tflite
- Source: https://huggingface.co/fal/AuraFace-v1 (`glintr100.onnx`, SHA-256 a7933ea5330113b01c9b60351d8f4c33003f145d8470ac5f0e52ee2effe25c60)
- License: Apache 2.0, full text in app/src/main/assets/licenses/AuraFace-LICENSE.txt
- Changes: converted to TensorFlow Lite, weights shrunk to 8 bits.
- Used for: on-device face recognition of people the owner introduces.

## TensorFlow Lite
- Source: https://www.tensorflow.org/lite
- License: Apache 2.0
- Copyright (c) Google LLC
- Used for: running AuraFace on-device.

## ML Kit — Face Detection & Image Labeling
- Source: https://developers.google.com/ml-kit
- License: Google APIs Terms of Service
- Used for: detecting face bounding boxes (for embedding) and labeling objects Tolliver can see.

## CameraX
- Source: https://developer.android.com/jetpack/camerax
- License: Apache 2.0
- Copyright (c) Google LLC
- Used for: camera preview and frame capture.

## OkHttp
- Source: https://github.com/square/okhttp
- License: Apache 2.0
- Copyright (c) Square, Inc.
- Used for: Gemini API HTTP requests.

## Room
- Source: https://developer.android.com/jetpack/room
- License: Apache 2.0
- Copyright (c) Google LLC
- Used for: all on-device databases (memory, people, journal, conversation history).

## NWS Weather API (weather.gov)
- Source: https://www.weather.gov/documentation/services-web-api
- License: Public Domain — U.S. Government
- Used for: current conditions, forecasts, and precipitation data. Free for commercial use.
