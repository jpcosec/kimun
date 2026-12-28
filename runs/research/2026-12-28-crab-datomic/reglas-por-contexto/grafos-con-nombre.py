# pySHACL frente a un Dataset con grafos con nombre: ¿valida cada grafo por separado? (borrador D9, §6)
#   adapters/semantic/.venv/bin/python -I grafos-con-nombre.py
import pyshacl, rdflib
from rdflib import Dataset, Graph
data = """
@prefix e: <urn:e:> .
GRAPH <urn:c:despliegue> { e:api a e:Servicio . }
GRAPH <urn:c:qa> { e:api e:modo e:SAML . }
GRAPH <urn:c:produccion> { e:api e:modo e:OAuth . }
"""
shapes = """
@prefix sh: <http://www.w3.org/ns/shacl#> . @prefix e: <urn:e:> .
e:ModoUnico a sh:NodeShape ; sh:targetClass e:Servicio ; sh:property [ sh:path e:modo ; sh:maxCount 1 ] .
"""
ds = Dataset(); ds.parse(data=data, format="trig")
sg = Graph().parse(data=shapes, format="turtle")
c, rep, txt = pyshacl.validate(ds, shacl_graph=sg, inference="none", advanced=True)
print("dataset tal cual:", c, len(list(rep.subjects(rdflib.RDF.type, rdflib.SH.ValidationResult))))
ds2 = Dataset(default_union=True); ds2.parse(data=data, format="trig")
c, rep, txt = pyshacl.validate(ds2, shacl_graph=sg, inference="none", advanced=True)
print("dataset default_union:", c, len(list(rep.subjects(rdflib.RDF.type, rdflib.SH.ValidationResult))))
u = Graph()
for s,p,o,g in ds.quads((None,None,None,None)): u.add((s,p,o))
c, rep, txt = pyshacl.validate(u, shacl_graph=sg, inference="none", advanced=True)
print("union (lo que hace el adaptador):", c, len(list(rep.subjects(rdflib.RDF.type, rdflib.SH.ValidationResult))))
print(pyshacl.__version__, rdflib.__version__)
