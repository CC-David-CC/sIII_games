"""Compile two-crate rooms from exact reverse distances to a solved state."""
from collections import deque
from pathlib import Path
import sys

ROOMS=[
    ['#######', '#..T..#', '#.....#', '#..C..#', '#.K...#', '#..C..#', '#..T..#', '#######'],
    ['#######', '#.T...#', '#.C#..#', '#..K..#', '#..#C.#', '#...T.#', '#######'],
    ['#######', '#..T..#', '#.....#', '#.KCC.#', '#..T..#', '#######'],
    ['########', '#T..#..#', '#...#..#', '#.C..C.#', '#..#...#', '#.K#..T#', '########'],
    ['########', '#T....T#', '#..C...#', '#.#K#..#', '#..C...#', '#......#', '########'],
    ['########', '#T.....#', '#.##.#.#', '#...C..#', '#..C#..#', '#.K...T#', '########'],
    ['########', '#..T...#', '#.#.C..#', '#.C..#.#', '#..#...#', '#..K.T.#', '########'],
    ['########', '#T.#..T#', '#..#...#', '#..C...#', '#..#C..#', '#..#...#', '#K.....#', '########'],
    ['########', '#TT....#', '#..C##.#', '#.#....#', '#...#..#', '#.#.CK.#', '#......#', '########'],
]

def key(k,a,b):
    return k*4096+min(a,b)*64+max(a,b)

def build(rows):
    assert max(len(rows),len(rows[0]))<=8
    grid=''.join(row.ljust(8,'#') for row in rows).ljust(64,'#')
    def coords(c):
        return [i for i,v in enumerate(grid) if v==c]
    floor=set(range(64))-set(coords('#'))
    assert all(0<i%8<7 and 0<i//8<7 for i in floor)
    a,b=coords('T')
    seen=bytearray(64**3)
    todo=deque()
    def visit(k,a,b,val):
        i=key(k,a,b)
        if not seen[i]:
            seen[i]=val
            todo.append((k,a,b,val))
    for k in floor-{a,b}:visit(k,a,b,1)
    directions=dict(U=-8,R=1,D=8,L=-1)
    while todo:
        k,a,b,v=todo.popleft()
        for d in directions.values():
            p=k-d
            if p not in floor or p==a or p==b:continue
            visit(p,a,b,v+1)
            if k+d==a:visit(p,k,b,v+1)
            if k+d==b:visit(p,a,k,v+1)
    k,=coords('K')
    a,b=coords('C')
    path=''
    while (n:=seen[key(k,a,b)])>1:
        for c,d in directions.items():
            p=k+d
            if p not in floor:continue
            x=a+d if p==a else a
            y=b+d if p==b else b
            if x in floor and y in floor and x!=y and seen[key(p,x,y)]==n-1:
                k,a,b=p,x,y
                path+=c
                break
        else:raise AssertionError('No descending path')
    if not n:return None
    return path,grid.encode()+seen

for index,room in enumerate(ROOMS):
    result=build(room)
    if not result:
        raise AssertionError(f'Room {index} is impossible')
    path,raw=result
    print(index,len(path),path)
    dest=Path(f'app/src/main/assets/room{index}.bin')
    if '--generate' in sys.argv:dest.write_bytes(raw)
    if '--check' in sys.argv:assert dest.read_bytes()==raw
