"""生成4组双色Tab图标"""
import struct, zlib, os

def solid(w,h,r,g,b):
    raw=b''
    for y in range(h):
        raw+=b'\x00'
        for x in range(w):
            raw+=struct.pack('BBBB',r,g,b,255)
    def ch(t,d): c=t+d; return struct.pack('>I',len(d))+c+struct.pack('>I',zlib.crc32(c)&0xffffffff)
    ih=ch(b'IHDR',struct.pack('>IIBBBBB',w,h,8,2,0,0,0))
    id=ch(b'IDAT',zlib.compress(raw))
    ie=ch(b'IEND',b'')
    return b'\x89PNG\r\n\x1a\n'+ih+id+ie

def circle_icon(w,h,fill_r,fill_g,fill_b,bg_r,bg_g,bg_b):
    cx,cy,r=w//2,h//2,min(w,h)//2-4
    raw=b''
    for y in range(h):
        raw+=b'\x00'
        for x in range(w):
            if (x-cx)**2+(y-cy)**2<=r*r:
                raw+=struct.pack('BBBB',fill_r,fill_g,fill_b,255)
            else:
                raw+=struct.pack('BBBB',bg_r,bg_g,bg_b,255)
    def ch(t,d): c=t+d; return struct.pack('>I',len(d))+c+struct.pack('>I',zlib.crc32(c)&0xffffffff)
    ih=ch(b'IHDR',struct.pack('>IIBBBBB',w,h,8,2,0,0,0))
    id=ch(b'IDAT',zlib.compress(raw))
    ie=ch(b'IEND',b'')
    return b'\x89PNG\r\n\x1a\n'+ih+id+ie

os.chdir(os.path.dirname(os.path.abspath(__file__)))

# 首页: 绿色圆形  /  灰色圆(未选中)
open('tab-home.png','wb').write(solid(81,81,180,180,180))
open('tab-home-active.png','wb').write(circle_icon(81,81,255,255,255,74,140,63))

# 地块: 棕色方形
def rect_icon(w,h,r1,g1,b1,r2,g2,b2):
    raw=b''
    m=18
    for y in range(h):
        raw+=b'\x00'
        for x in range(w):
            if m<x<w-m and m<y<h-m:
                raw+=struct.pack('BBBB',r1,g1,b1,255)
            else:
                raw+=struct.pack('BBBB',r2,g2,b2,255)
    def ch(t,d): c=t+d; return struct.pack('>I',len(d))+c+struct.pack('>I',zlib.crc32(c)&0xffffffff)
    ih=ch(b'IHDR',struct.pack('>IIBBBBB',w,h,8,2,0,0,0))
    id=ch(b'IDAT',zlib.compress(raw))
    ie=ch(b'IEND',b'')
    return b'\x89PNG\r\n\x1a\n'+ih+id+ie

open('tab-plot.png','wb').write(solid(81,81,180,180,180))
open('tab-plot-active.png','wb').write(rect_icon(81,81,255,255,255,139,119,67))

# 农技助手: 蓝色菱形
def diamond_icon(w,h,r1,g1,b1,r2,g2,b2):
    cx,cy=w//2,h//2;s=16
    raw=b''
    for y in range(h):
        raw+=b'\x00'
        for x in range(w):
            if abs(x-cx)+abs(y-cy)<s:
                raw+=struct.pack('BBBB',r1,g1,b1,255)
            else:
                raw+=struct.pack('BBBB',r2,g2,b2,255)
    def ch(t,d): c=t+d; return struct.pack('>I',len(d))+c+struct.pack('>I',zlib.crc32(c)&0xffffffff)
    ih=ch(b'IHDR',struct.pack('>IIBBBBB',w,h,8,2,0,0,0))
    id=ch(b'IDAT',zlib.compress(raw))
    ie=ch(b'IEND',b'')
    return b'\x89PNG\r\n\x1a\n'+ih+id+ie

open('tab-chat.png','wb').write(solid(81,81,180,180,180))
open('tab-chat-active.png','wb').write(diamond_icon(81,81,255,255,255,66,133,244))

# 我的: 深灰
open('tab-me.png','wb').write(solid(81,81,180,180,180))
open('tab-me-active.png','wb').write(circle_icon(81,81,255,255,255,80,80,80))

print('8 icons done')
