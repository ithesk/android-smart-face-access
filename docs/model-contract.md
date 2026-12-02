# Contrato de inferencia de la referencia oficial

**Para reproducir la demo Android, la referencia es el motor ncnn y sus dos grafos, no `test.py`.** Ambos clasifican una presentación facial; no identifican a la persona. No usar la salida sola como autorización de acceso. Las revisiones auditadas son las de las fuentes [1] y [2].

| Entrada del conjunto | Python: checkpoint y arquitectura | Android: grafo y pesos | Evidencia local |
|---|---|---|---|
| Recorte 2,7× | `2.7_80x80_MiniFASNetV2.pth` | `model_1.param` + `.bin` | Los 51 tensores de dos o más dimensiones aparecen íntegros en el `.bin`; las tres salidas ensayadas concuerdan con PyTorch a menos de 0,000001. |
| Recorte 4× | `4_0_0_80x80_MiniFASNetV1SE.pth` | `model_2.param` + `.bin` | Coinciden los 57 tensores de dos o más dimensiones. **No hay paridad de salida** en los mismos parches. No es V1 sin SE ni un duplicado del V2. |

La coincidencia se verificó buscando los bytes float32 completos de cada tensor multidimensional; no demuestra que todos los parámetros unidimensionales ni las operaciones sean idénticos. En particular, `SEModule` usa `bn1` y `bn2` en Python; las ramas SE visibles en `model_2.param` no contienen esas dos operaciones explícitas entre sus convoluciones y activaciones. No se ha aislado experimentalmente toda la causa de la discrepancia.[1][2]

## Ruta Android

1. `img_process.cpp` convierte NV21 compacto a BGR y aplica la orientación indicada (códigos 1–8, no grados). Detección y evaluación deben usar el mismo fotograma orientado; no usar coordenadas de la vista previa ni asumir NV21 en planos `YUV_420_888` con relleno.[2]
2. El detector ncnn redimensiona según la relación de aspecto con tamaño base 192, resta medias BGR `(104,117,123)`, descarta confianza inferior a 0,6 y convierte la caja en un cuadrado de lado igual a la media de ancho y alto. Rechaza lados menores que 64 por defecto, ordena por área decreciente y la demo usa la primera caja. Sin detección no hay puntuación de vida válida.[2]
3. En `live.cpp`, con extremos inclusivos, ancho y alto iniciales son `x2-x1+1`, `y2-y1+1`. Para cada rama limita la escala a `min(escala,(W-1)/ancho,(H-1)/alto)`. Usa centro y dimensiones enteros, desplaza el rectángulo si sale de los límites y pasa `cv::Rect(izquierda,arriba,nuevo_ancho,nuevo_alto)` a `cv::resize`. `config.json` fija 80×80, ambos desplazamientos a cero y `org_resize=false`; aunque las líneas `Input` de los `.param` contienen 60×60, **la entrada de ejecución es 80×80**.[2]
4. `PIXEL_BGR` → blob `data`, rango 0–255; **no** dividir por 255, intercambiar canales ni aplicar las medias del detector. Cada grafo produce tres probabilidades en `softmax`; **no repetir softmax**. La puntuación es `(softmax_1[1]+softmax_2[1])/2`. La UI compara `>=` con umbral inicial `0.915F` (`activity_main.xml`, `MainActivity.kt`); no es un umbral calibrado para este producto.[2]

## Diferencias de Python

`test.py` exige ancho/alto 3:4. OpenCV/Caffe selecciona la detección de máxima confianza; `get_bbox` no filtra usando `detector_confidence`. No aplica la selección por tamaño del APK. `CropImage` calcula límites flotantes y corta hasta `derecha+1, abajo+1` tras convertirlos a enteros. Su `ToTensor` propio convierte BGR HWC a float32 CHW **sin** normalizar. Por cada rama se calcula softmax sobre tres logits. `test.py` suma ambos vectores y toma `argmax`: solo la clase 1 es real; 0 y 2 se muestran como falsas. La puntuación impresa corresponde a la **clase ganadora** dividida por dos, no necesariamente a la clase 1. No asignamos subtipos de ataque a 0/2 sin evidencia adicional.[1]

## Ensayo reproducible sin dispositivo

Se usaron los tres JPG originales, detector Caffe y recorte Python. Cada parche se entregó sin cambios a PyTorch y al ncnn de escritorio con los archivos Android. Son resultados de **clasificadores con entrada compartida**, no puntuaciones de la cámara, del APK completo ni medidas de seguridad.

| Muestra | V2 PyTorch / ncnn: clase 1 | V1SE PyTorch / ncnn: clase 1 |
|---|---:|---:|
| `image_F1.jpg` | 0,001333 / 0,001333 | 0,143330 / 0,020018 |
| `image_F2.jpg` | 0,000639 / 0,000639 | 0,361933 / 0,607049 |
| `image_T1.jpg` | 0,990223 / 0,990223 | 0,996913 / 0,988996 |

En estas imágenes ambas escalas alcanzaron el límite impuesto por sus dimensiones y dieron el mismo parche entre ramas para cada foto; esto no es una prueba de los distintos recortes en cámara. Reproducir en un entorno virtual Python 3.11, con clones de confianza fijados a las revisiones indicadas:

```sh
python -m pip install torch==2.7.1 ncnn==1.0.20261020 opencv-python-headless==4.11.0.86 numpy==1.26.4
python scripts/reference_models.py /ruta/al/clon-python /ruta/al/clon-apk
```

## Integridad de los activos originales

SHA-256 calculados localmente y contrastados con los objetos `git show HEAD:ruta` de ambos clones. No son firmas del proveedor. En el clon Python, rutas relativas a `resources/`; en el de Android, a `engine/src/main/assets/`.

```text
python
a5eb02e1843f19b5386b953cc4c9f011c3f985d0ee2bb9819eea9a142099bec0  anti_spoof_models/2.7_80x80_MiniFASNetV2.pth
84ee1d37d96894d5e82de5a57df044ef80a58be2b218b5ed7cdfd875ec2f5990  anti_spoof_models/4_0_0_80x80_MiniFASNetV1SE.pth
d08338a2c207df16a9c566f767fea67fb43ba6fff76ce11e938fe3fabefb9402  detection_model/Widerface-RetinaFace.caffemodel
9fe2f141b4baee039ed9442da2833e216af40a6ff3e639e7b39258812bcda808  detection_model/deploy.prototxt
android
69204f5735b6c39bee7973074687a5c5d3c57f3138e42207cc925fbdc98d5557  detection/detection.bin
4c61e38ffd8ec92f16bf972d313c1da560e840f4f6fb3c484d6ef7fac8518c6b  detection/detection.param
3e6a7b61c0f8f82b72d8705e4304d935d168a21d2cb53e5f44f8ed5068391340  live/config.json
60ba49675c24bc3533ccdc997499389955d3c8f7a9244ecee8bce929eea23509  live/model_1.bin
88d3202267126ba3733ac4b606830d125fa0089449173b38b333dd15d4cef8d2  live/model_1.param
03318b9102e16321f171bf308609ce070d1c2d715c6b9213cdde4e0748a4421a  live/model_2.bin
bfb10dec01036d2515779e604b00b7311e9a67d0777a8c43974f5e9735cd27b0  live/model_2.param
```

## Fuentes

[1] Minivision, Python: https://github.com/minivision-ai/Silent-Face-Anti-Spoofing/tree/b6d5f04ad78778917853b25c778acef6d5626d15 — `test.py`, `src/anti_spoof_predict.py`, `src/generate_patches.py`, `src/data_io/functional.py`, `src/model_lib/MiniFASNet.py`.

[2] Minivision, Android: https://github.com/minivision-ai/Silent-Face-Anti-Spoofing-APK/tree/83329c97ba1153e2bbdd374dee1b5d33a7367dc7 — `engine/src/main/assets/`, `engine/src/main/cpp/{detection,live}`, `img_process.cpp` y demo en `app/src/main/`.
