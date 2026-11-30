import sys, os
from rdflib import Graph, RDF, RDFS, OWL, URIRef, BNode, Literal
d=sys.argv[1]
def load(f):
    g=Graph(); g.parse(os.path.join(d,f),format='xml' if f.endswith('.rdf') else 'turtle'); return g
# PROV qualified pattern
g=load('prov.ttl')
P="http://www.w3.org/ns/prov#"
q=[str(s).replace(P,'prov:') for s in g.subjects(RDF.type,OWL.ObjectProperty) if 'qualified' in str(s)]
print("PROV qualified:",len(q),q[:6])
inf=[str(s).replace(P,'prov:') for s in g.subjects(RDFS.subClassOf,URIRef(P+'Influence'))]
print("PROV Influence subclasses:",len(inf),inf[:8])
dp=[ (str(s).replace(P,'prov:'), str(o).split('#')[-1]) for s in g.subjects(RDF.type,OWL.DatatypeProperty) for o in g.objects(s,RDFS.range)]
print("PROV datatype props:",dp)
# OWL-Time datatype props and ranges
g=load('time.ttl'); T="http://www.w3.org/2006/time#"
dp=sorted({ (str(s).replace(T,'time:'), str(o).split('#')[-1]) for s in g.subjects(RDF.type,OWL.DatatypeProperty) for o in g.objects(s,RDFS.range)})
print("TIME datatype props:",dp)
# QUDT key value props
g=load('qudt.ttl'); Q="http://qudt.org/schema/qudt/"
for n in ['value','numericValue','unit','hasUnit','quantityValue','hasQuantityKind','QuantityValue','Quantity']:
    u=URIRef(Q+n); print("QUDT",n, [str(o).split('#')[-1].split('/')[-1] for o in g.objects(u,RDF.type)], [str(o).split('#')[-1].split('/')[-1] for o in g.objects(u,RDFS.range)])
# schema.org: range includes datatypes count
g=load('schema.ttl'); S="https://schema.org/"
RI=URIRef(S+'rangeIncludes')
dts={'Text','Number','Date','DateTime','Boolean','URL','Integer','Time','Float','Duration'}
props=set(g.subjects(RI,None))
lit=sum(1 for p in props if any(str(o).replace(S,'') in dts for o in g.objects(p,RI)))
print("schema.org props:",len(props),"with a literal in rangeIncludes:",lit)
top=[str(c).replace(S,'') for c in g.subjects(RDFS.subClassOf,URIRef(S+'Thing'))]
print("schema.org direct Thing subclasses:",len(top),top)
# ODRL policy structure
g=load('odrl.ttl'); O="http://www.w3.org/ns/odrl/2/"
print("ODRL classes:",sorted(str(c).replace(O,'') for c in set(g.subjects(RDF.type,RDFS.Class))|set(g.subjects(RDF.type,OWL.Class)) if str(c).startswith(O))[:40])
