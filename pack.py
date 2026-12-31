"""Build a local FlipDroid package from the original developer tools."""
import argparse
import hashlib
import io
from pathlib import Path
import subprocess
import tarfile
import tempfile
import zipfile

APK = 'cc8479e1600e3a094d2184bbb88b19809ce41a0f8f7882aefd4527c9d032fc56'
JARS = {'library.jar': 'f658546e283c7525eb428d1f894aaa345dc4f6a951fb82c9c872e021a1b0eb69',
        'simulator.jar': '6ad771876598b7ea181da1a9fbf03fab22730ade486f3715bc3089904fead6b2'}


def digest(b):
    return hashlib.sha256(b).hexdigest()


def normalize(path):
    buf = io.BytesIO()
    with zipfile.ZipFile(path) as src, zipfile.ZipFile(buf, 'w') as dst:
        for name in sorted(src.namelist()):
            dst.writestr(zipfile.ZipInfo(name), src.read(name))
    return buf.getvalue()


def assemble(apk, sdk, unpack, dest, index):
    if digest(apk.read_bytes()) != APK:
        raise ValueError('Expected the gladiolus release APK')
    files = {}
    with zipfile.ZipFile(sdk) as z:
        for path in ['155053/library.jar', 'simulator.jar']:
            name = Path(path).name
            data = z.read('hiptop-sdk/libs/3.4/' + path)
            if digest(data) != JARS[name]:
                raise ValueError('Wrong Danger SDK revision')
            files[name] = data
    with zipfile.ZipFile(apk) as z, tempfile.TemporaryDirectory() as tmp:
        for component in ['universal', 'bin-arm64']:
            data = z.read('assets/components/jre/' + component + '.tar.xz')
            with tarfile.open(fileobj=io.BytesIO(data)) as tar:
                for member in tar:
                    name = Path(member.name).as_posix()
                    if not member.isfile() or not name.startswith('lib/'):
                        continue
                    data = tar.extractfile(member).read()
                    if name.endswith('.pack'):
                        packed = Path(tmp) / 'input.pack'
                        jar = Path(tmp) / 'output.jar'
                        packed.write_bytes(data)
                        subprocess.run([unpack, packed, jar], check=True)
                        data = normalize(jar)
                        jar.unlink()
                        name = name[:-5]
                    files[name] = data
        files['lib/aarch64/libawt_xawt.so'] = z.read('lib/arm64-v8a/libawt_xawt.so')
        for part in ('androidnw', 'shared'):
            name = 'cacio-' + part + '-1.10-SNAPSHOT.jar'
            files[name] = z.read('assets/components/caciocavallo/' + name)
    manifest = ''.join(digest(files[n]) + ' ' + n + '\n' for n in sorted(files))
    if index:
        index.parent.mkdir(exist_ok=True, parents=True)
        index.write_bytes(manifest.encode())
    elif manifest != Path(__file__).with_name('checksums').read_text():
        raise ValueError('Runtime differs from release. Check unpack200 version.')
    with zipfile.ZipFile(dest, 'w', compression=zipfile.ZIP_DEFLATED, compresslevel=3) as out:
        for name in sorted(files):
            out.writestr(name, files[name])
    print(dest, len(files), 'verified components')


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('apk', type=Path)
    parser.add_argument('sdk', type=Path)
    parser.add_argument('--unpack', default='unpack200')
    parser.add_argument('--output', type=Path, default=Path('Sidekick.zip'))
    parser.add_argument('--index', type=Path)
    opts = parser.parse_args()
    assemble(opts.apk, opts.sdk, opts.unpack, opts.output, opts.index)
