#!/usr/bin/env python3
"""বাংলা Markdown পাতাগুলি থেকে এক ফাইলের অফলাইন বই বানান (অ্যাপ চালাতে লাগে না)।
রক্ষণাবেক্ষণ: npm ci; ব্যক্তিগত Python venv-এ pip install markdown-it-py==4.0.0;
তারপর প্রকল্পের মূলে python scripts/export-guide.py। পাঠকের কিছু ইনস্টল করতে হয় না।
"""
from base64 import b64encode
from html import escape
from pathlib import Path
from urllib.parse import urlsplit

from markdown_it import MarkdownIt

ROOT = Path(__file__).resolve().parents[1]
DOCS = ROOT / 'docs'
OUT = DOCS / 'FruitPop-Guide.bn.html'
FONT = ROOT / 'node_modules/@fontsource/noto-sans-bengali'
PAGES = [ROOT / 'README.md', *(DOCS / name for name in (
    'setup-local.bn.md', 'user-guide.bn.md', 'local-month.bn.md', 'backup-restore.bn.md',
    'studio.md', 'verification.md', 'setup-vps.bn.md', 'integrations.md', 'staging.bn.md', 'backend-architecture.bn.md',
))]
ANCHORS = {path: f'chapter-{i}' for i, path in enumerate(PAGES)}
CSS = '''
*{box-sizing:border-box}html{background:#f4f6f2;color:#182b28;font:17px/1.8 Guide,"Nirmala UI",sans-serif}
body{margin:0}header,main,footer{max-width:62rem;margin:auto;padding:1rem clamp(.8rem,3vw,2.75rem)}
header{padding-top:2.5rem}h1,h2,h3,h4{line-height:1.45;color:#193f32}h1{font-size:clamp(2rem,5vw,3.1rem);margin:.3em 0}
h2{font-size:clamp(1.55rem,4vw,2.05rem);margin:0 0 1rem}h3{margin-top:2rem}a{color:#075e48;text-underline-offset:3px}
a:focus-visible{outline:3px solid #b25415;outline-offset:3px}.kicker,.small{color:#426357;font-size:.91rem}
nav,article{background:#fff;border:1px solid #cddad1;border-radius:.8rem;padding:clamp(.85rem,3vw,2.1rem);margin-bottom:1.5rem}
nav ul{list-style:none;padding:0;display:grid;grid-template-columns:repeat(auto-fit,minmax(min(100%,20rem),1fr));gap:.6rem 1rem}
nav a{display:block}p,li{overflow-wrap:anywhere}ol,ul{padding-left:1.6rem}li+li{margin-top:.25rem}
code,pre{font-family:ui-monospace,Consolas,Guide,monospace;font-size:.88em}code{background:#eef3ef;padding:.08em .25em;border-radius:.2rem;overflow-wrap:anywhere}
pre{background:#172e29;color:#f1faf5;border-radius:.45rem;padding:.9rem;overflow:auto;line-height:1.55}pre code{background:none;padding:0;color:inherit;font-size:1em}
.table-wrap{max-width:100%;overflow:auto}table{border-collapse:collapse;width:100%;font-size:.95em}td,th{padding:.55em .7em;border:1px solid #d0dcd5;text-align:left;vertical-align:top}
th{background:#edf4ee}tbody tr:nth-child(even){background:#f8faf7}th,td{overflow-wrap:anywhere}article>h2{border-bottom:2px solid #89ab98;padding-bottom:.5rem}
.pager{border-top:1px solid #d0dcd5;padding-top:1rem;margin-top:2rem;display:flex;justify-content:space-between;gap:1rem}footer{font-size:.9rem;color:#426357}
@media(max-width:44rem){html{font-size:16px}header,main,footer{padding-inline:.6rem}article{border-radius:.45rem}.table-wrap table{min-width:34rem}}
@media print{@page{margin:16mm}html{background:white;font-size:10pt}header,main,footer{padding:0;max-width:none}article{break-before:page;border:0;padding:0}nav{border:0;padding:0}
nav ul{display:block}h2,h3,h4{break-after:avoid}.pager,.screen{display:none}tr{break-inside:avoid}thead{display:table-header-group}pre{white-space:pre-wrap;overflow-wrap:anywhere;overflow:visible;color:black;background:#f2f4f2}.table-wrap{overflow:visible}.table-wrap table{min-width:0}a{color:inherit}}
'''


def render():
    if set(PAGES[1:]) != set(DOCS.glob('*.md')):
        raise ValueError('নতুন নির্দেশিকাটিও PAGES-এর সূচিতে যোগ করুন।')
    md = MarkdownIt('commonmark', {'html': False}).enable('table')
    titles, chapters = [], []
    for i, path in enumerate(PAGES):
        source = path.read_text(encoding='utf-8')
        titles.append(escape(source.splitlines()[0].removeprefix('# ')))
        tokens = md.parse(source)
        for token in tokens:
            if token.type in ('heading_open', 'heading_close'):
                token.tag = f'h{int(token.tag[1:]) + 1}'
            for child in token.children or []:
                if child.type != 'link_open':
                    continue
                href = child.attrGet('href')
                if urlsplit(href).scheme == 'https':
                    continue
                target = (path.parent / href).resolve()
                if target == OUT:
                    child.attrSet('href', '#contents')
                elif target in ANCHORS:
                    child.attrSet('href', '#' + ANCHORS[target])
                else:
                    raise ValueError(f'{path.name}: অচেনা লিংক: {href}')
        body = md.renderer.render(tokens, md.options, {}).replace('<table>', '<div class="table-wrap"><table>').replace('</table>', '</table></div>')
        following = f'<a href="#{ANCHORS[PAGES[i + 1]]}">পরের অধ্যায় →</a>' if i + 1 < len(PAGES) else ''
        chapters.append(f'<article id="{ANCHORS[path]}">{body}<div class="pager"><a href="#contents">↑ সূচিতে ফিরুন</a>{following}</div></article>')
    toc = '\n'.join(f'<li><a href="#{ANCHORS[p]}">{title}</a></li>' for p, title in zip(PAGES, titles))
    faces = []
    for weight in (400, 700):
        glyphs = FONT / f'files/noto-sans-bengali-bengali-{weight}-normal.woff2'
        faces.append('@font-face{font-family:Guide;font-style:normal;font-weight:%d;src:url(data:font/woff2;base64,%s) format("woff2")}\n' % (weight, b64encode(glyphs.read_bytes()).decode('ascii')))
    return f'''<!doctype html>
<html lang="bn"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>FruitPop · স্থানীয় দোকানের বাংলা সহায়িকা</title>
<!-- scripts/export-guide.py দিয়ে Markdown থেকে তৈরি। মূল নির্দেশিকা সম্পাদনা করে আবার তৈরি করুন। -->
<style>{''.join(faces)}{CSS}</style></head><body>
<header><b class="kicker">FruitPop Market · বাংলা ব্যবহারপুস্তক</b><h1>নিজের কম্পিউটারে দোকানের প্রথম মাস</h1>
<p>প্রথমবার হলে <a href="#chapter-1">সফটওয়্যার বসানো</a> থেকে শুরু করুন। তারপর <a href="#chapter-2">একটি অর্ডার দিন</a>, <a href="#chapter-4">ব্যাকআপ নিন</a> ও <a href="#chapter-3">প্রতিদিনের ফল লিখুন</a>।</p>
<p class="small screen">এই ফাইলটি সংরক্ষণ করে ব্রাউজারে খুললেই পুরো বই পড়তে পারবেন। পড়তে ইন্টারনেট লাগে না; সফটওয়্যার নামাতে লাগে। Ctrl+F দিয়ে খুঁজুন, Ctrl+P দিয়ে ছাপান বা PDF করুন (Mac-এ ⌘+F / ⌘+P)।</p></header>
<main><nav id="contents" aria-label="অধ্যায়ের সূচি"><h2>কোথায় যাবেন</h2><ul>{toc}</ul></nav>{''.join(chapters)}</main>
<footer><details><summary>অন্তর্ভুক্ত বাংলা ফন্টের লাইসেন্স</summary><pre>{escape((FONT / 'LICENSE').read_text(encoding='utf-8'))}</pre></details></footer>
</body></html>
'''


if __name__ == '__main__':
    OUT.write_text(render(), encoding='utf-8')
    print(f'{len(PAGES)}টি নির্দেশিকার অফলাইন কপি: {OUT.relative_to(ROOT)}')
