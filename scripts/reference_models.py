"""Comparar ambos formatos oficiales en CPU, sobre los mismos parches BGR.
Uso: python scripts/reference_models.py RUTA_REPO_PYTHON RUTA_REPO_APK
Solo deben usarse clones de confianza de las revisiones documentadas.
"""
import sys
from pathlib import Path
import hashlib
import cv2
import ncnn
import numpy as np
import torch

py, apk = [Path(v).resolve() for v in sys.argv[1:]]
sys.path.insert(0, str(py))
from src.model_lib.MiniFASNet import MiniFASNetV1SE, MiniFASNetV2
from src.generate_patches import CropImage

torch.set_num_threads(1)
base = apk / 'engine/src/main/assets/live'
d = py / 'resources/detection_model'
det = cv2.dnn.readNetFromCaffe(str(d/'deploy.prototxt'),str(d/'Widerface-RetinaFace.caffemodel'))
models = []
for i, (cls, name, scale) in enumerate([(MiniFASNetV2,'2.7_80x80_MiniFASNetV2.pth',2.7),(MiniFASNetV1SE,'4_0_0_80x80_MiniFASNetV1SE.pth',4.0)],1):
    state = torch.load(py/'resources/anti_spoof_models'/name, map_location='cpu',weights_only=True)
    model = cls(conv6_kernel=(5,5)).eval()
    model.load_state_dict({k.removeprefix('module.'):v for k,v in state.items()})
    binary=(base/f'model_{i}.bin').read_bytes()
    kernels=[v.numpy().astype('<f4').tobytes() for v in state.values() if v.ndim >= 2]
    assert all(v in binary for v in kernels), 'No coinciden los pesos multidimensionales'
    print(name, 'tensores de dimensión >= 2 encontrados en el .bin:', len(kernels))
    net = ncnn.Net()
    net.opt.num_threads = 1
    net.opt.use_fp16_arithmetic = net.opt.use_fp16_storage = net.opt.use_fp16_packed = False
    net.opt.use_vulkan_compute = False
    assert net.load_param(str(base/f'model_{i}.param')) == 0
    assert net.load_model(str(base/f'model_{i}.bin')) == 0
    models.append((scale,model,net))
for sample in ('image_F1','image_F2','image_T1'):
    image=cv2.imread(str(py/f'images/sample/{sample}.jpg'))
    h,w=image.shape[:2]; r=np.sqrt(w/h)
    det.setInput(cv2.dnn.blobFromImage(cv2.resize(image,(int(192*r),int(192/r))),1,mean=(104,117,123)), 'data')
    boxes=det.forward('detection_out').reshape(-1,7); b=boxes[np.argmax(boxes[:,2]),3:7]*np.array([w,h,w,h]); x,y,X,Y=b
    box=[int(x),int(y),int(X-x+1),int(Y-y+1)]
    for scale,model,net in models:
        patch=CropImage().crop(image,box,scale,80,80)
        with torch.inference_mode():
            p=model(torch.from_numpy(patch.transpose(2,0,1).copy()).float()[None]).softmax(1).numpy().ravel()
        with net.create_extractor() as ex:
            mat=ncnn.Mat.from_pixels(patch,ncnn.Mat.PixelType.PIXEL_BGR,80,80)
            assert ex.input('data',mat)==0
            ret,o=ex.extract('softmax'); assert ret==0
            q=np.asarray(o).reshape(-1).copy()
        assert p.shape==q.shape==(3,) and np.isfinite(q).all() and abs(q.sum()-1)<1e-5
        print(sample,box,scale,hashlib.sha256(patch.tobytes()).hexdigest()[:16], 'torch',p,'ncnn',q,'max_delta',np.max(np.abs(p-q)))
