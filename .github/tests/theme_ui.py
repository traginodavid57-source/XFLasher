"""Run only on a fresh test emulator. No partition or terminal actions."""
import re
import subprocess
import time
from pathlib import Path
import xml.etree.ElementTree as ET

PKG = 'com.xflasher.app'
SHOTS = Path('shots')


def adb(*args):
    return subprocess.check_output(['adb', *map(str, args)], timeout=40)


def shell(*args):
    return adb('shell', *args)


def shot(name):
    time.sleep(1)
    (SHOTS / (name + '.png')).write_bytes(adb('exec-out', 'screencap', '-p'))


def nodes():
    shell('uiautomator', 'dump', '/sdcard/ui.xml')
    xml = adb('exec-out', 'cat', '/sdcard/ui.xml')
    (SHOTS / 'last.xml').write_bytes(xml)
    return ET.fromstring(xml).iter('node')


def locate(label):
    for n in nodes():
        if label in (n.get('text'), n.get('content-desc')):
            x, y, r, b = map(int, re.findall(r'\d+', n.get('bounds')))
            if r > x and b > y:
                return (x+r)//2, (y+b)//2
    raise ValueError(label)


def tap(label):
    shell('input', 'tap', *locate(label))
    time.sleep(1)


def launch():
    shell('am', 'start', '-W', '-n', PKG + '/.MainActivity')
    time.sleep(3)


def prefs():
    data = shell('run-as', PKG, 'cat', 'shared_prefs/xflasher_prefs.xml')
    return {n.get('name'): n.get('value', n.text) for n in ET.fromstring(data)}


def tab(index):
    shell('input', 'tap', 102 + index * 129, 1420)
    time.sleep(1)


def check():
    launch()
    shot('home')
    for i, label in enumerate(['flash', 'backup', 'about', 'settings'], 1):
        tab(i)
        shot(label)
    tap('Material 3')
    shot('material')
    assert prefs()['liquid_glass'] == 'false'
    tap('Liquid Glass')
    assert prefs()['liquid_glass'] == 'true'
    tap('Terminal font size')
    size = prefs()['terminal_font_size']
    shell('am', 'force-stop', PKG)
    launch()
    tab(4)
    assert prefs()['terminal_font_size'] == size
    shell('settings', 'put', 'system', 'accelerometer_rotation', 0)
    shell('settings', 'put', 'system', 'user_rotation', 1)
    time.sleep(2)
    shot('landscape')
    shell('settings', 'put', 'system', 'user_rotation', 0)
    time.sleep(2)
    shot('portrait')
    tap('Language')
    tap('Bahasa Indonesia')
    shot('indonesian')
    assert prefs()['app_language'] == 'id'
    locate('Tampilan')


assert shell('getprop', 'ro.kernel.qemu').strip() == b'1'
shell('wm', 'size', '720x1600')
shell('wm', 'density', '320')
shell('cmd', 'uimode', 'night', 'yes')
adb('install', '-r', 'app/build/outputs/apk/debug/app-debug.apk')
try:
    check()
finally:
    shot('last')
    (SHOTS / 'crash.txt').write_bytes(adb('logcat', '-d', '-b', 'crash'))
    (SHOTS / 'memory.txt').write_bytes(shell('dumpsys', 'meminfo', PKG))
