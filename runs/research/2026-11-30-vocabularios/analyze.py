import sys, os, collections
from rdflib import Graph, RDF, RDFS, OWL, URIRef, BNode, Literal, Namespace
SKOS=Namespace("http://www.w3.org/2004/02/skos/core#")
d=sys.argv[1]
files=[f for f in sorted(os.listdir(d)) if f.split('.')[-1] in ('ttl','rdf')]
def fmt(f): return 'xml' if f.endswith('.rdf') else 'turtle'
for f in files:
    g=Graph()
    try: g.parse(os.path.join(d,f),format=fmt(f))
    except Exception as e: print(f,"PARSE ERROR",str(e)[:100]); continue
    pc=collections.Counter(str(p) for p in g.predicates())
    cls=set(g.subjects(RDF.type,OWL.Class))|set(g.subjects(RDF.type,RDFS.Class))
    cls={c for c in cls if isinstance(c,URIRef)}
    op=set(g.subjects(RDF.type,OWL.ObjectProperty)); dp=set(g.subjects(RDF.type,OWL.DatatypeProperty))
    ap=set(g.subjects(RDF.type,OWL.AnnotationProperty)); rp=set(g.subjects(RDF.type,RDF.Property))
    props={p for p in op|dp|ap|rp if isinstance(p,URIRef)}
    bn=sum(1 for s in g.subjects() if isinstance(s,BNode))
    restr=len(set(g.subjects(RDF.type,OWL.Restriction)))
    lits=collections.Counter(str(o.datatype).split('#')[-1] if o.datatype else ('lang' if o.language else 'plain') for o in g.objects() if isinstance(o,Literal))
    concepts=len(set(g.subjects(RDF.type,SKOS.Concept)))
    inds=len(set(g.subjects(RDF.type,OWL.NamedIndividual)))
    nsc=collections.Counter()
    for s in cls|props:
        u=str(s); ns=u[:max(u.rfind('#'),u.rfind('/'))+1]; nsc[ns]+=1
    keys=['subClassOf','subPropertyOf','domain','range','inverseOf','equivalentClass','equivalentProperty','unionOf','intersectionOf','someValuesFrom','allValuesFrom','onProperty','cardinality','maxCardinality','minCardinality','qualifiedCardinality','disjointWith','propertyChainAxiom','FunctionalProperty','TransitiveProperty','SymmetricProperty','broader','narrower','exactMatch','closeMatch','domainIncludes','rangeIncludes','inverseOf','first','rest','oneOf','hasKey','supersededBy']
    ax={k:sum(v for p,v in pc.items() if p.endswith('#'+k) or p.endswith('/'+k)) for k in keys}
    types=collections.Counter(str(o).split('#')[-1].split('/')[-1] for o in g.objects(None,RDF.type))
    ax['FunctionalProperty']=types.get('FunctionalProperty',0); ax['TransitiveProperty']=types.get('TransitiveProperty',0); ax['SymmetricProperty']=types.get('SymmetricProperty',0)
    print(f"== {f}: triples={len(g)} classes={len(cls)} props={len(props)} (obj={len(op)} data={len(dp)} annot={len(ap)} rdfprop={len(rp)}) individuals={inds} concepts={concepts} bnodes={bn} restrictions={restr}")
    print("   main ns:", ", ".join(f"{k}({v})" for k,v in nsc.most_common(3)))
    print("   axioms:", ", ".join(f"{k}={v}" for k,v in ax.items() if v))
    print("   literal types:", dict(lits.most_common(8)))
    print("   top rdf:types:", dict(types.most_common(10)))
