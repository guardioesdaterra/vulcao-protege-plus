"""Teste funcional do APK de teste no emulador Android 9. Usa consultas DNS normais."""
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET
from pathlib import Path

out = Path(sys.argv[1])


def adb(*args):
    return subprocess.check_output(['adb', *args], timeout=25).decode(errors='replace')


def nodes():
    # Evita ler o XML anterior quando a tela troca durante o snapshot.
    path = '/sdcard/protege-ui.xml'
    for _ in range(3):
        adb('shell', 'rm', '-f', path)
        status = adb('shell', 'uiautomator', 'dump', path)
        if 'UI hierchary dumped' in status or 'UI hierarchy dumped' in status:
            xml = adb('shell', 'cat', path)
            (out / 'last-screen.xml').write_text(xml)
            return list(ET.fromstring(xml).iter('node'))
        time.sleep(.4)
    return []


def visible(needle):
    return any(needle in node.get('text', '') for node in nodes())


def blocked_count():
    for n in nodes():
        found = re.search(r'(\d+) bloqueadas', n.get('text', ''))
        if found: return int(found.group(1))
    return None


def wait(test, explanation):
    for _ in range(12):
        if test():
            return
        time.sleep(.6)
    raise AssertionError(explanation)


def button(label, field='text'):
    for node in nodes():
        if label in node.get(field, ''):
            left, top, right, bottom = map(int, re.findall(r'\d+', node.get('bounds')))
            if right > left and bottom > top:
                adb('shell', 'input', 'tap', str((left+right)//2), str((top+bottom)//2))
                return
    raise AssertionError(f'Controle não encontrado: {label}')


def checked(label):
    return next((n.get('checked') for n in nodes() if n.get('class') == 'android.widget.Switch'
                 and n.get('text', '').startswith(label)), None)


def has_tunnel():
    return '10.0.0.2/32' in adb('shell', 'ip', '-o', 'addr', 'show')


def snap(name):
    path = out / f'{name}.png'
    path.write_bytes(subprocess.check_output(['adb','exec-out','screencap','-p'], timeout=15))


def probe(host):
    report = adb('shell', 'am', 'instrument', '-w', '-e', 'domain', host, 'org.vulcao.probe/.DnsProbe')
    match = re.search(r'rcode=(\d+) answers=(\d+)', report)
    if not match:
        raise AssertionError(report)
    result = tuple(map(int, match.groups()))
    print(f'{host}: DNS {result}', flush=True)
    return result


def find_or_scroll(needle):
    for _ in range(4):
        if visible(needle): return
        adb('shell', 'input', 'swipe', '340', '1090', '340', '570', '450')
    raise AssertionError(f'Texto não encontrado: {needle}')


adb('shell', 'am', 'start', '-n', 'org.vulcao.protege/.MainActivity')
wait(lambda: visible('Proteções desligadas'), 'Tela inicial desligada')
assert not has_tunnel()
snap('01-desligado')
button('Ligar filtro')
wait(lambda: any('android:id/button1' == n.get('resource-id') for n in nodes()), 'Pedido de VPN do Android')
button('android:id/button2', 'resource-id')
wait(lambda: visible('Proteções desligadas'), 'Cancelar consentimento deixou o filtro desligado')
assert not has_tunnel()
button('Ligar filtro')
wait(lambda: any('android:id/button1' == n.get('resource-id') for n in nodes()), 'Pedido de VPN do Android')
button('android:id/button1', 'resource-id')
wait(has_tunnel, 'Interface TUN do Android não abriu')
wait(lambda: visible('Ligado · VPN local'), 'O app não reconheceu o túnel ativo')
assert probe('ads.doubleclick.net') == (3,0)
assert probe('google-analytics.com') == (3,0)
example = probe('example.org')
assert example[0] in (0,2) and (example[0] != 0 or example[1] > 0)
wait(lambda: (blocked_count() or 0) >= 2, 'O contador não refletiu os dois bloqueios')
snap('02-ligado')
time.sleep(.6)
snap('02b-ligado-movimento')
find_or_scroll('Ajustes do filtro')
button('Ajustes do filtro')
find_or_scroll('Bloquear rastreadores')
wait(lambda: checked('Bloquear rastreadores') == 'true', 'Lista de rastreadores deveria iniciar ligada')
button('Bloquear rastreadores')
wait(lambda: checked('Bloquear rastreadores') == 'false', 'Desligar rastreadores não mudou a opção')
find_or_scroll('Retomar após reiniciar')
wait(lambda: checked('Retomar após reiniciar') == 'false', 'Retomada deveria iniciar desativada')
assert has_tunnel()
assert probe('google-analytics.com')[0] in (0,2)
assert probe('ads.doubleclick.net') == (3,0)
snap('03-ajustes')
for _ in range(3):
    if visible('Desligar filtro'): break
    adb('shell','input','swipe','340','480','340','1070','420')
button('Desligar filtro')
wait(lambda: not has_tunnel(), 'Interface TUN permaneceu após desligar')
wait(lambda: visible('Ligar filtro'), 'App não voltou para desligado')
print('VPN: o Android removeu a interface TUN após desligar.', flush=True)
adb('shell','cmd','notification','allow_listener','org.vulcao.protege/.monitor.ScamNotificationListener')
adb('shell','am','force-stop','org.vulcao.protege')
adb('shell','am','start','-n','org.vulcao.protege/.MainActivity')
adb('shell','input','swipe','340','440','340','1110','480')
wait(lambda: visible('Só os alertas de golpe estão ativos.'), 'Estado dos alertas separados não apareceu')
assert not has_tunnel()
snap('04-so-alertas')
print('VPN: cancelamento, abertura, bloqueios e encerramento conferidos.', flush=True)
print('Resolvedor externo respondeu normalmente.' if example[0] == 0 else 'Resolvedor externo devolveu falha; SERVFAIL confirmado.', flush=True)
