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
    for _ in range(3):
        shell('uiautomator', 'dump', '/sdcard/ui.xml')
        xml = adb('exec-out', 'cat', '/sdcard/ui.xml')
        (SHOTS / 'last.xml').write_bytes(xml)
        found = list(ET.fromstring(xml).iter('node'))
        # Dismiss emulator ANR dialogs (e.g. Quickstep), never one about XFLasher.
        hung = [n.get('text') for n in found
                if n.get('package') == 'android' and "isn't responding" in n.get('text', '')]
        wait = [n for n in found if n.get('package') == 'android' and n.get('text') == 'Wait']
        if not hung or not wait or any('XFLasher' in t for t in hung):
            break
        x, y, r, b = map(int, re.findall(r'\d+', wait[0].get('bounds')))
        shell('input', 'tap', (x+r)//2, (y+b)//2)
        time.sleep(3)
    return found


def locate(label, *, scroll=False):
    for n in nodes():
        if label in (n.get('text'), n.get('content-desc')):
            x, y, r, b = map(int, re.findall(r'\d+', n.get('bounds')))
            if r > x and b > y and (not scroll or 110 < (y+b)//2 < 1300):
                return (x+r)//2, (y+b)//2
    raise ValueError(label)


def tap(label, *, scroll=False):
    for attempt in range(5):
        try:
            x, y = locate(label, scroll=scroll)
            break
        except ValueError:
            if not scroll or attempt == 4:
                raise
            shell('input', 'swipe', 350, 1190, 350, 640, 500)
            time.sleep(1)
    shell('input', 'tap', x, y)
    time.sleep(1)


def tap_choice(label, options):
    try:
        tap(label)
    except ValueError:
        if label != options[-1]:
            raise
        # Some emulator windows clip the last sheet row in UIAutomator.
        x, first = locate(options[0])
        _, second = locate(options[1])
        shell('input', 'tap', x, second + (second - first))
        time.sleep(1)


def launch():
    shell('am', 'start', '-W', '-n', PKG + '/.MainActivity')
    time.sleep(3)


def prefs():
    data = shell('run-as', PKG, 'cat', 'shared_prefs/xflasher_prefs.xml')
    return {n.get('name'): n.get('value', n.text) for n in ET.fromstring(data)}


def tab(index):
    labels = (
        ('Home', 'Beranda', 'Início'), ('Flash',), ('Backup',),
        ('Tools', 'Alat', 'Ferramentas'), ('About', 'Tentang', 'Sobre'), ('Settings', 'Setelan', 'Ajustes'),
    )
    for node in nodes():
        if node.get('content-desc') in labels[index]:
            left, top, right, bottom = map(int, re.findall(r'\d+', node.get('bounds')))
            if right > left and bottom > top and top > 1200:
                shell('input', 'tap', (left + right) // 2, (top + bottom) // 2)
                time.sleep(1)
                return
    # On some API levels UIAutomator clips overlay bounds at the scroll viewport.
    shell('input', 'tap', 96 + index * 105, 1420)
    time.sleep(1)


def check_wallpaper():
    # Seed MediaStore with a non-sensitive screenshot from this disposable emulator.
    fixture = '/sdcard/Pictures/theme-test.png'
    adb('push', SHOTS / 'home.png', fixture)
    shell('am', 'broadcast', '-a', 'android.intent.action.MEDIA_SCANNER_SCAN_FILE',
          '-d', 'file://' + fixture)
    time.sleep(2)
    tap('Choose image', scroll=True)
    shot('wallpaper-source')
    tap('Custom background')
    shot('picker')
    for n in nodes():
        if n.get('package') == PKG:
            continue
        if (n.get('text') == 'theme-test.png'
                or n.get('resource-id').endswith(('/icon_thumbnail', '/image_thumbnail'))
                or 'photo taken' in n.get('content-desc', '').lower()):
            x, y, r, b = map(int, re.findall(r'\d+', n.get('bounds')))
            shell('input', 'tap', (x+r)//2, (y+b)//2)
            break
    else:
        raise AssertionError('Test image missing from native picker')
    time.sleep(2)
    assert b'wallpaper' in shell('run-as', PKG, 'ls', 'files')
    shell('input', 'swipe', 350, 1190, 350, 430, 500)
    shot('preview')
    sliders = [n for n in nodes() if n.get('class') == 'android.widget.SeekBar'
               and n.get('content-desc') != 'Terminal font size']
    assert len(sliders) == 2
    for index, n in enumerate(sliders):
        x, y, r, b = map(int, re.findall(r'\d+', n.get('bounds')))
        assert 100 < (y+b)//2 < 1300
        center = (y+b)//2
        if index == 0:
            # Start on the catalog thumb at the default dim level.
            shell('input', 'swipe', x+int((r-x)*0.55/0.9), center, x+(r-x)//4, center, 400)
        else:
            # The catalog track uses a tap to jump to a new value.
            shell('input', 'tap', x+(r-x)//4, center)
        time.sleep(1)
    shot('blur')
    saved = prefs()
    assert 0.15 < float(saved['wallpaper_dim']) < 0.30, saved
    assert 5 < float(saved['wallpaper_blur']) < 7, saved
    tab(0)
    shot('wallpaper-home')
    tab(5)
    shell('am', 'force-stop', PKG)
    launch()
    shot('wallpaper-restart')
    for key in ('wallpaper_dim', 'wallpaper_blur'):
        assert prefs()[key] == saved[key]
    tab(5)
    tap('Reset', scroll=True)
    assert float(prefs()['wallpaper_blur']) == 0
    assert float(prefs()['wallpaper_dim']) == 0.55
    shell('input', 'swipe', 330, 320, 330, 1350, 400)
    time.sleep(1)
    for theme in ('MATERIAL', 'MIUIX', 'GLASS'):
        switch_theme(theme)
        if theme == 'MIUIX':
            tap('Glass effects')
            assert prefs()['liquid_glass'] == 'true'
        for index in ((0, 2, 1) if theme != 'GLASS' else (0,)):
            if theme != 'GLASS':
                select_navigation(theme, index, 'wallpaper-')
            else:
                shot('wallpaper-nav-GLASS')
            landscape(f'wallpaper-{theme}-{index}')
        if theme == 'MIUIX':
            tap('Glass effects')
    tap('Remove', scroll=True)
    assert b'wallpaper' not in shell('run-as', PKG, 'ls', 'files')
    shot('wallpaper-removed')


def set_font(key):
    _, y = locate('Terminal font size')
    font = next(n for n in nodes() if n.get('class') == 'android.widget.SeekBar'
                and int(re.findall(r'\d+', n.get('bounds'))[1]) >= y)
    left, top, right, bottom = map(int, re.findall(r'\d+', font.get('bounds')))
    shell('input', 'tap', (left + right) // 2, (top + bottom) // 2)
    time.sleep(1)
    size = int(prefs()['terminal_font_size'])
    assert 16 <= size <= 18, size
    locate(f'{size}sp')
    shot(f'font-preview-{key}')
    return size


NAVIGATION = {
    'MIUIX': ('nav_miuix', ('HyperOS 3', 'HyperOS 4', 'Liquid Glass'),
              ('HYPEROS_3', 'HYPEROS_4', 'GLASS')),
    'MATERIAL': ('nav_material', ('Material You', 'Material 3 Expressive', 'Liquid Glass'),
                 ('MATERIAL_YOU', 'EXPRESSIVE', 'GLASS')),
}


def switch_theme(theme):
    styles = {'GLASS': 'Liquid Glass', 'MIUIX': 'Miuix (HyperOS)', 'MATERIAL': 'Material 3'}
    tap('Interface style')
    tap_choice(styles[theme], tuple(styles.values()))
    assert prefs()['ui_style'] == theme
    if theme in NAVIGATION:
        pref, labels, values = NAVIGATION[theme]
        locate(labels[values.index(prefs()[pref])])


def landscape(name):
    shell('settings', 'put', 'system', 'accelerometer_rotation', 0)
    shell('settings', 'put', 'system', 'user_rotation', 1)
    try:
        time.sleep(2)
        shot(name + '-landscape')
        locate('Appearance')
    finally:
        shell('settings', 'put', 'system', 'user_rotation', 0)
        time.sleep(2)


def select_navigation(theme, index, prefix=''):
    pref, labels, values = NAVIGATION[theme]
    tap('Navigation bar style')
    shot(f'{prefix}nav-menu-{theme}-{index}')
    tap_choice(labels[index], labels)
    assert prefs()[pref] == values[index], prefs()
    locate('Appearance')
    shot(f'{prefix}nav-{theme}-{values[index]}')


def check_hyperos_drag():
    # Follow the bar from Settings to About and back, without opening any root tools.
    targets = {}
    for node in nodes():
        label = node.get('content-desc')
        if label in ('About', 'Settings'):
            x, y, r, b = map(int, re.findall(r'\d+', node.get('bounds')))
            if y > 1200 and r > x and b > y:
                targets[label] = ((x+r)//2, (y+b)//2)
    for start, end, title in (('Settings', 'About', 'About XFLasher'),
                              ('About', 'Settings', 'Appearance')):
        shell('input', 'swipe', *targets[start], *targets[end], 700)
        time.sleep(1)
        locate(title)
        shot('drag-' + end)


def check_navigation(theme):
    if theme == 'GLASS':
        assert all(n.get('text') != 'Navigation bar style' for n in nodes())
        return
    pref, labels, values = NAVIGATION[theme]
    assert prefs().get(pref, values[0]) == values[0]
    for index in (0, 2, 1):
        select_navigation(theme, index)
        if int(shell('getprop', 'ro.build.version.sdk')) >= 35:
            landscape(f'nav-{theme}-{index}')
            if theme == 'MIUIX' and index == 1:
                check_hyperos_drag()


def check():
    launch()
    shot('home')
    locate('Home')
    locate('Kernel')
    tab(3)
    locate('Experimental tools')
    tap('I understand')
    locate('Search tools')
    shot('tools')
    tab(0)
    for i, title in enumerate(['Flash', 'Backup & restore', 'Tools', 'About XFLasher', 'Appearance'], 1):
        tab(i)
        shot(['home', 'flash', 'backup', 'tools', 'about', 'settings'][i])
        locate(title)
    for style, key, mode, value in (
        ('Material 3', 'MATERIAL', 'Light', 'LIGHT'),
        ('Miuix (HyperOS)', 'MIUIX', 'Dark', 'DARK'),
        ('Liquid Glass', 'GLASS', 'System default', 'AUTO'),
    ):
        tap('Interface style')
        shot(f'menu-{key}')
        tap_choice(style, ("Liquid Glass", "Miuix (HyperOS)", "Material 3"))
        assert prefs()['ui_style'] == key, prefs()
        tap('Color mode')
        tap_choice(mode, ("System default", "Light", "Dark"))
        assert prefs()['color_mode'] == value, prefs()
        shot(key)
        check_navigation(key)
        for i, title in enumerate(['Home', 'Flash', 'Backup & restore', 'Tools', 'About XFLasher', 'Appearance']):
            tab(i)
            locate(title)
            shot(f'{key}-{i}')
        if key != 'GLASS':
            set_font(key)
        if key == 'MIUIX':
            tap('Glass effects')
            assert prefs()['liquid_glass'] == 'false'
        if key == 'GLASS':
            assert all(node.get('text') != 'Glass effects' for node in nodes())
    assert prefs()['nav_miuix'] == 'HYPEROS_4'
    assert prefs()['nav_material'] == 'EXPRESSIVE'
    size = set_font('GLASS')
    expected = {'liquid_glass': 'false', 'terminal_font_size': str(size),
                'ui_style': 'GLASS', 'color_mode': 'AUTO',
                'nav_miuix': 'HYPEROS_4', 'nav_material': 'EXPRESSIVE'}
    for label, key, default in (
        ('Keep screen on while flashing', 'keep_screen_on', True),
        ('Terminal animation', 'enable_anim', True),
        ('Vibrate when flash completes', 'vibrate_done', True),
        ('Save log', 'save_log_file', True),
        ('Back up before .img flash', 'auto_backup', False),
        ('Check partition and .img size', 'check_size', True),
        ('Reboot after successful flash', 'auto_reboot', False),
    ):
        tap(label, scroll=True)
        expected[key] = str(not default).lower()
        assert prefs()[key] == expected[key], (label, prefs())
        if key == 'auto_reboot':
            tap(label, scroll=True)
            expected[key] = 'false'
    shot('advanced')
    shell('am', 'force-stop', PKG)
    launch()
    tab(5)
    assert expected.items() <= prefs().items(), prefs()
    locate(f'{size}sp')
    shell('settings', 'put', 'system', 'accelerometer_rotation', 0)
    shell('settings', 'put', 'system', 'user_rotation', 1)
    time.sleep(2)
    shot('landscape')
    shell('settings', 'put', 'system', 'user_rotation', 0)
    time.sleep(2)
    shot('portrait')
    for label, language, tag, title in (
        ('Language', 'Bahasa Indonesia', 'id', 'Tampilan'),
        ('Bahasa', 'Português (Brasil)', 'pt-BR', 'Aparência'),
        ('Idioma', 'English', 'en', 'Appearance'),
    ):
        tap(label, scroll=True)
        shot(f'language-menu-{tag}')
        tap(language)
        time.sleep(2)
        shell('input', 'swipe', 330, 320, 330, 1200, 400)
        shot(tag)
        assert prefs()['app_language'] == tag, prefs()
        locate(title)
        if tag == 'pt-BR':
            shell('am', 'force-stop', PKG)
            launch()
            shot('home-pt')
            tab(5)
            locate(title)


if not any(shell('getprop', prop).strip() == b'1' for prop in ('ro.kernel.qemu', 'ro.boot.qemu')):
    raise RuntimeError('Refusing to run outside an Android emulator')
shell('wm', 'size', '720x1600')
shell('wm', 'density', '320')
shell('cmd', 'uimode', 'night', 'yes')
adb('install', '-r', 'app/build/outputs/apk/debug/app-debug.apk')
try:
    check()
    if int(shell('getprop', 'ro.build.version.sdk')) >= 35:
        check_wallpaper()
finally:
    shot('last')
    (SHOTS / 'crash.txt').write_bytes(adb('logcat', '-d', '-b', 'crash'))
    (SHOTS / 'memory.txt').write_bytes(shell('dumpsys', 'meminfo', PKG))
    logs = adb('logcat', '-d', '-b', 'main', '-b', 'system', '-t', '1500')
    (SHOTS / 'rendering.txt').write_bytes(b'\n'.join(
        line for line in logs.splitlines()
        if any(key in line for key in (b'ANR in ' + PKG.encode(), b'AndroidRuntime', b'HWUI', b'RenderThread'))
    ))
