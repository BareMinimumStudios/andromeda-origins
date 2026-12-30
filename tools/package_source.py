"""Create a flat, portable source ZIP and release checksums without development caches."""
from pathlib import Path
import argparse, hashlib, json, os, re, shutil, tomllib, zipfile
from release_notes import release_notes

ROOT=Path(__file__).resolve().parents[1]
properties=(ROOT/'gradle.properties').read_text(encoding='utf-8')
version=re.search(r'^mod_version=(.+)$',properties,re.M)[1].strip()
minecraft=re.search(r'^minecraft_version=(.+)$',properties,re.M)[1].strip()
notes = release_notes()
parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("--check", action="store_true", help="Validate release metadata before building")
args = parser.parse_args()
tag = f"v{version}+{minecraft}"
if minecraft != "1.21.1" or not re.fullmatch(r"[0-9]+[.][0-9]+[.][0-9]+", version):
    raise SystemExit("Expected Minecraft 1.21.1 and a numeric major.minor.patch version")
if len(f"{version}+{minecraft}-neoforge") > 32:
    raise SystemExit("Modrinth version exceeds 32 characters")
if os.getenv("GITHUB_REF_TYPE") == "tag" and os.getenv("GITHUB_REF_NAME") != tag:
    raise SystemExit(f"Expected release tag {tag}")
if args.check:
    print(f"Validated {tag}")
    if os.getenv("GITHUB_OUTPUT"):
        with open(os.environ["GITHUB_OUTPUT"], "a", encoding="utf-8") as out:
            out.write(f"version={version}\n")
    raise SystemExit(0)

release = ROOT / "build/release" / minecraft
prefix = f"andromeda-origins-{version}+{minecraft}"
artifacts = {}
for loader in ("fabric", "neoforge"):
    jar = ROOT / "build/libs" / f"andromeda-origins-{minecraft}-{version}-{loader}.jar"
    with zipfile.ZipFile(jar) as archive:
        if archive.testzip():
            raise SystemExit(f"Corrupt archive: {jar}")
        if loader == "fabric":
            meta = json.loads(archive.read("fabric.mod.json"))
            valid = meta.get("id") == "andromeda_origins" and meta.get("version") == version
        else:
            meta = tomllib.loads(archive.read("META-INF/neoforge.mods.toml").decode())
            valid = any(m.get("modId") == "andromeda_origins" and m.get("version") == version
                        for m in meta["mods"])
        if not valid:
            raise SystemExit(f"Wrong mod or version in {jar}")
    artifacts[release / f"{prefix}-{loader}.jar"] = jar
release.mkdir(parents=True,exist_ok=True)
for target, jar in artifacts.items():
    shutil.copy2(jar, target)
    print(f"Verified {target.name}")
(release/'CHANGELOG.md').write_text(notes, encoding='utf-8', newline='\n')
source=release/f'andromeda-origins-{version}+{minecraft}-source.zip'
exclude={'.git','.idea','.gradle','.kotlin','build','run','out','__pycache__'}
paths=[p for p in ROOT.rglob('*') if p.is_file() and not p.is_symlink() and not any(part in exclude for part in p.relative_to(ROOT).parts)]
with zipfile.ZipFile(source,'w',zipfile.ZIP_DEFLATED,compresslevel=9) as archive:
    for path in sorted(paths):
        name=path.relative_to(ROOT).as_posix()
        info=zipfile.ZipInfo.from_file(path,name)
        info.compress_type=zipfile.ZIP_DEFLATED
        if name in ('gradlew','build.sh'):info.external_attr=0o100755<<16
        archive.writestr(info,path.read_bytes())
with zipfile.ZipFile(source) as archive:
    names=archive.namelist()
    assert {'build.gradle.kts','README.md','LICENSE'}.issubset(names)
    assert not any(name.endswith('.java') for name in names)
    assert not any(name.startswith(('.git/','build/','run/')) for name in names)
    assert archive.testzip() is None
files = [*artifacts, source, release / "CHANGELOG.md"]
(release/'SHA256SUMS.txt').write_bytes(('\n'.join(f'{hashlib.sha256(path.read_bytes()).hexdigest()}  {path.name}' for path in files)+'\n').encode('utf-8'))
print(f'Flat source ZIP: {len(paths)} files, {source.stat().st_size} bytes')
