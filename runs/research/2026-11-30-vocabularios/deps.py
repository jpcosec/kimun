import sys, os, collections
from rdflib import Graph, URIRef
d=sys.argv[1]
NS={'rdf':'http://www.w3.org/1999/02/22-rdf-syntax-ns#','rdfs':'http://www.w3.org/2000/01/rdf-schema#','owl':'http://www.w3.org/2002/07/owl#','xsd':'http://www.w3.org/2001/XMLSchema#','skos':'http://www.w3.org/2004/02/skos/core#','dcterms':'http://purl.org/dc/terms/','dc':'http://purl.org/dc/elements/1.1/','foaf':'http://xmlns.com/foaf/0.1/','prov':'http://www.w3.org/ns/prov#','time':'http://www.w3.org/2006/time#','org':'http://www.w3.org/ns/org#','dcat':'http://www.w3.org/ns/dcat#','odrl':'http://www.w3.org/ns/odrl/2/','qudt':'http://qudt.org/schema/qudt/','sioc':'http://rdfs.org/sioc/ns#','geo':'http://www.opengis.net/ont/geosparql#','schema':'https://schema.org/','vcard':'http://www.w3.org/2006/vcard/ns#','vann':'http://purl.org/vocab/vann/'}
own={'rdf.ttl':'rdf','rdfs.ttl':'rdfs','owl.ttl':'owl','skos.rdf':'skos','dcterms.ttl':'dcterms','foaf.rdf':'foaf','prov.ttl':'prov','time.ttl':'time','org.ttl':'org','dcat.ttl':'dcat','odrl.ttl':'odrl','qudt.ttl':'qudt','sioc.rdf':'sioc','geo.rdf':'geo','schema.ttl':'schema'}
for f,me in own.items():
    g=Graph(); g.parse(os.path.join(d,f),format='xml' if f.endswith('.rdf') else 'turtle')
    c=collections.Counter()
    for t in g:
        for x in t:
            if isinstance(x,URIRef):
                for k,v in NS.items():
                    if str(x).startswith(v) and k!=me: c[k]+=1
    print(f"{me:8} uses:", ", ".join(f"{k}({v})" for k,v in c.most_common() if k not in ('rdf','rdfs','owl','xsd')), "| meta:", ", ".join(f"{k}({c[k]})" for k in ('rdf','rdfs','owl','xsd') if c[k]))
