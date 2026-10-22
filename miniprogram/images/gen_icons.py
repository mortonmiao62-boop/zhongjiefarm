"""生成小程序图标素材 — 纯 Python 无依赖"""
import struct, zlib, os

def create_png(width, height, pixels):
    """pixels: list of (r,g,b,a) tuples, row by row"""
    def chunk(chunk_type, data):
        c = chunk_type + data
        return struct.pack('>I', len(data)) + c + struct.pack('>I', zlib.crc32(c) & 0xffffffff)

    header = b'\x89PNG\r\n\x1a\n'
    ihdr = chunk(b'IHDR', struct.pack('>IIBBBBB', width, height, 8, 6, 0, 0, 0))

    raw = b''
    for y in range(height):
        raw += b'\x00'  # filter none
        for x in range(width):
            r, g, b, a = pixels[y * width + x]
            raw += struct.pack('BBBB', r, g, b, a)

    idat = chunk(b'IDAT', zlib.compress(raw))
    iend = chunk(b'IEND', b'')
    return header + ihdr + idat + iend

def fill_rect(pixels, w, x1, y1, x2, y2, color):
    for y in range(y1, y2):
        for x in range(x1, x2):
            if 0 <= x < w and 0 <= y < len(pixels) // w:
                pixels[y * w + x] = color

def _c4(c):
    """确保颜色为4元组(r,g,b,a)"""
    return c if len(c) == 4 else (c[0], c[1], c[2], 255)

def draw_text_bmp(pixels, w, h, text, cx, cy, color, scale=1):
    """简易5x7点阵字体 A-Z 0-9"""
    color = _c4(color)
    font = {
        'A': [0b01110,0b10001,0b10001,0b11111,0b10001,0b10001,0b10001],
        'B': [0b11110,0b10001,0b10001,0b11110,0b10001,0b10001,0b11110],
        'C': [0b01110,0b10001,0b10000,0b10000,0b10000,0b10001,0b01110],
        'D': [0b11110,0b10001,0b10001,0b10001,0b10001,0b10001,0b11110],
        'E': [0b11111,0b10000,0b10000,0b11110,0b10000,0b10000,0b11111],
        'F': [0b11111,0b10000,0b10000,0b11110,0b10000,0b10000,0b10000],
        'G': [0b01110,0b10001,0b10000,0b10111,0b10001,0b10001,0b01110],
        'H': [0b10001,0b10001,0b10001,0b11111,0b10001,0b10001,0b10001],
        'I': [0b01110,0b00100,0b00100,0b00100,0b00100,0b00100,0b01110],
        'L': [0b10000,0b10000,0b10000,0b10000,0b10000,0b10000,0b11111],
        'M': [0b10001,0b11011,0b10101,0b10001,0b10001,0b10001,0b10001],
        'N': [0b10001,0b11001,0b10101,0b10011,0b10001,0b10001,0b10001],
        'O': [0b01110,0b10001,0b10001,0b10001,0b10001,0b10001,0b01110],
        'P': [0b11110,0b10001,0b10001,0b11110,0b10000,0b10000,0b10000],
        'R': [0b11110,0b10001,0b10001,0b11110,0b10100,0b10010,0b10001],
        'S': [0b01111,0b10000,0b10000,0b01110,0b00001,0b00001,0b11110],
        'T': [0b11111,0b00100,0b00100,0b00100,0b00100,0b00100,0b00100],
        'U': [0b10001,0b10001,0b10001,0b10001,0b10001,0b10001,0b01110],
        'W': [0b10001,0b10001,0b10001,0b10101,0b10101,0b11011,0b10001],
        '0': [0b01110,0b10001,0b10011,0b10101,0b11001,0b10001,0b01110],
        '1': [0b00100,0b01100,0b00100,0b00100,0b00100,0b00100,0b01110],
        '2': [0b01110,0b10001,0b00001,0b00110,0b01000,0b10000,0b11111],
        '3': [0b01110,0b10001,0b00001,0b00110,0b00001,0b10001,0b01110],
        '4': [0b00010,0b00110,0b01010,0b10010,0b11111,0b00010,0b00010],
        '5': [0b11111,0b10000,0b11110,0b00001,0b00001,0b10001,0b01110],
        '6': [0b01110,0b10000,0b10000,0b11110,0b10001,0b10001,0b01110],
        '7': [0b11111,0b00001,0b00010,0b00100,0b01000,0b01000,0b01000],
        '8': [0b01110,0b10001,0b10001,0b01110,0b10001,0b10001,0b01110],
        '9': [0b01110,0b10001,0b10001,0b01111,0b00001,0b00001,0b01110],
        ' ': [0,0,0,0,0,0,0],
        '/': [0b00001,0b00010,0b00100,0b01000,0b01000,0b10000,0b10000],
        ':': [0,0b01100,0b01100,0,0b01100,0b01100,0],
        '.': [0,0,0,0,0,0b01100,0b01100],
        '+': [0,0b00100,0b00100,0b11111,0b00100,0b00100,0],
        '-': [0,0,0,0b11111,0,0,0],
    }
    x0 = cx - (len(text) * 6 * scale) // 2
    for i, ch in enumerate(text.upper()):
        if ch not in font: ch = '?'
        if ch == '?' or ch not in font: continue
        rows = font[ch]
        for row_idx in range(7):
            for col in range(5):
                if rows[row_idx] >> (4 - col) & 1:
                    sx = x0 + i * 6 * scale + col * scale
                    sy = cy - 3 * scale + row_idx * scale
                    for dy in range(scale):
                        for dx in range(scale):
                            px = sx + dx
                            py = sy + dy
                            if 0 <= px < w and 0 <= py < h:
                                pixels[py * w + px] = color

def make_tab_icon(filename, bg_color, fg_color, label):
    w, h = 81, 81
    pixels = [(bg_color[0], bg_color[1], bg_color[2], 255) for _ in range(w * h)]

    # 圆角模拟：填充中间区域
    margin = 10
    fill_rect(pixels, w, margin, margin, w - margin, h - margin, (bg_color[0], bg_color[1], bg_color[2], 255))

    # 白色圆形图标区
    cx, cy = w // 2, h // 2 - 6
    r = 20
    for y in range(h):
        for x in range(w):
            if (x - cx) ** 2 + (y - cy) ** 2 <= r ** 2:
                pixels[y * w + x] = (255, 255, 255, 255)

    # 文字
    draw_text_bmp(pixels, w, h, label[0:2], cx, cy + 2, fg_color, 2)
    # 底部小字
    draw_text_bmp(pixels, w, h, label, cx, h - 12, (180, 180, 180), 1)

    png = create_png(w, h, pixels)
    with open(filename, 'wb') as f:
        f.write(png)
    print(f'Created: {filename}')

def make_banner(filename, bg_rgb, icon_text, title, subtitle):
    w, h = 750, 300
    pixels = [(bg_rgb[0], bg_rgb[1], bg_rgb[2], 255) for _ in range(w * h)]

    # 圆形装饰
    for y in range(h):
        for x in range(w):
            dx, dy = x - 180, y - 150
            if dx * dx + dy * dy < 80 * 80:
                r, g, b = bg_rgb
                pixels[y * w + x] = (min(r + 30, 255), min(g + 30, 255), min(b + 30, 255), 120)

    # 大文字
    draw_text_bmp(pixels, w, h, icon_text, 100, 110, (255, 255, 255), 8)
    draw_text_bmp(pixels, w, h, title, 100, 180, (255, 255, 255), 3)
    draw_text_bmp(pixels, w, h, subtitle, 100, 210, (220, 255, 220), 2)

    png = create_png(w, h, pixels)
    with open(filename, 'wb') as f:
        f.write(png)
    print(f'Created: {filename}')

os.chdir(os.path.dirname(os.path.abspath(__file__)))

# Tab 图标
make_tab_icon('tab-home.png', (74, 140, 63), (60, 60, 60), 'HOME')
make_tab_icon('tab-home-active.png', (74, 140, 63), (30, 80, 30), 'HOME')
make_tab_icon('tab-plot.png', (100, 140, 100), (60, 60, 60), 'PLOT')
make_tab_icon('tab-plot-active.png', (100, 140, 100), (30, 80, 30), 'PLOT')
make_tab_icon('tab-me.png', (120, 140, 120), (60, 60, 60), 'ME')
make_tab_icon('tab-me-active.png', (120, 140, 120), (30, 80, 30), 'ME')

# Banner
make_banner('banner1.png', (74, 140, 63), '🌾', 'ZHONGJIE FARM', '数字化农田管理平台')
make_banner('banner2.png', (60, 120, 80), '🌱', 'CROP MONITOR', '实时环境仿真监测')
make_banner('banner3.png', (100, 150, 70), '📊', 'DATA DASHBOARD', '科学种植决策支持')

print('\nAll icons generated!')
