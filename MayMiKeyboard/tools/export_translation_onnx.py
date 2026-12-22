#!/usr/bin/env python3
"""Export freococo/MyTranslation_300M_Base to CPU-friendly split INT8 ONNX files.

The upstream model uses custom Transformers code. That code is downloaded at a
pinned revision, audited in the repository, and used only by this build-time
exporter. The Android app runs the generated ONNX graphs with ONNX Runtime.
"""
from __future__ import annotations

import argparse
import hashlib
import importlib
import json
import os
import shutil
import sys
from pathlib import Path

MODEL_ID = "freococo/MyTranslation_300M_Base"
REVISION = "d9b4b59"
WEIGHT_SHA256 = "58cf818fcf629f0c9ab4d5981a7a3ceadfbcb3a28af5141e8859ebd3102b4da3"
SPECIAL_IDS = [0, 1, 3, 4, 5, 6, 7, 8, 9, 10]


def sha256(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as stream:
        for chunk in iter(lambda: stream.read(1024 * 1024), b""):
            digest.update(chunk)
    return digest.hexdigest()


def manual_sdpa(q, k, v, attn_mask=None, is_causal=False):
    """Portable SDPA decomposition for ONNX export; supports grouped-query attention."""
    import math
    import torch

    if q.size(1) != k.size(1):
        repeats = q.size(1) // k.size(1)
        k = k.repeat_interleave(repeats, dim=1)
        v = v.repeat_interleave(repeats, dim=1)
    scores = torch.matmul(q, k.transpose(-2, -1)) / math.sqrt(q.size(-1))
    if is_causal:
        q_len, k_len = q.size(-2), k.size(-2)
        causal = torch.triu(
            torch.ones((q_len, k_len), dtype=torch.bool, device=q.device), diagonal=1
        )
        scores = scores.masked_fill(causal, torch.finfo(scores.dtype).min)
    if attn_mask is not None:
        scores = scores.masked_fill(~attn_mask, torch.finfo(scores.dtype).min)
    return torch.matmul(torch.softmax(scores, dim=-1), v)


class EncoderExport:
    def __new__(cls, model):
        import torch

        class Wrapper(torch.nn.Module):
            def __init__(self, inner):
                super().__init__()
                self.inner = inner

            def forward(self, input_ids):
                cross_kv, enc_mask = self.inner.encode_and_route(input_ids)
                flat = []
                for key, value in cross_kv:
                    flat.extend((key, value))
                return (*flat, enc_mask)

        return Wrapper(model).eval()


class DecoderExport:
    def __new__(cls, model):
        import torch

        class Wrapper(torch.nn.Module):
            def __init__(self, inner):
                super().__init__()
                self.inner = inner

            def forward(self, decoder_input_ids, cross_k0, cross_v0,
                        cross_k1, cross_v1, cross_k2, cross_v2, enc_mask):
                cross_kv = [
                    (cross_k0, cross_v0),
                    (cross_k1, cross_v1),
                    (cross_k2, cross_v2),
                ]
                hidden = self.inner.decode_seq(decoder_input_ids, cross_kv, enc_mask)
                return self.inner.lm_head(hidden)

        return Wrapper(model).eval()


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--output", required=True)
    args = parser.parse_args()

    import numpy as np
    import onnx
    import onnxruntime as ort
    import sentencepiece as spm
    import torch
    from huggingface_hub import hf_hub_download
    from onnxruntime.quantization import QuantType, quantize_dynamic
    from transformers import AutoModelForSeq2SeqLM

    torch.set_num_threads(2)
    out = Path(args.output).resolve()
    out.mkdir(parents=True, exist_ok=True)
    work = out.parent / "translation_export_work"
    work.mkdir(parents=True, exist_ok=True)

    print("Downloading pinned Burmese-English model files...", flush=True)
    files = {}
    for filename in (
        "config.json",
        "configuration_mytranslation.py",
        "modeling_mytranslation.py",
        "model.safetensors",
        "tokenizer.model",
    ):
        files[filename] = Path(hf_hub_download(
            repo_id=MODEL_ID, filename=filename, revision=REVISION,
            local_dir=str(work / "upstream")
        ))
    actual_weight_sha = sha256(files["model.safetensors"])
    if actual_weight_sha != WEIGHT_SHA256:
        raise RuntimeError(
            f"Upstream weight checksum mismatch: {actual_weight_sha}"
        )
    if files["tokenizer.model"].stat().st_size < 1024 * 1024:
        raise RuntimeError("Unexpectedly small SentencePiece tokenizer file")

    print("Loading audited upstream custom architecture in FP32...", flush=True)
    model = AutoModelForSeq2SeqLM.from_pretrained(
        str(work / "upstream"), trust_remote_code=True,
        torch_dtype=torch.float32, low_cpu_mem_usage=False
    ).cpu().eval()
    module = importlib.import_module(model.__class__.__module__)
    module._sdpa = manual_sdpa

    source_ids = torch.tensor([[4, 6, 11, 12, 13, 2]], dtype=torch.long)
    target_ids = torch.tensor([[1, 11, 12]], dtype=torch.long)
    encoder = EncoderExport(model)
    decoder = DecoderExport(model)

    encoder_fp = work / "encoder_fp32.onnx"
    decoder_fp = work / "decoder_fp32.onnx"
    print("Exporting encoder graph...", flush=True)
    with torch.inference_mode():
        torch.onnx.export(
            encoder, (source_ids,), str(encoder_fp),
            input_names=["input_ids"],
            output_names=["cross_k0", "cross_v0", "cross_k1", "cross_v1",
                          "cross_k2", "cross_v2", "enc_mask"],
            dynamic_axes={
                "input_ids": {1: "source_length"},
                "cross_k0": {2: "source_length"}, "cross_v0": {2: "source_length"},
                "cross_k1": {2: "source_length"}, "cross_v1": {2: "source_length"},
                "cross_k2": {2: "source_length"}, "cross_v2": {2: "source_length"},
                "enc_mask": {3: "source_length"},
            },
            opset_version=17, do_constant_folding=True, dynamo=False,
        )
    print("Exporting decoder graph...", flush=True)
    with torch.inference_mode():
        example_cross_kv, example_enc_mask = model.encode_and_route(source_ids)
        decoder_examples = (
            target_ids,
            *[x for pair in example_cross_kv for x in pair],
            example_enc_mask,
        )
        torch.onnx.export(
            decoder,
            decoder_examples,
            str(decoder_fp),
            input_names=["decoder_input_ids", "cross_k0", "cross_v0",
                         "cross_k1", "cross_v1", "cross_k2", "cross_v2", "enc_mask"],
            output_names=["logits"],
            dynamic_axes={
                "decoder_input_ids": {1: "target_length"},
                "cross_k0": {2: "source_length"}, "cross_v0": {2: "source_length"},
                "cross_k1": {2: "source_length"}, "cross_v1": {2: "source_length"},
                "cross_k2": {2: "source_length"}, "cross_v2": {2: "source_length"},
                "enc_mask": {3: "source_length"},
                "logits": {1: "target_length"},
            },
            opset_version=17, do_constant_folding=True, dynamo=False,
        )

    print("Checking exported graphs...", flush=True)
    onnx.checker.check_model(str(encoder_fp))
    onnx.checker.check_model(str(decoder_fp))
    options = ort.SessionOptions()
    options.intra_op_num_threads = 2
    options.inter_op_num_threads = 1
    enc_fp_session = ort.InferenceSession(str(encoder_fp), options,
                                          providers=["CPUExecutionProvider"])
    dec_fp_session = ort.InferenceSession(str(decoder_fp), options,
                                          providers=["CPUExecutionProvider"])
    with torch.inference_mode():
        ref = model(input_ids=source_ids, decoder_input_ids=target_ids).logits.cpu().numpy()
    enc_values = enc_fp_session.run(None, {"input_ids": source_ids.numpy()})
    decoder_inputs = {"decoder_input_ids": target_ids.numpy()}
    for name, value in zip(
        ["cross_k0", "cross_v0", "cross_k1", "cross_v1",
         "cross_k2", "cross_v2", "enc_mask"], enc_values
    ):
        decoder_inputs[name] = value
    exported = dec_fp_session.run(["logits"], decoder_inputs)[0]
    np.testing.assert_allclose(exported, ref, rtol=2e-3, atol=2e-3)

    print("Quantizing encoder and decoder weights to dynamic INT8...", flush=True)
    enc_int8 = out / "translation_encoder_int8.onnx"
    dec_int8 = out / "translation_decoder_int8.onnx"
    quantize_dynamic(
        str(encoder_fp), str(enc_int8), weight_type=QuantType.QInt8,
        per_channel=True, op_types_to_quantize=["MatMul", "Gemm"]
    )
    quantize_dynamic(
        str(decoder_fp), str(dec_int8), weight_type=QuantType.QInt8,
        per_channel=True, op_types_to_quantize=["MatMul", "Gemm"]
    )
    del enc_fp_session, dec_fp_session, enc_values, decoder_inputs, exported, ref
    encoder_fp.unlink(missing_ok=True)
    decoder_fp.unlink(missing_ok=True)

    print("Running two-way INT8 translation smoke tests...", flush=True)
    sp = spm.SentencePieceProcessor(model_file=str(files["tokenizer.model"]))
    enc = ort.InferenceSession(str(enc_int8), options,
                               providers=["CPUExecutionProvider"])
    dec = ort.InferenceSession(str(dec_int8), options,
                               providers=["CPUExecutionProvider"])

    def translate(text, direction, style="formal", max_new_tokens=64):
        prefix = [4 if direction == "en2my" else 5]
        if style == "formal":
            prefix.append(6)
        elif style == "spoken":
            prefix.append(7)
        src = np.asarray(
            [prefix + sp.encode(text.strip())[:1014] + [2]], dtype=np.int64
        )
        enc_out = enc.run(None, {"input_ids": src})
        decoder_ids = [1]
        for _ in range(max_new_tokens):
            inputs = {"decoder_input_ids": np.asarray([decoder_ids], dtype=np.int64)}
            for name, value in zip(
                ["cross_k0", "cross_v0", "cross_k1", "cross_v1",
                 "cross_k2", "cross_v2", "enc_mask"], enc_out
            ):
                inputs[name] = value
            logits = dec.run(["logits"], inputs)[0][0, -1].astype(np.float32)
            logits[SPECIAL_IDS] = -1e9
            seen = set(decoder_ids[1:])
            if seen:
                idx = np.fromiter(seen, dtype=np.int64)
                selected = logits[idx]
                logits[idx] = np.where(selected > 0, selected / 1.12, selected * 1.12)
            nxt = int(np.argmax(logits))
            if nxt == 2:
                break
            decoder_ids.append(nxt)
        result = sp.decode([token for token in decoder_ids[1:] if token >= 11]).strip()
        if not result:
            raise RuntimeError(f"Empty {direction} translation for smoke test")
        return result

    samples = {
        "en2my_formal": translate(
            "The central bank raised interest rates to control inflation.", "en2my"
        ),
        "my2en_formal": translate(
            "ဗဟိုဘဏ်သည် ငွေကြေးဖောင်းပွမှုကို ထိန်းချုပ်ရန် အတိုးနှုန်းကို မြှင့်တင်ခဲ့သည်။",
            "my2en"
        ),
    }
    for name, result in samples.items():
        print(f"{name}: {result}", flush=True)

    shutil.copy2(files["tokenizer.model"], out / "tokenizer.model")
    manifest = {
        "model_id": MODEL_ID,
        "revision": REVISION,
        "upstream_license": "Apache-2.0",
        "weight_sha256": WEIGHT_SHA256,
        "tokenizer_sha256": sha256(out / "tokenizer.model"),
        "encoder_sha256": sha256(enc_int8),
        "decoder_sha256": sha256(dec_int8),
        "encoder_bytes": enc_int8.stat().st_size,
        "decoder_bytes": dec_int8.stat().st_size,
        "directions": ["en2my", "my2en"],
        "styles": ["formal", "spoken"],
        "max_source_tokens": 1024,
        "max_new_tokens": 192,
        "smoke_tests": samples,
    }
    (out / "manifest.json").write_text(
        json.dumps(manifest, ensure_ascii=False, indent=2) + "\n",
        encoding="utf-8"
    )
    print("Export and INT8 smoke tests passed.", flush=True)


if __name__ == "__main__":
    main()
