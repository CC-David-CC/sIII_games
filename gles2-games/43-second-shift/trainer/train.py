#!/usr/bin/env python3
"""Run from the game directory. Python 3.10+, g++ and JDK 17. No packages."""
import argparse, concurrent.futures, gzip, hashlib, json, shlex, struct, subprocess, time
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SRC = ROOT / "app/src/main/java/com/ksu/phonegames/game42"
D = ROOT / "build/policies"
APK = ROOT / "app/src/main/assets/city.nn"
MAIN = "com.ksu.phonegames.game42."
WIDTH, H, OUT, P = 47, 20, 15, 1275
SCHEMA = 0x43010001
GXX = ["g++", "-O3", "-std=c++17", "-ffp-contract=off", "-x", "c++", "-"]
SOURCE = (ROOT / "trainer/fit.cpp").read_bytes()
sha = lambda b: hashlib.sha256(b).hexdigest()
clock = time.monotonic

def java(which, *args, **opts):
    return subprocess.run(["java", "-Xmx384m", "-cp", D, MAIN + which, *args], check=True, **opts)

def compile_all():
    D.mkdir(exist_ok=True, parents=True)
    subprocess.run(["javac", "-d", D, *SRC.glob("*.java"), *(ROOT / "trainer").glob("*.java")], check=True)
    subprocess.run(GXX + ["-o", D / "fit"], input=SOURCE, check=True)

def traces(paths):
    rows = [bytearray() for _ in range(88)]
    for path in paths:
        with path.open("rb") as f:
            while data := f.read(340):
                i, = struct.unpack_from(">i", data, 4)
                rows[i].extend(struct.pack("<62f", *struct.unpack_from(">62f", data, 32)))
    return rows

def jobs(rows, indices):
    return b"".join(struct.pack("<II", i, len(rows[i]) // 248) + rows[i] for i in indices)

def local(data):
    return subprocess.run([D / "fit"], input=data, stdout=subprocess.PIPE, check=True).stdout

def worker(host, data):
    # CPU-only jobs. The host receives a small trainer and anonymous numeric
    # vectors. Neither APK data nor any save, identity or user lesson is sent.
    if host not in ("llm-49", "llm-60"):
        raise ValueError("Unconfigured worker")
    remote = '''set -eu
    w=$(mktemp -d)
    trap 'rm -rf "$w"' EXIT
    cd "$w"
    ''' + shlex.join(GXX) + " -o fit <<'CODE'\n" + SOURCE.decode() + "\nCODE\ngzip -dc | nice -n 12 ./fit"
    return subprocess.run(["ssh","-oBatchMode=yes","-oConnectTimeout=4","-oStrictHostKeyChecking=yes",
                           host,remote],input=gzip.compress(data,compresslevel=1),timeout=90,
                          stdout=subprocess.PIPE,check=True).stdout

def distributed(rows, reference, disconnected=False):
    names = ("llm-49","llm-60")
    def half(i):
        data = jobs(rows,range(i*44,i*44+44))
        expected = reference[i*44*P*4:(i+1)*44*P*4]
        try:
            if disconnected and not i:
                raise ConnectionError("simulated transport loss")
            result = worker(names[i], data)
            if result!=expected:
                raise ValueError("digest mismatch")
        except (OSError,subprocess.SubprocessError,ValueError) as e:
            print(names[i],str(e)[:80],"retrying cohort locally")
            result = local(data)
        if result!=expected:
            raise ValueError("Retry mismatch")
        return result
    with concurrent.futures.ThreadPoolExecutor(2) as pool:
        return b"".join(pool.map(half,range(2)))

def pack(raw,generation):
    header = struct.pack(">8I",0x53533433,SCHEMA,88,WIDTH,H,OUT,P,generation)
    floats = struct.unpack("<"+str(P*88)+"f",raw)
    if not all(abs(x)<=128 for x in floats):
        raise ValueError("Invalid weight")
    content = header+struct.pack(">"+str(P*88)+"f",*floats)
    return content+hashlib.sha256(content).digest()

def train(lan):
    compile_all()
    a, b = D / "train.bin",D / "student.bin"
    java("Experience",a)
    rows = traces([a])
    first = D / "first.nn"
    first.write_bytes(pack(local(jobs(rows,range(88))),1))
    java("Experience",b,first)
    rows = traces([a,b])
    start=clock()
    result=local(jobs(rows,range(88)))
    print("single-host seconds",round(clock()-start,3))
    if lan:
        for faulty in [False,True]:
            start=clock()
            result=distributed(rows,result,faulty)
            print("two-host seconds" if not faulty else "retry seconds",round(clock()-start,3))
    final=D / "city.nn"
    final.write_bytes(pack(result,1))
    print("bundle",sha(final.read_bytes()))
    shared=[b''.join(rows[:64]),b''.join(rows[64:])]
    # One resident-only pooled baseline with rare officers and desk oversampled.
    pooled=shared[0]+(rows[1]+rows[2]+rows[3])*6
    base=local(jobs([pooled]+[None]*63+[shared[1]],[0,64]))
    (D / "pooled.nn").write_bytes(pack(base[:4*P]*64+base[4*P:]*24,1))
    return rows

def lesson(file, parent, demo=False):
    if not demo and file.stat().st_size>65536:
        raise ValueError("Oversized lesson")
    java("Lesson", D,file,*(["demo"] if demo else []))
    magic,schema,version,actor = file.read_text().splitlines()[0].split("\t")
    actor=int(actor)
    old=parent.read_bytes()
    if (magic!="SS43" or int(schema)!=SCHEMA or not 0<=actor<64 or
            len(old)!=448864 or hashlib.sha256(old[:-32]).digest()!=old[-32:] or
            struct.unpack_from(">I",old,28)[0]!=int(version)):
        raise ValueError("Wrong parent generation, observer or schema")
    rows=traces([D/"train.bin",D/"student.bin"])
    extra=(D/"lesson.bin").read_bytes()
    rows[actor]+=extra*8
    new=local(jobs(rows,[actor]))
    output=bytearray(old[:-32])
    start=32+actor*P*4
    output[start:start+4*P]=struct.pack(">1275f",*struct.unpack("<1275f",new))
    struct.pack_into(">I",output,28,int(version)+1)
    updated=D/"update.nn"
    updated.write_bytes(output+hashlib.sha256(output).digest())
    if output[start:start+P*4]==old[start:start+P*4]:
        raise ValueError("No change")
    print("lesson actor",actor,"samples",len(extra)//248,"new generation",int(version)+1,
          "sha256",sha(updated.read_bytes()))

def vectors(rows):
    data=(D/"city.nn").read_bytes()
    with (D/"vectors.bin").open("wb") as out:
        for i,part in enumerate(rows):
            w=struct.unpack_from(">1275f",data,32+i*4*P)
            for j in range(16):
                x=struct.unpack_from("<47f",part,248*((j*193)%(len(part)//248)))
                role=x[38:44].index(1)
                def layer(offset,n,values):
                    width=len(values)+1
                    return [w[p]+sum(v*q for v,q in zip(values,w[p+1:p+width]))
                            for p in range(offset,offset+width*n,width)]
                hidden=[max(0,v) for v in layer(0,H,x)]
                y=layer(48*H,OUT,hidden)
                out.write(struct.pack(">ii62f",i,role,*x,*y))

def manifest(rows):
    bundle=(D/"city.nn").read_bytes()
    src=[SRC/name for name in ["City.java","StreetSpace.java","Observation.java","PolicyBank.java","Car.java",
         "Routes.java","World.java","Person.java","Contact.java","Controls.java"]]
    src.extend([SRC/"PolicyStore.java",SRC/"CitySnapshot.java",SRC/"StreetReplay.java"])
    src.extend(ROOT/"trainer"/name for name in ["fit.cpp","Experience.java","train.py","Cadence.java","Evaluate.java","Lesson.java","PolicyProof.java"])
    details=dict(schema=hex(SCHEMA),generation=1,bundle_sha256=sha(bundle),
        wire="big-endian f32 47→20 ReLU→15 linear. Per neuron bias then incoming weights. Stateless.",
        normalized_values=dict(zip("gap_m speed_mps turn_rad yaw_rps target_mps length_m wheelbase_m distance_m stress hazard duty late_s age_s busy correction passengers grip request task".split(),
            [10,24,3.142,4,24,8,4,20,1,1,1,120,120,1,1,1,2,1,1])),
        observation="values in listed order, divided by scales and clipped ±1, then 19 known bits, 6 role bits, 3 vehicle channels (rack rad, speed error/4, standstill requested)",
        roles="walker driver vehicle officer dispatcher passenger".split(),
        actions="proceed yield stop follow wait run report help ack assign correct enter leave finish clarify".split(),
        car_outputs=["steer","gas","brake"],
        simulation_hz=60, teacher=[10000,11000,12000], student=[21000,22000],held_out=[73001,73030],
        source_hashes={p.name:sha(p.read_bytes()) for p in src},
        training_hashes={name:sha((D/name).read_bytes()) for name in ["train.bin","student.bin","first.nn"]},
        evaluation="trainer/evidence.txt",models=[])
    for i,row in enumerate(rows):
        details["models"].append(dict(index=i,rows=len(row)//248,experience_sha256=sha(row),
             weights_sha256=sha(bundle[32+4*P*i:32+4*P*(i+1)])))
    assert len(set(m["weights_sha256"] for m in details["models"]))==88
    (D/"manifest.json").write_text(json.dumps(details,indent=2)+"\n")

def evaluate(modes,count=30):
    java("Evaluate",D,str(count),"4200",*modes)

if __name__=="__main__":
    parser=argparse.ArgumentParser()
    parser.add_argument("--lan",action="store_true",help="compare configured worker cohort fits")
    parser.add_argument("--lesson",type=Path,help="private export from the selected resident")
    parser.add_argument("--parent",type=Path,default=APK,help="matching installed generation")
    parser.add_argument("--evaluate",action="store_true",help="30-seed rollout comparison")
    parser.add_argument("--reuse",action="store_true",help="use existing local build/policies traces")
    args=parser.parse_args()
    if args.lan and args.lesson:
        parser.error("Lessons stay on this host")
    if args.reuse:
        compile_all()
        rows=traces([D/"train.bin",D/"student.bin"])
    else:
        rows=train(args.lan)
    if args.lesson:
        lesson(args.lesson,args.parent)
        (D/"parent.nn").write_bytes(args.parent.read_bytes())
        evaluate(["parent","update"],30)
    else:
        vectors(rows)
        manifest(rows)
        lesson(D/"lesson.tsv",D/"city.nn",True)
        java("PolicyProof",D,"full")
        java("Cadence",D)
        if args.evaluate:
            evaluate(["city","all","pooled","teacher","update"])
