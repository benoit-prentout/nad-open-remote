#!/usr/bin/env python3
"""Builds the web page, one self-contained file per language: text.json + style.css + demo.js -> docs/. Run it after any change here."""
import json, pathlib, re

HERE = pathlib.Path(__file__).parent
DOCS = HERE.parent / 'docs'
SITE = 'https://benoit-prentout.github.io/remote-for-nad-c338/'
REPO = 'https://github.com/benoit-prentout/remote-for-nad-c338'
TEXT = json.loads((HERE / 'text.json').read_text())
CSS = re.sub(r'\n', '', (HERE / 'style.css').read_text())
JS = (HERE / 'demo.js').read_text().strip()

tag = lambda c: 'zh-Hans' if c == 'zh' else c
path = lambda c: '' if c == 'en' else c + '/'
items = lambda v: '<ul>' + ''.join(f'<li>{i}</li>' for i in v) + '</ul>'


def digits():
    """-27.0 in the seven-segment cells of the app (same proportions and slant)."""
    h, i = 100, 6
    out, x = '', 0
    for n, on in enumerate(['g', 'abdeg', 'abc.', 'abcdef']):
        w = 37 if n == 0 else 50
        seg = dict(a=(i, 0, w - i, 0), b=(w, i, w, 47), c=(w, 53, w, h - i), d=(i, h, w - i, h), e=(0, 53, 0, h - i), f=(0, i, 0, 47), g=(i, 50, w - i, 50))
        if n == 0: seg = {'g': seg['g']}
        if n == 2: seg['.'] = (w + 9, h, w + 19, h)
        out += '<g>' + ''.join(
            f'<path data-s="{s}"{" class=l" if s in on else ""} d="M{x + a} {b}L{x + c} {e}"/>' for s, (a, b, c, e) in seg.items()) + '</g>'
        x += w + 27
    return f'<svg viewBox="0 -7 290 134" aria-hidden="true"><g transform="translate(14)skewX(-8)">{out}</g><text x="268" y="124" class="on">dB</text></svg>'


def amp():
    b = lambda id, label, pressed=None, name=None: (
        f'<button class="b" id="{id}"' + (f' aria-pressed="{pressed}"' if pressed else '') + (f' aria-label="{name}"' if name else '') + f'>{label}<i></i></button>')
    src = ''.join(f'<button aria-pressed="{str(s == "BLUETOOTH").lower()}"{" class=on" if s == "BLUETOOTH" else ""}>{s}</button>'
                  for s in 'STREAMING,BLUETOOTH,TV,PHONO,COAX 1,COAX 2,OPT 1,OPT 2'.split(','))
    return f'''<div class="amp" lang="en" translate="no">
<div class="head">{b('p', '', 'true', 'Power')}<b>Remote for <strong>C 338</strong></b>{b('e', 'BASS EQ', 'true')}{b('m', 'MUTE', 'false')}</div>
<div class="glass"><div class="tell" aria-hidden="true"><div id="tb" class="on">BASS EQ</div><div id="tm">MUTE</div><div id="tl">LIMIT</div></div>{digits()}<div class="src">{src}</div></div>
<div class="vol"><span>VOLUME</span>{b('dn', '−', None, 'Volume down')}<div id="k" role="slider" tabindex="0" aria-label="Volume" aria-valuemin="-80" aria-valuemax="-20" aria-valuenow="-27" aria-valuetext="-27 dB"></div>{b('up', '+', None, 'Volume up')}</div>
</div>'''


def page(c, t):
    up = '' if c == 'en' else '../'
    home = lambda o: (up + path(o)) or './'
    a = lambda url, text: f'<a href="{url}">{text}</a>'
    end, comma = ('。', '、') if c == 'zh' else ('.', ', ')
    app = {
        '@context': 'https://schema.org', '@type': 'SoftwareApplication', 'name': 'Remote for NAD C 338', 'alternateName': ['Remote for NAD amps', 'NAD Open Remote'],
        'description': t['description'], 'url': SITE + path(c), 'image': SITE + 'banner.jpg', 'applicationCategory': 'MultimediaApplication', 'operatingSystem': 'Android 8+',
        'downloadUrl': REPO + '/releases/latest', 'sameAs': REPO, 'license': 'https://www.gnu.org/licenses/gpl-3.0.html', 'isAccessibleForFree': True,
        'offers': {'@type': 'Offer', 'price': '0', 'priceCurrency': 'EUR'},
    }
    links = ''.join(f'<a href="{home(o)}" lang="{tag(o)}" hreflang="{tag(o)}"{" aria-current=page" if o == c else ""}>{x["name"]}</a>' for o, x in TEXT.items())
    finishes = ''.join(f'<label><input type="radio" name="f" id="f{i}"{" checked" if i == 0 else ""}>{n}</label>' for i, n in enumerate(t['finishes']))
    shots = ''.join(f'<img src="{up}screenshots/{f}.webp" width="560" height="1206" loading="lazy" decoding="async" alt="{x}">' for f, x in zip(['one-button-per-source', 'light', 'menu'], t['screens']))
    body = f'''<header class="bar"><img src="{up}icon.svg" width="40" height="40" alt="">Remote for NAD C 338<details><summary>{t['name']}</summary><div>{links}</div></details></header>
<main>
<div class="top"><h1>{t['headline']}</h1><p>{t['intro']}</p><p class="cta"><a class="go" href="{REPO}/releases/latest">{t['download']}</a><a class="go" href="{REPO}">★ GitHub</a></p><p class="note">{t['download_note']}</p></div>
{amp()}
<div class="under"><p>{t['demo']}</p><fieldset><legend>{t['finish']}</legend>{finishes}</fieldset></div>
<section><h2>{t['features_title']}</h2>{items(t['features'])}<div class="shots">{shots}</div></section>
<section><h2>{t['amp_title']}</h2><p>{t['amp']} {a(REPO + '/issues/new?template=amp-report.yml', t['amp_link'])}{end}</p></section>
<section><h2>{t['lost_title']}</h2>{items(t['lost'])}</section>
<section><h2>{t['star_title']}</h2><p>{t['star'].replace('<a>', f'<a href="{REPO}">')}</p></section>
<section><h2>{t['source_title']}</h2><p>{t['license']} {comma.join(a(REPO + p, x) for p, x in zip(['', '/blob/main/PROTOCOL.md', '/issues'], t['source_links']))}{end}</p></section>
<footer>{t['legal']}</footer>
</main>'''
    body = re.sub(r'\b(NAD )?C 3([23])8', lambda m: m.group().replace(' ', '&nbsp;'), body)
    alternates = ''.join(f'<link rel="alternate" hreflang="{tag(o)}" href="{SITE + path(o)}">\n' for o in TEXT)
    return f'''<!DOCTYPE html>
<html lang="{tag(c)}">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>{t['title']}</title>
<meta name="description" content="{t['description']}">
<meta name="theme-color" content="#2e2f33">
<link rel="canonical" href="{SITE + path(c)}">
{alternates}<link rel="alternate" hreflang="x-default" href="{SITE}">
<link rel="icon" href="{up}icon.svg">
<meta property="og:type" content="website">
<meta property="og:title" content="{t['title']}">
<meta property="og:description" content="{t['description']}">
<meta property="og:url" content="{SITE + path(c)}">
<meta property="og:image" content="{SITE}banner.jpg">
<meta name="twitter:card" content="summary_large_image">
<style>{CSS}</style>
<script type="application/ld+json">{json.dumps(app, ensure_ascii=False)}</script>
</head>
<body>
{body}
<script>{JS}</script>
</body>
</html>
'''


for c, t in TEXT.items():
    (DOCS / path(c)).mkdir(exist_ok=True)
    (DOCS / path(c) / 'index.html').write_text(page(c, t))
(DOCS / 'sitemap.xml').write_text('<?xml version="1.0" encoding="UTF-8"?>\n<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">\n'
                                 + ''.join(f'<url><loc>{SITE + path(c)}</loc></url>\n' for c in TEXT) + '</urlset>\n')
