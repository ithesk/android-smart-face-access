#!/bin/bash
# Downloads the third-party model weights and native libraries that are not committed to this repository,
# from pinned upstream revisions, and checks every file against its SHA-256 before putting it in place.
# Run once after cloning:  ./scripts/fetch-models.sh
set -euo pipefail
cd "$(dirname "$0")/.."

ZOO=48b10fa505aeb51fbd127fc60a5c660040e823b7          # opencv/opencv_zoo (Apache-2.0 / MIT per model)
MV=83329c97ba1153e2bbdd374dee1b5d33a7367dc7           # minivision-ai/Silent-Face-Anti-Spoofing-APK (Apache-2.0)
ZOO_URL="https://media.githubusercontent.com/media/opencv/opencv_zoo/$ZOO/models"
MV_URL="https://raw.githubusercontent.com/minivision-ai/Silent-Face-Anti-Spoofing-APK/$MV/engine/src/main"
MP_URL="https://storage.googleapis.com/mediapipe-models/face_landmarker/face_landmarker/float16/1"
CACHE=.models-cache; mkdir -p "$CACHE"

# name | url | sha256
FILES="
yunet.onnx|$ZOO_URL/face_detection_yunet/face_detection_yunet_2023mar.onnx|8f2383e4dd3cfbb4553ea8718107fc0423210dc964f9f4280604804ed2552fa4
sface.onnx|$ZOO_URL/face_recognition_sface/face_recognition_sface_2021dec.onnx|0ba9fbfa01b5270c96627c4ef784da859931e02f04419c829e83484087c34e79
face_landmarker.task|$MP_URL/face_landmarker.task|64184e229b263107bc2b804c6625db1341ff2bb731874b0bcc2fe6544e0bc9ff
detection.bin|$MV_URL/assets/detection/detection.bin|69204f5735b6c39bee7973074687a5c5d3c57f3138e42207cc925fbdc98d5557
detection.param|$MV_URL/assets/detection/detection.param|-
config.json|$MV_URL/assets/live/config.json|-
model_1.bin|$MV_URL/assets/live/model_1.bin|-
model_1.param|$MV_URL/assets/live/model_1.param|-
model_2.bin|$MV_URL/assets/live/model_2.bin|-
model_2.param|$MV_URL/assets/live/model_2.param|-
libncnn.a|$MV_URL/jniLibs/arm64-v8a/libncnn.a|0a764e606d35b2de2684559eba28908c499bded3dc73357a57c595d4eb9e1e4b
libopencv_core.so|$MV_URL/jniLibs/arm64-v8a/libopencv_core.so|-
libopencv_imgproc.so|$MV_URL/jniLibs/arm64-v8a/libopencv_imgproc.so|-
libopencv_imgcodecs.so|$MV_URL/jniLibs/arm64-v8a/libopencv_imgcodecs.so|-
"
# Files marked "-" come from the same pinned commit as a verified file; their hashes are listed in scripts/models.sha256.

sum(){ shasum -a 256 "$1" | cut -d' ' -f1; }
while IFS='|' read -r name url sha; do
  [[ -z "$name" ]] && continue
  f="$CACHE/$name"
  if [[ ! -s "$f" ]]; then echo "descargando $name"; curl -fsSL --retry 3 -o "$f.part" "$url"; mv "$f.part" "$f"; fi
  want="$sha"; [[ "$want" == "-" ]] && want=$(awk -v n="$name" '$2==n{print $1}' scripts/models.sha256)
  got=$(sum "$f"); if [[ "$got" != "$want" ]]; then echo "HASH INCORRECTO: $name ($got)"; rm -f "$f"; exit 1; fi
done <<< "$FILES"

put(){ mkdir -p "$(dirname "$2")"; cp "$CACHE/$1" "$2"; }
for p in phase2 phase4 phase5; do put yunet.onnx $p/src/main/assets/yunet.onnx; done
for p in phase4 phase5; do put sface.onnx $p/src/main/assets/sface.onnx; done
for p in phase3 phase5; do put face_landmarker.task $p/src/main/assets/face_landmarker.task; done
for d in android/vendor/assets phase5/src/main/assets; do
  for n in detection.bin detection.param; do put $n $d/detection/$n; done
  for n in config.json model_1.bin model_1.param model_2.bin model_2.param; do put $n $d/live/$n; done
done
for n in libncnn.a libopencv_core.so libopencv_imgproc.so libopencv_imgcodecs.so; do put $n android/vendor/jniLibs/arm64-v8a/$n; done
echo "listo: modelos y bibliotecas verificados"
