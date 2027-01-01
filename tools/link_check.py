"""Inspect JVM descriptors without loading a server, plugin classes or static initializers."""
import hashlib
import io
import json
from pathlib import Path
import re
import time
from urllib.request import Request, urlopen
from zipfile import ZipFile

CE = "net/momirealms/craftengine/"
KC = "net/kaleidoscope/cookery/"
REPORT = Path("build/reports/compatibility")


class Class:
    def __init__(self, data):
        stream = io.BytesIO(data)

        def number(size=2):
            return int.from_bytes(stream.read(size), "big")

        assert stream.read(4) == b"\xca\xfe\xba\xbe"
        stream.read(4)
        cp = [None] * number()
        i = 1
        while i < len(cp):
            tag = number(1)
            if tag == 1:
                cp[i] = stream.read(number()).decode("utf-8", errors="replace")
            elif tag in (7, 8, 16, 19, 20):
                cp[i] = (tag, number())
            elif tag in (9, 10, 11, 12, 17, 18):
                cp[i] = (tag, number(), number())
            elif tag in (3, 4, 5, 6, 15):
                stream.read({3: 4, 4: 4, 5: 8, 6: 8, 15: 3}[tag])
                i += tag in (5, 6)
            else:
                raise ValueError(f"unknown constant {tag}")
            i += 1

        def name(index):
            return cp[cp[index][1]] if index else None

        self.access = number()
        self.name = name(number())
        self.parents = [name(number())] + [name(number()) for _ in range(number())]
        self.members = {}
        for _ in ("fields", "methods"):
            for _ in range(number()):
                flags, member, descriptor = number(), cp[number()], cp[number()]
                self.members[(member, descriptor)] = flags
                for _ in range(number()):
                    number()
                    stream.seek(number(4), 1)
        self.refs = set()
        self.classes = set()
        for entry in cp:
            if isinstance(entry, tuple) and entry[0] in (9, 10, 11):
                _, member, desc = cp[entry[2]]
                self.refs.add((name(entry[1]), cp[member], cp[desc]))
            if isinstance(entry, tuple) and entry[0] == 7:
                self.classes.add(cp[entry[1]])
            if isinstance(entry, str) and CE in entry:
                self.classes.update(re.findall(r"L(net/momirealms/craftengine/[\w$/]+);", entry))


def load(z, prefix):
    classes = {}
    for path in z.namelist():
        if path.startswith(prefix) and path.endswith(".class"):
            classes[path[:-6]] = z.read(path)
        elif path.endswith(".jarinjar"):
            with ZipFile(io.BytesIO(z.read(path))) as nested:
                classes.update(load(nested, prefix))
    return classes


def api(plugin):
    lines = Path("tools/production-api.txt").read_text().splitlines()
    for line in lines:
        name, mode, method, desc = line.split()
        cls = plugin[KC + "api/" + name.replace(".", "/")]
        flags = cls.members.get((method, desc), 0)
        assert cls.access & 1 and flags & 1 and bool(flags & 8) == (mode == "static"), line
    print(f"Production ABI: {len(lines)} public members verified", flush=True)


def download(url, path):
    path.parent.mkdir(parents=True, exist_ok=True)
    if not path.exists():
        for attempt in range(4):
            try:
                with urlopen(Request(url, headers={"User-Agent": "EllanStudio/Cookery-compatibility-CI/1.4"}), timeout=65) as response:
                    data = response.read()
                path.write_bytes(data)
                break
            except OSError:
                if attempt == 3:
                    raise
                time.sleep(2 ** attempt)
    return path


def inputs(version):
    root = Path(".ci") / version
    if version in ("26.12", "26.12.1"):
        for part in ("core", "bukkit", "bukkit-proxy"):
            artifact = "craft-engine-" + part
            path = f"{artifact}/{version}/{artifact}-{version}.jar"
            yield download("https://repo.momirealms.net/releases/net/momirealms/" + path, root / (part + ".jar"))
        return
    versions = json.loads(download("https://api.modrinth.com/v2/project/craftengine/version",
                                   Path(".ci/versions.json")).read_bytes())
    files = [f for v in versions for f in v["files"]
             if f["filename"] in (f"craft-engine-plugin-{version}.jar", f"craft-engine-paper-plugin-{version}.jar")]
    assert files, [(v["version_number"], [f["filename"] for f in v["files"]])
                   for v in versions if version in v["version_number"]]
    f = files[0]
    assert f["url"].startswith("https://cdn.modrinth.com/")
    target = download(f["url"], root / "paper.jar")
    assert hashlib.sha512(target.read_bytes()).hexdigest() == f["hashes"]["sha512"]
    yield target


def check(plugin, version, paths):
    files, hashes, cache = {}, {}, {}
    for path in paths:
        hashes[path.name] = hashlib.sha256(path.read_bytes()).hexdigest()
        with ZipFile(path) as z:
            files.update(load(z, CE))

    def resolve(owner, signature):
        if owner == "java/lang/Enum" and signature in {("ordinal", "()I"), ("name", "()Ljava/lang/String;")}:
            return 0x11
        if owner not in files:
            return None
        if owner not in cache:
            cache[owner] = Class(files[owner])
        cls = cache[owner]
        if signature in cls.members:
            return cls.members[signature]
        if signature[0] != "<init>":
            for parent in cls.parents:
                flags = resolve(parent, signature)
                if flags is not None:
                    return flags
        return None

    def target(name):
        # Sparrow and relocated external libraries have independent runtime loaders.
        return name.startswith((CE + "bukkit/", CE + "core/", CE + "proxy/"))

    missing, symbols, classes = set(), set(), set()
    # Method handle lookups and callbacks do not create ordinary JVM method references.
    network = CE + "core/plugin/network/NetWorkUser"
    for single, many in [("(Ljava/lang/Object;)V", "([Ljava/lang/Object;)V"),
                         ("(Ljava/lang/Object;Z)V", "(Ljava/util/List;Z)V")]:
        if resolve(network, ("sendPacket", single)) and resolve(network, ("sendPackets", many)):
            symbols.update((network + ".sendPacket" + single, network + ".sendPackets" + many))
            break
    else:
        missing.add("NetWorkUser packet sender")
    ticker = CE + "core/entity/furniture/tick/FurnitureTicker"
    actual = Class(files[ticker])
    adapter = plugin[KC + "compat/FurnitureTickAdapter"]
    for key, flags in actual.members.items():
        if flags & 0x400 and key not in adapter.members:
            missing.add(ticker + "." + "".join(key))

    for cls in plugin.values():
        classes.update(n for n in cls.classes if target(n))
        for owner, name, desc in cls.refs:
            if not target(owner):
                continue
            symbol = owner + "." + name + desc
            symbols.add(symbol)
            flags = resolve(owner, (name, desc))
            if flags is None or not flags & 5:
                missing.add(symbol)
    missing.update(classes - files.keys())
    report = {"version": version, "sha256": hashes, "classes": sorted(classes),
              "symbols": sorted(symbols), "unresolved": sorted(missing)}
    REPORT.mkdir(parents=True, exist_ok=True)
    (REPORT / (version + ".json")).write_text(json.dumps(report, indent=2))
    print(f"CE {version}: {len(classes)} types, {len(symbols)} members, {len(missing)} unresolved", hashes, flush=True)
    for symbol in sorted(missing):
        print("Unresolved:", symbol)
    return not missing


def verify(jar):
    with ZipFile(jar) as archive:
        plugin = {k: Class(v) for k, v in load(archive, KC).items() if not k.startswith(KC + "libs/")}
    api(plugin)
    results = [check(plugin, version, inputs(version)) for version in ("26.12", "26.12.1", "26.12.3", "26.9.2")]
    assert all(results), "Unresolved CraftEngine references"
