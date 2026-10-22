"""生成微信小程序兼容的简易图标"""
import struct, zlib, os

def make_png(w, h, r, g, b):
    """创建纯色PNG"""
    raw = b''
    for y in range(h):
        raw += b'\x00'
        for x in range(w):
            raw += struct.pack('BBBB', r, g, b, 255)
    def chunk(t, d):
        c = t + d
        return struct.pack('>I', len(d)) + c + struct.pack('>I', zlib.crc32(c) & 0xffffffff)
    ihdr = chunk(b'IHDR', struct.pack('>IIBBBBB', w, h, 8, 2, 0, 0, 0))
    idat = chunk(b'IDAT', zlib.compress(raw))
    iend = chunk(b'IEND', b'')
    return b'\x89PNG\r\n\x1a\n' + ihdr + idat + iend

os.chdir(os.path.dirname(os.path.abspath(__file__)))

# 生成纯色图标
icons = [
    ('tab-home.png', 81, 81, 200, 200, 200),
    ('tab-home-active.png', 81, 81, 64, 160, 64),
    ('tab-plot.png', 81, 81, 200, 200, 200),
    ('tab-plot-active.png', 81, 81, 64, 160, 64),
    ('tab-me.png', 81, 81, 200, 200, 200),
    ('tab-me-active.png', 81, 81, 64, 160, 64),
]
for name, w, h, r, g, b in icons:
    with open(name, 'wb') as f:
        f.write(make_png(w, h, r, g, b))
    print(f'OK: {name} ({w}x{h})')

# 生成占位轮播图
for i in range(1, 4):
    colors = [(100,180,100), (80,160,100), (60,140,80)]
    r,g,b = colors[i-1]
    with open(f'banner{i}.png', 'wb') as f:
        f.write(make_png(750, 300, r, g, b))
    print(f'OK: banner{i}.png')

print('\nDone!')
