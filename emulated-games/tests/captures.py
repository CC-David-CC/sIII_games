from pathlib import Path
import html,sys
out=Path(__file__).resolve().parents[1]/'build/astra'
names=(out.parents[1]/'cartridges.tsv').read_text().splitlines()[2:]
doc=['''<!doctype html><html lang="en"><meta charset=utf-8><meta name=viewport content="width=device-width, initial-scale=1">
<title>Astra · Android test frames</title>
<style>
*{box-sizing:border-box}body{background:#151827;color:#fbf9ea;font:15px system-ui;margin:20px}
h1{font-size:26px;margin:6px 0}p{color:#c4c6d2;margin:6px 0 18px}
main{display:grid;grid-template-columns:repeat(auto-fit,minmax(215px,1fr));gap:15px}
img{width:100%;display:block;border-radius:10px;margin-top:8px}
a{color:#93efda;display:inline-block;margin:0 8px 6px 0;text-decoration:none}
article>a{width:100%}article{max-width:350px}nav{margin-bottom:14px}
</style><h1>Astra · Development S III</h1>
<p>Automated touch tests only. Each image links to the unscaled 720 × 1280 device capture. Local records contain game content. No redistribution.</p>''']
tags={'boot':'Opening','game':'After input','pause':'Bookmark check','cold':'Cold restart'}
view=sys.argv[1] if len(sys.argv)>1 else 'game'
assert view in tags
doc.append('<nav>'+''.join(f'<a href="frames-{t}.html">{label}</a>' for t,label in tags.items())+'</nav><main>')
for line in names:
    slug,_,title,*_=line.split('\t')
    if not (out/(slug+'-'+view+'.png')).exists():continue
    doc.append(f'<article><b>{html.escape(title)}</b><a href="{slug}-{view}.png"><img alt="Android screen" src="{slug}-{view}.png"></a></article>')
(out/('frames-'+view+'.html')).write_text(''.join(doc)+'</main></html>')
