#!/usr/bin/env python3
"""Repack raw FTA1 context.atlas (from layer.cpp) into compact FTA2 format.

FTA2 performs full-resolution endpoint polyline chaining per tile (merging fragmented
OSM ways into continuous contours), Douglas-Peucker simplification matching build.cpp's
road tolerance (~32 m), quantization to 1/5000 deg (~21.6 m), spatial ordering, delta
zigzag-varint coding, and per-tile raw Deflate compression with a front-loaded O(1)
binary-search index table.
"""
from collections import defaultdict
import os
import struct
import sys
import zlib

MAGIC_V2 = 0x46544132  # "FTA2"
SHIFT_BITS = 3         # 40000 / 8 = 5000 units per degree (~21.6 m)
SCALE = 40000 >> SHIFT_BITS
RDP_EPS = 12.0         # in original 1/40000 deg units (~32 m)


def encode_uvarint(n: int, out: bytearray) -> None:
    while n >= 0x80:
        out.append((n & 0x7F) | 0x80)
        n >>= 7
    out.append(n)


def encode_svarint(n: int, out: bytearray) -> None:
    zz = ((n << 1) ^ (n >> 31)) & 0xFFFFFFFF
    encode_uvarint(zz, out)


def chain_polylines(lines):
    if not lines:
        return []
    adj = defaultdict(list)
    for i, pts in enumerate(lines):
        adj[pts[0]].append((i, False))
        if pts[-1] != pts[0]:
            adj[pts[-1]].append((i, True))
    used = [False] * len(lines)
    chained = []
    order = sorted((min(len(adj[p[0]]), len(adj[p[-1]])), i) for i, p in enumerate(lines))
    for _, start_i in order:
        if used[start_i]:
            continue
        used[start_i] = True
        cur = list(lines[start_i])
        for side in range(2):
            while True:
                end_pt = cur[-1]
                found = None
                for ni, at_end in adj[end_pt]:
                    if not used[ni]:
                        found = (ni, at_end)
                        break
                if found is None:
                    break
                ni, at_end = found
                used[ni] = True
                nxt = lines[ni]
                if at_end:
                    cur.extend(reversed(nxt[:-1]))
                else:
                    cur.extend(nxt[1:])
            if side == 0:
                cur.reverse()
        chained.append(cur)
    return chained


def rdp(pts, eps2: float):
    if len(pts) <= 2 or eps2 <= 0:
        return pts
    keep = [False] * len(pts)
    keep[0] = keep[-1] = True
    stack = [(0, len(pts) - 1)]
    while stack:
        s, e = stack.pop()
        if e - s <= 1:
            continue
        ax, ay = pts[s]
        bx, by = pts[e]
        dx = bx - ax
        dy = by - ay
        len2 = dx * dx + dy * dy
        maxd2 = -1.0
        idx = -1
        for i in range(s + 1, e):
            px, py = pts[i]
            if len2 == 0:
                d2 = (px - ax) ** 2 + (py - ay) ** 2
            else:
                t = ((px - ax) * dx + (py - ay) * dy) / len2
                if t < 0.0:
                    t = 0.0
                elif t > 1.0:
                    t = 1.0
                qx = ax + t * dx
                qy = ay + t * dy
                d2 = (px - qx) ** 2 + (py - qy) ** 2
            if d2 > maxd2:
                maxd2 = d2
                idx = i
        if maxd2 > eps2:
            keep[idx] = True
            stack.append((s, idx))
            stack.append((idx, e))
    return [p for p, k in zip(pts, keep) if k]


def compress_raw_deflate(data: bytes) -> bytes:
    comp = zlib.compressobj(9, zlib.DEFLATED, -15)
    return comp.compress(data) + comp.flush()


def pack(src_path: str, dst_path: str) -> None:
    raw = open(src_path, "rb").read()
    magic = struct.unpack_from(">I", raw, 0)[0]
    if magic == MAGIC_V2:
        raise SystemExit("Input is already FTA2 format")

    pos = 0
    tile_count = struct.unpack_from(">I", raw, pos)[0]
    pos += 4

    scale = 1 << SHIFT_BITS
    half = scale >> 1
    eps2 = RDP_EPS * RDP_EPS

    entries = []  # (key, raw_len, comp_bytes)
    in_lines = in_pts = out_lines = out_pts = 0

    for _ in range(tile_count):
        key, nshorts = struct.unpack_from(">II", raw, pos)
        pos += 8
        end = pos + nshorts * 2
        roads = []
        rails = []
        p = pos
        while p < end:
            cnt = struct.unpack_from(">h", raw, p)[0]
            p += 2
            n = abs(cnt)
            pts = [struct.unpack_from(">hh", raw, p + i * 4) for i in range(n)]
            p += n * 4
            in_lines += 1
            in_pts += n
            if cnt < 0:
                rails.append(pts)
            else:
                roads.append(pts)
        pos = end

        payload = bytearray()
        for group in (chain_polylines(roads), chain_polylines(rails)):
            proc = []
            for line in group:
                sl = rdp(line, eps2)
                ql = []
                for x, y in sl:
                    qx = (x + half) // scale
                    qy = (y + half) // scale
                    if not ql or ql[-1] != (qx, qy):
                        ql.append((qx, qy))
                if len(ql) >= 2:
                    proc.append(ql)
            proc.sort(key=lambda l: (l[0][0] >> 4, l[0][1]))
            out_lines += len(proc)
            encode_uvarint(len(proc), payload)
            px = py = 0
            for line in proc:
                out_pts += len(line)
                encode_uvarint(len(line) - 2, payload)
                for x, y in line:
                    encode_svarint(x - px, payload)
                    encode_svarint(y - py, payload)
                    px, py = x, y

        raw_bytes = bytes(payload)
        comp_bytes = compress_raw_deflate(raw_bytes)
        entries.append((key, len(raw_bytes), comp_bytes))

    assert pos == len(raw), f"Trailing bytes: {len(raw) - pos}"
    entries.sort(key=lambda e: e[0])

    with open(dst_path, "wb") as out:
        out.write(struct.pack(">III", MAGIC_V2, SCALE, len(entries)))
        for key, raw_len, comp_bytes in entries:
            out.write(struct.pack(">III", key, len(comp_bytes), raw_len))
        for _, _, comp_bytes in entries:
            out.write(comp_bytes)

    dst_size = os.path.getsize(dst_path)
    print(
        f"FTA2 packed: tiles={len(entries)} lines={in_lines}->{out_lines} "
        f"pts={in_pts}->{out_pts} size={len(raw)}->{dst_size} bytes "
        f"({dst_size / 1024 / 1024:.2f} MiB, -{100.0 * (1 - dst_size / len(raw)):.1f}%)"
    )


if __name__ == "__main__":
    if len(sys.argv) != 3:
        raise SystemExit(f"Usage: {sys.argv[0]} <input.atlas> <output.atlas>")
    pack(sys.argv[1], sys.argv[2])
