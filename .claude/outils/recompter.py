# Recalcule les synthèses de 10_exigences_du_devis.md à partir des lignes de critères.
import re,collections,sys
F=sys.argv[1]
L=open(F).read().split('\n')
c=collections.defaultdict(collections.Counter); seen=set()
for l in L:
    m=re.match(r'\| (\d+)\.(\d+) \|',l)
    if not m: continue
    st=[x.strip() for x in l.split('|')][4]
    if not st or st[0] not in '✅🟡❌📄🏗' or (m.group(0) in seen): continue
    seen.add(m.group(0)); c[int(m.group(1))][st[0]]+=1
K=['✅','🟡','❌','📄','🏗']
f=collections.Counter(); t=collections.Counter()
for s in c: (f if s<=12 else t).update(c[s])
out=[]
for l in L:
    m=re.match(r'\| (\d+)\. ([^|]+)\| (\d+) \|',l)
    if m:
        s=int(m.group(1)); n=c[s]
        vals=[n[k] for k in K][:4] if s<=12 else [n[k] for k in K]
        assert sum(vals)==int(m.group(3)),(s,vals)
        l='| %d. %s| %s | %s |'%(s,m.group(2),m.group(3),' | '.join(map(str,vals)))
    elif l.startswith('| **Total** | **70** |'):
        l='| **Total** | **70** | '+' | '.join('**%d**'%f[k] for k in K[:4])+' |'
    elif l.startswith('| **Total** | **111** | **'):
        l='| **Total** | **111** | '+' | '.join('**%d**'%t[k] for k in K)+' |'
    elif l.startswith('| Fonctionnelle (1 à 12) |'):
        l='| Fonctionnelle (1 à 12) | 70 | %d | %d | %d | 0 | 0 |'%(f['✅'],f['🟡'],f['❌'])
    elif l.startswith('| Technologique (13 à 23) |'):
        l='| Technologique (13 à 23) | 111 | '+' | '.join(str(t[k]) for k in K)+' |'
    elif l.startswith('| **Total** | **181** |'):
        a=f+t; l='| **Total** | **181** | '+' | '.join('**%d**'%a[k] for k in K)+' |'
    out.append(l)
open(F,'w').write('\n'.join(out))
print('F',dict(f),'T',dict(t))
