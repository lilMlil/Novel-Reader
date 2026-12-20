"""Export the pinned Silero v4 Russian Torch package. See models/README.md."""

import hashlib
from pathlib import Path
import urllib.request
import onnx
import numpy as np
import onnxruntime as ort
import torch
from torch import nn

torch.set_num_threads(2)
torch.set_grad_enabled(False)
source = Path("v4_ru.pt")
if not source.exists():
    urllib.request.urlretrieve(
        "https://models.silero.ai/models/tts/ru/v4_ru.pt", source
    )
if (
    hashlib.sha256(source.read_bytes()).hexdigest()
    != "896ab96347d5bd781ab97959d4fd6885620e5aab52405d3445626eb7c1414b00"
):
    raise ValueError("Unexpected Torch package")
m = torch.package.PackageImporter(str(source)).load_pickle("tts_models", "model")
a = m.models[0]


class Synth(nn.Module):
    def __init__(self):
        super().__init__()
        self.net = a.tts_model

    def forward(self, tokens, speaker, rate):
        n = self.net
        t = n.tacotron
        mask = tokens.eq(0)
        dur = (n.dur_predictor(tokens, speaker, mask).exp() - 1).clamp(min=0).round()
        pitch = n.pitch_predictor(tokens, speaker, mask)
        x = t.encoder(t.embedding(tokens), mask) + t.speaker_embedding(
            speaker
        ).unsqueeze(1)
        x = x + t.pitch_proj(pitch).transpose(1, 2) * t.pitch_strength
        ends = (dur / rate).round().long().cumsum(1)
        frames = torch.arange(ends[0, -1])
        ids = (frames[:, None] >= ends).long().sum(1)
        mel = t.lin(t.decoder(x.index_select(1, ids))).transpose(1, 2)
        return n.vocoder._forward_24(mel).flatten()


args = (
    a.preprocess_tacotron("privet, mir!")[0][None],
    torch.tensor([3]),
    torch.tensor([1.0]),
)
net = Synth().eval()


@torch.jit.script
def attention(
    x: torch.Tensor,
    w: torch.Tensor,
    b: torch.Tensor,
    ow: torch.Tensor,
    ob: torch.Tensor,
    heads: int,
    dim: int,
):
    qkv = (
        torch.nn.functional.linear(x, w, b)
        .reshape(1, -1, 3, heads, dim)
        .permute(2, 0, 3, 1, 4)
    )
    q, k, v = qkv[0], qkv[1], qkv[2]
    p = ((q / float(dim) ** 0.5) @ k.transpose(-2, -1)).softmax(-1)
    y = (p @ v).transpose(1, 2).reshape(1, -1, heads * dim)
    return torch.nn.functional.linear(y, ow, ob), p


# Dense single-sentence inputs contain no padding. Replace PyTorch's platform
# dispatch and nested-tensor branches with standard attention operations.
seen = set()
for layer in net.modules():
    if getattr(layer, "original_name", "") != "MultiheadAttention":
        continue
    g = layer.forward.graph
    if str(layer._c._type()) in seen:
        continue
    seen.add(str(layer._c._type()))
    obj, x, *_ = g.inputs()

    def attr(o, name):
        dtype = (
            layer.out_proj._c._type()
            if name == "out_proj"
            else torch._C.IntType.get()
            if name in ("head_dim", "num_heads")
            else torch._C.TensorType.get()
        )
        return (
            g.insertNode(g.create("prim::GetAttr", [o]).s_("name", name))
            .output()
            .setType(dtype)
        )

    out = attr(obj, "out_proj")
    args2 = [
        x,
        attr(obj, "in_proj_weight"),
        attr(obj, "in_proj_bias"),
        attr(out, "weight"),
        attr(out, "bias"),
        attr(obj, "num_heads"),
        attr(obj, "head_dim"),
    ]
    result = g.insertGraph(attention.graph, args2)[0]
    g.return_node().replaceInput(0, result)
    torch._C._jit_pass_dce(g)
trace = torch.jit.freeze(torch.jit.script(net))
torch.onnx.export(
    trace,
    args,
    "v4_ru.partial.onnx",
    opset_version=17,
    input_names=["tokens", "speaker", "rate"],
    output_names=["audio"],
    dynamic_axes={"tokens": {1: "length"}, "audio": {0: "samples"}},
)
# Torch emits a float padding length in the decoder's dynamic pad branch.
graph = onnx.load("v4_ru.partial.onnx")
for node in graph.graph.node:
    if node.name == "/If":
        branch = node.attribute[1].g
        for index, op in enumerate(branch.node):
            if op.name == "/Sub_1":
                old = op.output[0]
                op.output[0] = "padding_float"
                branch.node.insert(
                    index + 1,
                    onnx.helper.make_node(
                        "Cast", ["padding_float"], [old], to=onnx.TensorProto.INT64
                    ),
                )
                break
onnx.save(graph, "v4_ru.partial.onnx")
session = ort.InferenceSession("v4_ru.partial.onnx", providers=["CPUExecutionProvider"])
for i in range(5):
    x = a.preprocess_tacotron("privet, mir!" + " da" * i)[0][None]
    sp = torch.tensor([i])
    rate = torch.tensor([1.0])
    original = a.tts_model(x, sp, 24000)[0].flatten().numpy()
    y = session.run(
        None, dict(tokens=x.numpy(), speaker=sp.numpy(), rate=rate.numpy())
    )[0]
    correlation = np.corrcoef(original, y)[0, 1]
    if not correlation > 0.999:
        raise ValueError(f"Voice {i} failed validation: {correlation}")
    print(i, y.shape, correlation)
path = Path("v4_ru.onnx")
Path("v4_ru.partial.onnx").replace(path)
print(path.stat().st_size, hashlib.sha256(path.read_bytes()).hexdigest())
