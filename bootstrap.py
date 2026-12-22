"""Prepare a compile-only classpath from the 26.1 installer profile without executing Minecraft."""
import concurrent.futures, hashlib, json, os, subprocess, urllib.request, zipfile
from pathlib import Path

OUT = Path(__file__).resolve().parent
JDK = Path(os.environ['JAVA_HOME'])
NEO = '26.1.0.19-beta'
BASE = f'net/neoforged/neoforge/{NEO}/neoforge-{NEO}'
CACHE = Path.home() / '.gradle/caches/modules-2/files-2.1'

MAVEN = 'https://maven.neoforged.net/releases/'
CENTRAL = 'https://repo.maven.apache.org/maven2/'
DEPS = OUT / 'deps'
CP = DEPS / 'compile'


def fetch(dest, digest, urls, local=()):
    def valid(data):
        return hashlib.new('sha256' if len(digest)==64 else 'sha1', data).hexdigest() == digest
    for source in [dest, *local]:
        if source.is_file() and valid(b := source.read_bytes()):
            if source != dest: dest.write_bytes(b)
            return dest
    for url in dict.fromkeys(urls):
        try:
            with urllib.request.urlopen(url, timeout=40) as response:
                data = response.read()
            if not valid(data): raise ValueError('hash mismatch: '+url)
            dest.write_bytes(data)
            print('verified', url, flush=True)
            return dest
        except OSError as e:
            print(url, e, flush=True)
    raise IOError('unavailable: '+dest.name)


def library(row):
    a = row['downloads']['artifact']
    path = a['path']
    name = path.split('/')[-1]
    group, module, ver, *_ = row['name'].split(':')
    local = [DEPS/name, CACHE/group/module/ver/a['sha1']/name]
    urls = [a['url']]
    if group.startswith('net.neoforged'): urls.insert(0, MAVEN+path)
    elif group == 'net.fabricmc': urls.insert(0,'https://maven.fabricmc.net/'+path)
    else: urls.insert(0 if not a['url'].startswith('https://libraries.minecraft.net') else 1, CENTRAL+path)
    return fetch(CP/name, a['sha1'], urls,local)


def prepare():
    CP.mkdir(parents=True,exist_ok=True)
    (OUT/'logs').mkdir(exist_ok=True)
    install = fetch(DEPS/'installer.jar','8fba9309b78ffb14a3791ed64a42b28a4bc924bb38942046949d8b0c7ebd6cc0',
                    [host+BASE+'-installer.jar' for host in (MAVEN,)])
    metadata = fetch(DEPS/'26.1.json','4607379d733dc2fdf463c113091332f5549dde54',
                     ['https://piston-meta.mojang.com/v1/packages/4607379d733dc2fdf463c113091332f5549dde54/26.1.json'])
    mc = json.loads(metadata.read_bytes())
    assert mc['id']=='26.1' and mc['javaVersion']['majorVersion']==25
    c = mc['downloads']['client']
    client = fetch(DEPS/'client.jar',c['sha1'],[c['url']])
    with zipfile.ZipFile(install) as z:
        profile = json.loads(z.read('install_profile.json'))
        libs = profile['libraries']
        patch = DEPS/'client.lzma'
        patch.write_bytes(z.read(profile['data']['BINPATCH']['client'].lstrip('/')))
        universal = next(a['downloads']['artifact'] for a in libs if a['name'].endswith(':universal'))
        (DEPS/Path(universal['path']).name).write_bytes(z.read('maven/'+universal['path']))
    processor = next(row for row in libs if row['name']==profile['processors'][-1]['jar'])
    artifact = processor['downloads']['artifact']
    tool = fetch(DEPS/'installertools.jar',artifact['sha1'],[artifact['url']])
    librows = [a for a in mc['libraries'] if len(a['name'].split(':'))==3 and 'natives-' not in a['name']]
    librows += [a for a in libs if a != processor]
    librows = list({row['name']:row for row in librows}.values())
    patched=CP/f'minecraft-client-patched-{NEO}.jar'
    with concurrent.futures.ThreadPoolExecutor(5) as pool:
        files=pool.map(library,librows)
        cmd=[str(JDK/'bin'/('java.exe' if os.name=='nt' else 'java')),'-Xmx768m','-XX:ActiveProcessorCount=2','-jar',str(tool),'--task','PROCESS_MINECRAFT_JAR',
             '--no-mod-manifest','--input',str(client),'--output',str(patched),'--extract-libraries-to',str(DEPS/'libraries'),'--apply-patches',str(patch)]
        with (OUT/'logs/patch.log').open('w',encoding='utf8') as log:
            print(subprocess.list2cmdline(cmd),file=log,flush=True)
            rc=subprocess.run(cmd,cwd=OUT,stdout=log,stderr=subprocess.STDOUT).returncode
            print('exit',rc,file=log)
        if rc: raise RuntimeError('see logs/patch.log')
        jars=list(files)
    with zipfile.ZipFile(patched) as z:
        assert b'IBlockExtension' in z.read('net/minecraft/world/level/block/Block.class')
    for path in ['org/jetbrains/annotations/26.0.2/annotations-26.0.2.jar','io/github/llamalad7/mixinextras-neoforge/0.5.3/mixinextras-neoforge-0.5.3.jar']:
        digest=urllib.request.urlopen(CENTRAL+path+'.sha1',timeout=30).read().decode().strip()
        jars.append(fetch(CP/Path(path).name,digest,[CENTRAL+path]))
    (DEPS/'classpath.txt').write_text('\n'.join(str(j.relative_to(OUT).as_posix()) for j in [patched]+jars)+'\n',encoding='utf8')
    print('Verified patched Minecraft and',len(jars),'libraries')

if __name__=='__main__':
    prepare()
    from media import stage_media
    stage_media()
