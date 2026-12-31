"""Puts a signed release of the app where its update check finds it: in the relay's KV store (see relay/README.md).

usage: python tools/upload_release.py [path/to/CherryRealms_X.apk]

Without a path, it takes the release build in app/build/outputs/apk/release. The version comes from the build's
output-metadata.json next to the APK. The APK goes into KV in parts of 20 MiB (a value can't be larger than 25 MiB),
then its description as "release:<versionCode>" and, as the newest, as "latest". Older releases are deleted, except
the last KEEP ones. Needs `npx wrangler login` once on this computer.
"""
import hashlib
import json
import os
import subprocess
import sys
import tempfile

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RELAY = os.path.join(ROOT, "relay")
PART = 20 * 1024 * 1024
KEEP = 3


def wrangler(*args, stdin=None):
    """Runs wrangler in relay/, where wrangler.toml names the KV namespace; returns its output"""
    command = ["npx", "wrangler", *args]
    result = subprocess.run(command, cwd=RELAY, input=stdin, capture_output=True, text=True, shell=os.name == "nt",
                            env={**os.environ, "WRANGLER_HIDE_BANNER": "true"})
    if result.returncode != 0:
        sys.exit("wrangler %s failed:\n%s%s" % (" ".join(args[:3]), result.stdout, result.stderr))
    return result.stdout


def put_file(key, path):
    wrangler("kv", "key", "put", "--binding", "UPDATES", "--remote", key, "--path", path)


def put_value(key, value):
    with tempfile.NamedTemporaryFile("w", suffix=".json", delete=False, encoding="utf-8") as f:
        f.write(value)
    try:
        put_file(key, f.name)
    finally:
        os.remove(f.name)


def main():
    release_dir = os.path.join(ROOT, "app", "build", "outputs", "apk", "release")
    apk = os.path.abspath(sys.argv[1]) if len(sys.argv) > 1 else None
    with open(os.path.join(os.path.dirname(apk) if apk else release_dir, "output-metadata.json"), encoding="utf-8") as f:
        element = json.load(f)["elements"][0]
    if apk is None:
        apk = os.path.join(release_dir, element["outputFile"])
    data = open(apk, "rb").read()
    release = {
        "versionName": element["versionName"],
        "versionCode": element["versionCode"],
        "size": len(data),
        "sha256": hashlib.sha256(data).hexdigest(),
        "parts": (len(data) + PART - 1) // PART,
    }
    code = release["versionCode"]
    print("Uploading %s (%s), %.1f MB in %d parts" % (release["versionName"], code, len(data) / 1e6, release["parts"]))

    with tempfile.TemporaryDirectory() as folder:
        for i in range(release["parts"]):
            path = os.path.join(folder, "part%d" % i)
            with open(path, "wb") as f:
                f.write(data[i * PART:(i + 1) * PART])
            put_file("apk:%d:%d" % (code, i), path)
            print("  part %d of %d" % (i + 1, release["parts"]))
    put_value("release:%d" % code, json.dumps(release))
    put_value("latest", json.dumps(release))
    print("Now the newest: %s" % release["versionName"])

    # Only the last KEEP releases stay, so that the free plan's 1 GB is never full
    keys = json.loads(wrangler("kv", "key", "list", "--binding", "UPDATES", "--remote", "--prefix", "release:"))
    codes = sorted((int(k["name"].split(":")[1]) for k in keys), reverse=True)
    for old in codes[KEEP:]:
        info = json.loads(wrangler("kv", "key", "get", "--binding", "UPDATES", "--remote", "release:%d" % old))
        for i in range(info["parts"]):
            wrangler("kv", "key", "delete", "--binding", "UPDATES", "--remote", "apk:%d:%d" % (old, i))
        wrangler("kv", "key", "delete", "--binding", "UPDATES", "--remote", "release:%d" % old)
        print("Deleted the old release %s (%d)" % (info["versionName"], old))


if __name__ == "__main__":
    main()
