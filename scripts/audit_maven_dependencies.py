"""Check Maven dependency coordinates against OSV. No source or credentials are sent."""
import json
import sys
import urllib.request

tree = json.load(open(sys.argv[1], encoding="utf-8"))
packages = set()

def visit(node):
    if node.get("groupId") and node.get("artifactId") and node.get("version"):
        packages.add((node["groupId"] + ":" + node["artifactId"], node["version"]))
    for child in node.get("children", []):
        visit(child)

for child in tree.get("children", []):
    visit(child)
items = sorted(packages)
findings = []
for start in range(0, len(items), 100):
    batch = items[start:start + 100]
    body = json.dumps({"queries": [{"package": {"ecosystem": "Maven", "name": name}, "version": version}
                                  for name, version in batch]}).encode()
    request = urllib.request.Request("https://api.osv.dev/v1/querybatch", data=body,
                                     headers={"Content-Type": "application/json"})
    with urllib.request.urlopen(request, timeout=45) as response:
        results = json.load(response)["results"]
    if len(results) != len(batch):
        raise SystemExit("Incomplete OSV response")
    for (name, version), result in zip(batch, results):
        if result.get("vulns"):
            findings.append({"package": name, "version": version, "ids": [v["id"] for v in result["vulns"]]})
print(json.dumps({"packages_checked": len(items), "findings": findings}, indent=2))
sys.exit(bool(findings))
