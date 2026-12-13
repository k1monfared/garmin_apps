#!/usr/bin/env python3
"""Rewrite the download folds in docs/index.html from docs/models.json.

Run from the repo root: python3 docs/build_downloads.py
"""
import html, json, os

HERE = os.path.dirname(os.path.abspath(__file__))
RELEASE = 'https://github.com/k1monfared/garmin_apps/releases/download/metronome-v1/'
START, END = '<!-- downloads:start -->', '<!-- downloads:end -->'
TESTED = {'real watch': 'touch controls tested on a real watch'}


def link(f):
    href = ('downloads/' if f['host'] == 'repo' else RELEASE) + f['file']
    notes = [n for n in (TESTED.get(f['tested']), 'button controls' if f['version'] == 'buttons' else None) if n]
    tail = ' <span class="muted">%d KB%s</span>' % (f['kb'], ''.join(', ' + n for n in notes))
    return '<li><a href="%s" download>%s</a>%s</li>' % (href, html.escape(f['label']), tail)


def render(data):
    out = ['<div class="folds">']
    for s in data:
        count = sum(len(m['files']) for m in s['models'])
        out.append('<details class="series"><summary>%s <span class="muted">%d</span></summary>' % (html.escape(s['series']), count))
        for m in s['models']:
            out.append('<details class="model"><summary>%s</summary><ul class="files">' % html.escape(m['name']))
            out.extend(link(f) for f in m['files'])
            out.append('</ul></details>')
        out.append('</details>')
    out.append('</div>')
    return '\n'.join(out)


def main():
    data = json.load(open(os.path.join(HERE, 'models.json'), encoding='utf-8'))
    p = os.path.join(HERE, 'index.html')
    s = open(p, encoding='utf-8').read()
    a, b = s.index(START) + len(START), s.index(END)
    open(p, 'w', encoding='utf-8').write(s[:a] + '\n' + render(data) + '\n' + s[b:])


if __name__ == '__main__':
    main()
