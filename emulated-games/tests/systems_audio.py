"""Advance silent opening screens using the live test application and ordinary controls."""
from systems_packages import *
import argparse
parser=argparse.ArgumentParser()
parser.add_argument('--extended',action='store_true',help='Run a separate 40-second sound check on the selected apps')
parser.add_argument('slugs',nargs='*')
args=parser.parse_args()
target()
dest=OUT/('audio-long' if args.extended else 'audio-check')
dest.mkdir(exist_ok=True,parents=True)
require(set(args.slugs)<={r[0] for r in ROWS},'Unknown test name')
require(not args.extended or args.slugs,'Select one or more installed test variants')
failures=[]
for slug,system,*_ in ROWS:
    if args.slugs and slug not in args.slugs:continue
    logs=(OUT/'runs'/(slug+'.txt')).read_text()
    if not args.slugs and re.search(r'peak=[1-9]',logs) and not re.search(r'underruns=[1-9]',logs):continue
    pkg=package(slug,True)
    controls='s,950,s,660,a,530,a,r1250,jump,740,m,q'
    try:
        if args.extended:
            installed(slug,True,sha(apkfile(slug,True).read_bytes()))
            adb('shell','am','force-stop',pkg)
            controls='2700,s,900,a,1300,s,900,a,1100,a,1300,a,1500,s,1200,a,5200,jump,4000,r1600,a,4200,jump,8700,m,q'
        result=adb('shell','am','instrument','-w','-e','game',slug,'-e','keys',controls,'com.ksu.carttouch/.Touch')
        require('PASS '+controls in result,result[:250])
        lines=[x for x in adb('logcat','-d','-t','4000','-s','Pocket:I').splitlines() if ' '+slug+' ' in x]
        lines=lines[max(i for i,s in enumerate(lines) if 'boot '+slug in s):]
        if args.extended:require(sum('fps=' in l and 'track=true' in l for l in lines)>=12,'Short audio sample')
        (dest/(slug+'.txt')).write_text(result+'\n'+'\n'.join(lines)+'\n')
        print('SOUND',slug,[(x.split('fps=')[1]) for x in lines if 'fps=' in x],flush=True)
    except Exception as e:
        print('REVIEW',slug,str(e)[:280],flush=True)
        failures.append(slug)
if failures:sys.exit(1)
