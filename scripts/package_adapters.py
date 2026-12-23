import argparse, base64, json, pathlib, subprocess
p=argparse.ArgumentParser()
p.add_argument("--key",required=True)
p.add_argument("--output",required=True)
a=p.parse_args()
out=pathlib.Path(a.output)/"adapters"
out.mkdir(parents=True,exist_ok=True)
manifest={"schema_version":1,"modules":{}}
for module in ("messaging","appointments","dialogs","account", "structured"):
    raw=pathlib.Path(f"app/src/main/assets/adapters/avito-{module}.json").read_bytes()
    obj=json.loads(raw)
    assert obj["module"]==module and obj["schema_version"]==1
    sig=subprocess.run(["openssl","dgst","-sha256","-sign",a.key],input=raw,check=True,capture_output=True).stdout
    name=f"avito-{module}-{obj['revision']}.json"
    (out/name).write_text(json.dumps({"payload":raw.decode("utf-8"),"signature":base64.b64encode(sig).decode("ascii")}),encoding="utf-8")
    manifest["modules"][module]={"revision":obj["revision"],"file":name}
(out/"manifest.json").write_text(json.dumps(manifest,indent=2),encoding="utf-8")
