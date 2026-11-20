import re
# Résout les hunks de conflit d'un fichier : fn(i, ours, theirs) -> texte
def resoudre(path, fn):
    s=open(path).read()
    pat=re.compile(r'<<<<<<< [^\n]*\n(.*?)=======\n(.*?)>>>>>>> [^\n]*\n', re.S)
    i=[0]
    def r(m):
        out=fn(i[0], m.group(1), m.group(2)); i[0]+=1; return out
    s=pat.sub(r,s); open(path,'w').write(s); print(path, i[0], 'hunks')
both=lambda i,o,t:o+t
