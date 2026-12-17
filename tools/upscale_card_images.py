"""Makes sharper card pictures for the app with Real-ESRGAN, on the CPU.

The pictures are upscaled 4x by the network and then reduced to the wanted size with Lanczos, which removes the
blur and the JPEG blocks of small originals. Only the network definitions are here: the pictures and the model
weights stay outside the repository.

    python tools/upscale_card_images.py --model RealESRGAN_x4plus.pth --scale 2 --format webp SOURCE TARGET [NAMES...]

--scale 2 makes pictures twice the size of the originals, --scale 1 the same size, only cleaned up. NAMES are file
names in SOURCE, for a few samples; without them, all .jpg files are converted. Files that exist in TARGET are
skipped, so an interrupted run can go on. Then set cardImages.dir in local.properties to TARGET.

Weights (BSD-3-Clause), from https://github.com/xinntao/Real-ESRGAN/releases:
    RealESRGAN_x4plus.pth (v0.1.0), realesr-general-x4v3.pth (v0.2.5.0)
"""
import argparse
import os
import sys
import time

import numpy as np
import torch
from PIL import Image
from torch import nn
from torch.nn import functional as F


class ResidualDenseBlock(nn.Module):
    def __init__(self, num_feat=64, num_grow_ch=32):
        super().__init__()
        self.conv1 = nn.Conv2d(num_feat, num_grow_ch, 3, 1, 1)
        self.conv2 = nn.Conv2d(num_feat + num_grow_ch, num_grow_ch, 3, 1, 1)
        self.conv3 = nn.Conv2d(num_feat + 2 * num_grow_ch, num_grow_ch, 3, 1, 1)
        self.conv4 = nn.Conv2d(num_feat + 3 * num_grow_ch, num_grow_ch, 3, 1, 1)
        self.conv5 = nn.Conv2d(num_feat + 4 * num_grow_ch, num_feat, 3, 1, 1)
        self.lrelu = nn.LeakyReLU(negative_slope=0.2, inplace=True)

    def forward(self, x):
        x1 = self.lrelu(self.conv1(x))
        x2 = self.lrelu(self.conv2(torch.cat((x, x1), 1)))
        x3 = self.lrelu(self.conv3(torch.cat((x, x1, x2), 1)))
        x4 = self.lrelu(self.conv4(torch.cat((x, x1, x2, x3), 1)))
        x5 = self.conv5(torch.cat((x, x1, x2, x3, x4), 1))
        return x5 * 0.2 + x


class RRDB(nn.Module):
    def __init__(self, num_feat, num_grow_ch=32):
        super().__init__()
        self.rdb1 = ResidualDenseBlock(num_feat, num_grow_ch)
        self.rdb2 = ResidualDenseBlock(num_feat, num_grow_ch)
        self.rdb3 = ResidualDenseBlock(num_feat, num_grow_ch)

    def forward(self, x):
        return self.rdb3(self.rdb2(self.rdb1(x))) * 0.2 + x


class RRDBNet(nn.Module):
    """The network of RealESRGAN_x4plus"""

    def __init__(self, num_feat=64, num_block=23, num_grow_ch=32):
        super().__init__()
        self.conv_first = nn.Conv2d(3, num_feat, 3, 1, 1)
        self.body = nn.Sequential(*[RRDB(num_feat, num_grow_ch) for _ in range(num_block)])
        self.conv_body = nn.Conv2d(num_feat, num_feat, 3, 1, 1)
        self.conv_up1 = nn.Conv2d(num_feat, num_feat, 3, 1, 1)
        self.conv_up2 = nn.Conv2d(num_feat, num_feat, 3, 1, 1)
        self.conv_hr = nn.Conv2d(num_feat, num_feat, 3, 1, 1)
        self.conv_last = nn.Conv2d(num_feat, 3, 3, 1, 1)
        self.lrelu = nn.LeakyReLU(negative_slope=0.2, inplace=True)

    def forward(self, x):
        feat = self.conv_first(x)
        feat = feat + self.conv_body(self.body(feat))
        feat = self.lrelu(self.conv_up1(F.interpolate(feat, scale_factor=2, mode="nearest")))
        feat = self.lrelu(self.conv_up2(F.interpolate(feat, scale_factor=2, mode="nearest")))
        return self.conv_last(self.lrelu(self.conv_hr(feat)))


class SRVGGNetCompact(nn.Module):
    """The smaller, faster network of realesr-general-x4v3"""

    def __init__(self, num_feat=64, num_conv=32, upscale=4):
        super().__init__()
        self.upscale = upscale
        self.body = nn.ModuleList([nn.Conv2d(3, num_feat, 3, 1, 1), nn.PReLU(num_parameters=num_feat)])
        for _ in range(num_conv):
            self.body.append(nn.Conv2d(num_feat, num_feat, 3, 1, 1))
            self.body.append(nn.PReLU(num_parameters=num_feat))
        self.body.append(nn.Conv2d(num_feat, 3 * upscale * upscale, 3, 1, 1))
        self.upsampler = nn.PixelShuffle(upscale)

    def forward(self, x):
        out = x
        for layer in self.body:
            out = layer(out)
        return self.upsampler(out) + F.interpolate(x, scale_factor=self.upscale, mode="nearest")


def load_model(path):
    state = torch.load(path, map_location="cpu", weights_only=True)
    state = state.get("params_ema", state.get("params", state))
    model = RRDBNet() if any(key.startswith("conv_first") for key in state) else SRVGGNetCompact()
    model.load_state_dict(state, strict=True)
    return model.eval()


def upscale(model, image):
    """@return the picture 4x as large"""
    array = np.asarray(image.convert("RGB"), dtype=np.float32) / 255
    tensor = torch.from_numpy(array.transpose(2, 0, 1)).unsqueeze(0)
    with torch.no_grad():
        result = model(tensor).squeeze(0).clamp(0, 1).numpy()
    return Image.fromarray((result.transpose(1, 2, 0) * 255).round().astype(np.uint8))


def main():
    parser = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    parser.add_argument("--model", required=True)
    parser.add_argument("--scale", type=float, default=2, help="size of the result compared to the original")
    parser.add_argument("--format", choices=["webp", "jpg"], default="webp")
    parser.add_argument("--quality", type=int, default=None, help="default 82 for webp, 90 for jpg")
    parser.add_argument("source")
    parser.add_argument("target")
    parser.add_argument("names", nargs="*")
    args = parser.parse_args()
    quality = args.quality or (82 if args.format == "webp" else 90)

    torch.set_num_threads(os.cpu_count() or 4)
    model = load_model(args.model)
    os.makedirs(args.target, exist_ok=True)
    names = args.names or sorted(n for n in os.listdir(args.source) if n.lower().endswith(".jpg"))
    start = time.time()
    for i, name in enumerate(names, 1):
        target = os.path.join(args.target, os.path.splitext(name)[0] + "." + args.format)
        if os.path.exists(target):
            continue
        original = Image.open(os.path.join(args.source, name))
        size = (round(original.width * args.scale), round(original.height * args.scale))
        result = upscale(model, original).resize(size, Image.LANCZOS)
        if args.format == "webp":
            result.save(target, "WEBP", quality=quality, method=6)
        else:
            result.save(target, "JPEG", quality=quality, optimize=True)
        print("%d/%d %s %.0fs" % (i, len(names), name, time.time() - start), flush=True)


if __name__ == "__main__":
    sys.exit(main())
