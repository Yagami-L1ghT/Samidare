"""Stage checked HttpClient libraries as real nested NeoForge libraries, not mod classes."""
import json
from zipfile import ZipFile
from bootstrap import CACHE, CENTRAL, DEPS, fetch

LIBS = [
    ('org.apache.httpcomponents','httpclient','4.5.13','6fe9026a566c6a5001608cf3fc32196641f6c1e5e1986d1037ccdbd5f31ef743'),
    ('org.apache.httpcomponents','httpcore','4.4.16','6c9b3dd142a09dc468e23ad39aad6f75a0f2b85125104469f026e52a474e464f'),
    ('commons-logging','commons-logging','1.2','daddea1ea0be0f56978ab3006b8ac92834afeefbd9b7e4e6316fca57df0fa636'),
]

def stage_media():
    # Only client.music uses HttpClient. Vanilla 26.1 client already provides commons-codec.
    vanilla={a['name'].split(':')[1] for a in json.loads((DEPS/'26.1.json').read_bytes())['libraries']}
    assert 'commons-codec' in vanilla
    path=DEPS/'media';path.mkdir(exist_ok=True)
    jars=[]
    for g,m,v,h in LIBS:
        assert m not in vanilla
        name=f'{m}-{v}.jar'
        jar=fetch(path/name,h,[CENTRAL+g.replace('.','/')+f'/{m}/{v}/{name}'],(CACHE/g/m/v).glob('*/'+name))
        with ZipFile(jar) as z:assert z.testzip() is None
        jars.append(dict(identifier=dict(group=g,artifact=m),version=dict(range=f'[{v},{int(v[0])+1})',artifactVersion=v),path='META-INF/jarjar/'+name,isObfuscated=False))
    assert {n.name for n in path.glob('*.jar')}=={r['path'].split('/')[-1] for r in jars}
    (path/'metadata.json').write_text(json.dumps({'jars':jars},indent=2),encoding='utf8')

if __name__=='__main__':stage_media()
