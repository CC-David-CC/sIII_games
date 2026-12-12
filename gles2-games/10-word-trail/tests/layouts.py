"""Lay out the woodland trails, then find one route for each published word."""
import random
rng=random.Random(10)
stages=['ACE DOG BAT','BEAN TOP ANT','STAR SUN RAN','GATE GONE ORE','MOSS PINE FERN','WREN HAWK NEST','LAKE TROUT REED','ACORN MAPLE LEAF','RAIN CLOUD STORM','PEAK RIDGE SUMMIT','FOX BADGER RABBIT','FOREST CAMPER STREAM']
first=['ACETDOGSKBANOPTZ','BEATOTNEPDTGZQMK','STARUDNENPGSDKQT','GATEONDSREPYWHMB']
def adjacent(a,b):
    return max(abs(b//4-a//4),abs(b%4-a%4))==1
def paths(word,grid,route=()):
    if not word:
        yield route
        return
    for i in range(16):
        if (not route or adjacent(i,route[-1])) and i not in route and grid[i] in ('.',word[0]):
            yield from paths(word[1:],grid,route+(i,))
def weave(words,grid):
    if not words:return ''.join(c if c!='.' else rng.choice('AEIOURSTLN') for c in grid)
    options=list(paths(words[0],grid))
    rng.shuffle(options)
    for path in options[:100]:
        if not any(abs(a-b) in (3,5) for a,b in zip(path,path[1:])):continue
        board=list(grid)
        for i,c in zip(path,words[0]):board[i]=c
        result=weave(words[1:],board)
        if result:return result
boards=[];routes=[]
for i,s in enumerate(stages):
    words=s.split()
    board=first[i] if i<len(first) else weave(sorted(words,key=len,reverse=True),'.'*16)
    assert board and len(board)==16
    boards.append(board)
    routes.append(' '.join(''.join('%x'%x for x in next(paths(w,board))) for w in words))
print(boards)
print(routes)
