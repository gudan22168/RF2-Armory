"""Build the two Nano GL comparisons only from completed in-game runs of this JAR."""
from argparse import ArgumentParser
from hashlib import sha256
from pathlib import Path
import json
from field_tuning import ROOT, read

def require(test,message):
    if not test:raise ValueError(message)

def build(bank,fuse):
    version=read(ROOT/'RF2_Armory/assets/rf2/gunpack_info.json')['version']
    active=sha256((ROOT/f'RF2-Armory-{version}.jar').read_bytes()).hexdigest()
    def records(path):
        lines=path.read_text('utf8',errors='replace').splitlines()
        require(lines[0]=='BUILD '+active and 'RFTEST PASS' in lines and not any('RFTEST FAIL' in x for x in lines),path.name)
        for row in lines:
            if row.startswith('RFTEST '):yield row.split()[1:]
    result={'0.3.0':read(ROOT/'validation-1.1.0-beta.5/traces.json')['0.3.0']}
    rows=[]
    last={}
    for tag,*args in records(bank):
        if tag=='ANGLE':
            i,angle=map(int,args)
            require(i==len(rows),'angle sequence')
            rows.append(dict(angle=angle,samples=[]))
        if tag=='BOUNCE':
            i,t=map(int,args[:2])
            require(i==len(rows)-1 and last.get(i,t-1)+1==t,'stock tick sequence')
            last[i]=t
            rows[i]['samples'].append([round(float(x),4) for x in args[2:]])
    require(len(rows)==12 and all(len(row['samples'])==38 for row in rows),'bank sample count')
    result[version]=dict(sha256=active,rows=rows)
    matched=[dict(angle=row['angle'],standard=[],short=[]) for row in rows]
    for tag,*args in records(fuse):
        if tag!='MATCHTRACE':continue
        n,angle,t=map(int,args[:3])
        row=matched[n//2]
        series=row['short' if n%2 else 'standard']
        require(row['angle']==angle and t==len(series),'pair alignment')
        series.append([float(x) for x in args[3:]])
    for row in matched:
        require(len(row['standard'])==38 and len(row['short'])==20 and row['short']==row['standard'][:20],'mismatched paths')
        for k in ['standard','short']:row[k]=[[round(x,4),round(y,4)] for x,y in row[k]]
        print(row['angle'],row['standard'][-1][0],row['short'][-1][0])
    result['matched']=matched
    out=ROOT/f'validation-{version}/traces.json'
    out.parent.mkdir(parents=True,exist_ok=True)
    out.write_text(json.dumps(result,separators=(',',':'))+'\n',encoding='utf8',newline='\n')

if __name__=='__main__':
    parser=ArgumentParser(description=__doc__)
    parser.add_argument('bank',type=Path)
    parser.add_argument('fuse',type=Path)
    opts=parser.parse_args()
    build(opts.bank,opts.fuse)
