# Silero v4_ru • 24 kHz

Personal, noncommercial use. Original Russian voice model by Silero Team, [v4_ru.pt](https://models.silero.ai/models/tts/ru/v4_ru.pt), [CC BY-NC 4.0](https://creativecommons.org/licenses/by-nc/4.0/) per [Silero's model documentation](https://pypi.org/project/silero/). No endorsement implied.

Novel Reader adaptation under [CC BY-NC-SA 4.0](https://creativecommons.org/licenses/by-nc-sa/4.0/). The converted graph uses a single unpadded sentence, tensorized duration expansion and 24 kHz synthesis. The automatic accentor, automatic ё restoration and SSML are omitted. Retain attribution and share adaptations under the same terms.

The ONNX file lives outside the Android project resources. Download through Voice models or reproduce from the repository root with Python 3.12:

```sh
python -m venv .venv
. .venv/bin/activate
pip install torch==2.6.0 --index-url https://download.pytorch.org/whl/cpu
pip install numpy==2.2.6 onnx==1.17.0 onnxruntime==1.22.1
python tools/export_silero.py
```

The exporter checks the original package digest before loading executable Torch code, compares all five voices against the original acoustic graph, then writes v4_ru.onnx in the current directory. Byte output can vary with tooling. When replacing the hosted model, update its pinned commit, length and SHA-256 in Models.kt.
