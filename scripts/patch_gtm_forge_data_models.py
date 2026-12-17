"""Create the resource overrides that make GTM 7.0.2 models load on newer NeoForge.

Some GTM 7.0.2 block models still use the old ``forge_data`` element field.
NeoForge 21.1.250+ rejects it with "forge_data should be replaced by
neoforge_data".  KubeJS's file resource pack is loaded after mod resources, so
copies the affected models under kubejs/assets with the key renamed.

Usage:
    python scripts/patch_gtm_forge_data_models.py --jar path/to/gtceu-1.21.1-7.0.2.jar
"""

from __future__ import annotations

import argparse
import json
from pathlib import Path
import zipfile


ROOT = Path(__file__).resolve().parents[1]
MODELS_PREFIX = "assets/gtceu/models/"


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--jar", type=Path, required=True, help="GTM 7.0.2 jar")
    args = parser.parse_args()

    written = 0
    with zipfile.ZipFile(args.jar) as jar:
        for name in jar.namelist():
            if not (name.startswith(MODELS_PREFIX) and name.endswith(".json")):
                continue
            data = jar.read(name)
            if b'"forge_data"' not in data:
                continue
            patched = data.replace(b'"forge_data"', b'"neoforge_data"')
            # Validate but preserve the original formatting in the output.
            json.loads(patched)
            out = ROOT / "kubejs" / "assets" / name.removeprefix("assets/")
            out.parent.mkdir(parents=True, exist_ok=True)
            out.write_bytes(patched)
            written += 1

    print(f"Wrote {written} model overrides to kubejs/assets/gtceu/models")


if __name__ == "__main__":
    main()
